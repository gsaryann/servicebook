"""WeatherAPI.com adapter, normalization, in-memory cache, and daily quota cap."""
from __future__ import annotations

import json
import os
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from typing import Any

CACHE_TTL_SECONDS = 30 * 60
CACHE_MAX_ENTRIES = 500
DAILY_PROVIDER_CAP = 2000
PROVIDER_TIMEOUT_SECONDS = 5
SOURCE_NAME = "weatherapi.com"


class ProviderError(RuntimeError):
    """Raised when the upstream weather provider fails or is misconfigured."""


class CityNotFound(RuntimeError):
    """Raised when the upstream provider reports no matching location (error 1006)."""


class DailyCapReached(RuntimeError):
    """Raised when the daily upstream provider call limit is reached and no cache entry exists."""


# Official WeatherAPI.com condition codes -> ServiceBook Condition enum
_CLEAR_CODES = {1000}
_CLOUDY_CODES = {1003, 1006, 1009}
_FOG_CODES = {1030, 1135, 1147}
_RAIN_CODES = {
    1063, 1072, 1150, 1153, 1168, 1171,
    1180, 1183, 1186, 1189, 1192, 1195,
    1198, 1201, 1240, 1243, 1246,
}
_SLEET_CODES = {1069, 1204, 1207, 1237, 1249, 1252, 1261, 1264}
_SNOW_CODES = {
    1066, 1114, 1117, 1210, 1213, 1216,
    1219, 1222, 1225, 1255, 1258,
}
_STORM_CODES = {1087, 1273, 1276, 1279, 1282}

_cache_lock = threading.Lock()
_cache: dict[str, tuple[float, dict[str, Any]]] = {}
_daily_date: str = ""
_daily_count: int = 0


def reset_state_for_tests() -> None:
    global _daily_date, _daily_count
    with _cache_lock:
        _cache.clear()
        _daily_date = ""
        _daily_count = 0


def set_daily_count_for_tests(count: int) -> None:
    global _daily_date, _daily_count
    with _cache_lock:
        _daily_date = datetime.now(timezone.utc).strftime("%Y-%m-%d")
        _daily_count = count


def round_coord(v: float) -> float:
    """Round coordinate to 0.1 degree (~10 km) using standard half-away-from-zero."""
    if v >= 0:
        return int(v * 10 + 0.5) / 10.0
    return int(v * 10 - 0.5) / 10.0


def condition_from_code(code: int) -> str:
    if code in _CLEAR_CODES:
        return "clear"
    if code in _CLOUDY_CODES:
        return "cloudy"
    if code in _FOG_CODES:
        return "fog"
    if code in _RAIN_CODES:
        return "rain"
    if code in _SLEET_CODES:
        return "sleet"
    if code in _SNOW_CODES:
        return "snow"
    if code in _STORM_CODES:
        return "storm"
    return "cloudy"


def _to_float(value: Any, default: float = 0.0) -> float:
    try:
        return float(value)
    except (TypeError, ValueError):
        return default


def _to_int(value: Any, default: int = 0) -> int:
    try:
        return int(float(value))
    except (TypeError, ValueError):
        return default


def normalize(raw: dict[str, Any]) -> dict[str, Any]:
    location = raw.get("location") if isinstance(raw.get("location"), dict) else {}
    current = raw.get("current") if isinstance(raw.get("current"), dict) else {}
    cond_obj = current.get("condition") if isinstance(current.get("condition"), dict) else {}
    forecast = raw.get("forecast") if isinstance(raw.get("forecast"), dict) else {}
    forecast_days = forecast.get("forecastday") if isinstance(forecast.get("forecastday"), list) else []

    place_name = str(location.get("name") or "").strip()
    region = str(location.get("region") or "").strip()
    place = place_name
    if region and region.casefold() != place_name.casefold():
        place = ", ".join(part for part in (place_name, region) if part)
    temp_c = _to_float(current.get("temp_c"), 0.0)
    feels_like_c = _to_float(current.get("feelslike_c"), temp_c)
    code = _to_int(cond_obj.get("code"), 1003)

    days_out: list[dict[str, Any]] = []
    for entry in forecast_days:
        if not isinstance(entry, dict):
            continue
        date_str = str(entry.get("date") or "").strip()
        day = entry.get("day") if isinstance(entry.get("day"), dict) else {}
        if not date_str:
            continue
        days_out.append(
            {
                "date": date_str,
                "min_c": _to_float(day.get("mintemp_c"), temp_c),
                "max_c": _to_float(day.get("maxtemp_c"), temp_c),
                "rain_chance": max(0, min(100, _to_int(day.get("daily_chance_of_rain"), 0))),
                "snow_chance": max(0, min(100, _to_int(day.get("daily_chance_of_snow"), 0))),
            }
        )

    return {
        "place": place,
        "fetched_at": datetime.now(timezone.utc).isoformat(),
        "source": SOURCE_NAME,
        "current": {
            "temp_c": temp_c,
            "feels_like_c": feels_like_c,
            "condition": condition_from_code(code),
            "precip_mm": max(0.0, _to_float(current.get("precip_mm"), 0.0)),
            "wind_kph": max(0.0, _to_float(current.get("wind_kph"), 0.0)),
            "is_day": bool(_to_int(current.get("is_day"), 1)),
        },
        "days": days_out,
    }


def fetch_provider(query: str) -> dict[str, Any]:
    api_key = os.getenv("WEATHERAPI_KEY", "").strip()
    if not api_key:
        raise ProviderError("WEATHERAPI_KEY is not configured")

    params = urllib.parse.urlencode(
        {
            "key": api_key,
            "q": query,
            "days": "3",
            "aqi": "no",
            "alerts": "no",
        }
    )
    url = f"https://api.weatherapi.com/v1/forecast.json?{params}"
    req = urllib.request.Request(url, headers={"Accept": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=PROVIDER_TIMEOUT_SECONDS) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        try:
            body = json.loads(exc.read().decode("utf-8"))
            err_code = body.get("error", {}).get("code")
            if err_code == 1006:
                raise CityNotFound("Город не найден") from None
        except CityNotFound:
            raise
        except Exception:
            pass
        raise ProviderError("Weather provider HTTP error") from None
    except (urllib.error.URLError, TimeoutError, OSError, ValueError):
        raise ProviderError("Weather provider unavailable") from None


def get_weather_for_query(cache_key: str, provider_query: str) -> dict[str, Any]:
    global _daily_date, _daily_count
    now = time.time()
    today_utc = datetime.now(timezone.utc).strftime("%Y-%m-%d")

    with _cache_lock:
        if _daily_date != today_utc:
            _daily_date = today_utc
            _daily_count = 0

        cached = _cache.get(cache_key)
        if cached is not None:
            ts, payload = cached
            if now - ts < CACHE_TTL_SECONDS:
                return payload
            del _cache[cache_key]

        if _daily_count >= DAILY_PROVIDER_CAP:
            raise DailyCapReached("Daily weather provider quota reached")
        _daily_count += 1

    raw = fetch_provider(provider_query)
    normalized = normalize(raw)

    with _cache_lock:
        if len(_cache) >= CACHE_MAX_ENTRIES:
            oldest_key = min(_cache.items(), key=lambda item: item[1][0])[0]
            _cache.pop(oldest_key, None)
        _cache[cache_key] = (time.time(), normalized)

    return normalized
