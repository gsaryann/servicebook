import os
import tempfile
import unittest
from unittest.mock import patch

os.environ.setdefault("INTERNAL_BOT_SECRET", "test-secret-that-is-long-enough-for-tests-123456")
from fastapi.testclient import TestClient
import main
import weather


def _sample_provider_response(place="Moscow", code=1213, temp_c=-6.0, days_count=3):
    days = []
    for i in range(days_count):
        days.append(
            {
                "date": f"2026-12-{15 + i:02d}",
                "day": {
                    "mintemp_c": -12.0 - i,
                    "maxtemp_c": -4.0 - i,
                    "daily_chance_of_rain": 10,
                    "daily_chance_of_snow": 80,
                },
            }
        )
    return {
        "location": {"name": place, "country": "Russia"},
        "current": {
            "temp_c": temp_c,
            "feelslike_c": temp_c - 4.5,
            "condition": {"text": "Light snow", "code": code},
            "precip_mm": 0.4,
            "wind_kph": 12.5,
        },
        "forecast": {"forecastday": days},
    }


class WeatherApiTests(unittest.TestCase):
    def setUp(self):
        main.ip_request_counts.clear()
        main.weather_ip_counts.clear()
        weather.reset_state_for_tests()
        self.tmp = tempfile.TemporaryDirectory()
        self.db_path = os.path.join(self.tmp.name, "auth.sqlite3")
        self.path_patcher = patch.object(main, "DB_PATH", main.Path(self.db_path))
        self.path_patcher.start()
        self.client = TestClient(main.app)
        self.client.__enter__()

    def tearDown(self):
        self.client.__exit__(None, None, None)
        self.path_patcher.stop()
        self.tmp.cleanup()

    def test_normalize_maps_fields_and_condition_enum(self):
        snow_norm = weather.normalize(_sample_provider_response(code=1213, temp_c=-6.0))
        self.assertEqual(snow_norm["place"], "Moscow")
        self.assertEqual(snow_norm["source"], "weatherapi.com")
        self.assertEqual(snow_norm["current"]["temp_c"], -6.0)
        self.assertEqual(snow_norm["current"]["feels_like_c"], -10.5)
        self.assertEqual(snow_norm["current"]["condition"], "snow")
        self.assertEqual(snow_norm["current"]["precip_mm"], 0.4)
        self.assertEqual(snow_norm["current"]["wind_kph"], 12.5)
        self.assertEqual(len(snow_norm["days"]), 3)
        self.assertEqual(snow_norm["days"][0]["min_c"], -12.0)
        self.assertEqual(snow_norm["days"][0]["max_c"], -4.0)
        self.assertEqual(snow_norm["days"][0]["rain_chance"], 10)
        self.assertEqual(snow_norm["days"][0]["snow_chance"], 80)

        self.assertEqual(weather.condition_from_code(1183), "rain")
        self.assertEqual(weather.condition_from_code(9999), "cloudy")

    def test_coordinates_rounded_to_tenth_and_cache_hit_calls_provider_once(self):
        with patch.object(weather, "fetch_provider", return_value=_sample_provider_response()) as mock_fetch:
            r1 = self.client.get("/api/v1/weather", params={"lat": 55.7512, "lon": 37.6184})
            r2 = self.client.get("/api/v1/weather", params={"lat": 55.7899, "lon": 37.6201})
            self.assertEqual(r1.status_code, 200)
            self.assertEqual(r2.status_code, 200)
            self.assertEqual(mock_fetch.call_count, 1)
            self.assertEqual(mock_fetch.call_args[0][0], "55.8,37.6")

    def test_city_cache_key_is_normalized(self):
        with patch.object(weather, "fetch_provider", return_value=_sample_provider_response(place="Казань")) as mock_fetch:
            r1 = self.client.get("/api/v1/weather", params={"city": " Казань "})
            r2 = self.client.get("/api/v1/weather", params={"city": "казань"})
            self.assertEqual(r1.status_code, 200)
            self.assertEqual(r2.status_code, 200)
            self.assertEqual(mock_fetch.call_count, 1)

    def test_missing_params_400(self):
        self.assertEqual(self.client.get("/api/v1/weather").status_code, 400)
        self.assertEqual(self.client.get("/api/v1/weather", params={"lat": 55.7}).status_code, 400)
        self.assertEqual(self.client.get("/api/v1/weather", params={"lon": 37.6}).status_code, 400)

    def test_lat_out_of_range_400(self):
        self.assertEqual(self.client.get("/api/v1/weather", params={"lat": 91.0, "lon": 37.6}).status_code, 400)
        self.assertEqual(self.client.get("/api/v1/weather", params={"lat": -91.0, "lon": 37.6}).status_code, 400)
        self.assertEqual(self.client.get("/api/v1/weather", params={"lat": 55.7, "lon": 181.0}).status_code, 400)

    def test_both_lat_and_city_400(self):
        r = self.client.get("/api/v1/weather", params={"lat": 55.7, "lon": 37.6, "city": "Moscow"})
        self.assertEqual(r.status_code, 400)

    def test_unknown_city_404(self):
        with patch.object(weather, "fetch_provider", side_effect=weather.CityNotFound("No matching location")):
            r = self.client.get("/api/v1/weather", params={"city": "НесуществующийГород123"})
            self.assertEqual(r.status_code, 404)

    def test_provider_failure_502(self):
        with patch.object(weather, "fetch_provider", side_effect=weather.ProviderError("timeout")):
            r = self.client.get("/api/v1/weather", params={"city": "Moscow"})
            self.assertEqual(r.status_code, 502)

    def test_rate_limit_429_after_30_requests_and_auth_counter_unaffected(self):
        with patch.object(weather, "fetch_provider", return_value=_sample_provider_response()):
            for _ in range(30):
                r = self.client.get("/api/v1/weather", params={"city": "Moscow"})
                self.assertEqual(r.status_code, 200)
            r31 = self.client.get("/api/v1/weather", params={"city": "Moscow"})
            self.assertEqual(r31.status_code, 429)

        # Auth endpoint counter must remain completely unaffected
        auth_resp = self.client.post("/auth/requests", json={"phone": "9991234567", "mode": "register"})
        self.assertEqual(auth_resp.status_code, 200)

    def test_daily_cap_serves_cache_else_503(self):
        with patch.object(weather, "fetch_provider", return_value=_sample_provider_response(place="Moscow")):
            r_cached = self.client.get("/api/v1/weather", params={"city": "Moscow"})
            self.assertEqual(r_cached.status_code, 200)

        weather.set_daily_count_for_tests(weather.DAILY_PROVIDER_CAP)
        # Cached city still succeeds
        r_hit = self.client.get("/api/v1/weather", params={"city": "Moscow"})
        self.assertEqual(r_hit.status_code, 200)
        # Uncached city returns 503
        r_miss = self.client.get("/api/v1/weather", params={"city": "Kazan"})
        self.assertEqual(r_miss.status_code, 503)

    def test_zero_forecast_days_ok(self):
        with patch.object(weather, "fetch_provider", return_value=_sample_provider_response(days_count=0)):
            r = self.client.get("/api/v1/weather", params={"city": "Moscow"})
            self.assertEqual(r.status_code, 200)
            self.assertEqual(r.json()["days"], [])

    def test_response_contains_place(self):
        with patch.object(weather, "fetch_provider", return_value=_sample_provider_response(place="Пермь")):
            r = self.client.get("/api/v1/weather", params={"city": "Пермь"})
            self.assertEqual(r.status_code, 200)
            self.assertEqual(r.json()["place"], "Пермь")


    def test_normalize_includes_distinct_region_in_place(self):
        raw = _sample_provider_response(place="Октябрьский")
        raw["location"]["region"] = "Республика Башкортостан"

        normalized = weather.normalize(raw)

        self.assertEqual(normalized["place"], "Октябрьский, Республика Башкортостан")

    def test_normalize_does_not_duplicate_region_matching_name(self):
        raw = _sample_provider_response(place="Октябрьский")
        raw["location"]["region"] = "Октябрьский"

        normalized = weather.normalize(raw)

        self.assertEqual(normalized["place"], "Октябрьский")

    def test_normalize_exposes_is_day_flag(self):
        day_raw = _sample_provider_response()
        day_raw["current"]["is_day"] = 1
        self.assertTrue(weather.normalize(day_raw)["current"]["is_day"])

        night_raw = _sample_provider_response()
        night_raw["current"]["is_day"] = 0
        self.assertFalse(weather.normalize(night_raw)["current"]["is_day"])

        missing_raw = _sample_provider_response()
        missing_raw["current"].pop("is_day", None)
        self.assertTrue(weather.normalize(missing_raw)["current"]["is_day"])
