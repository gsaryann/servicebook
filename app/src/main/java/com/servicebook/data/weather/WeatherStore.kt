package com.servicebook.data.weather

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

class WeatherStore(
    private val prefs: SharedPreferences,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        const val PREFS_NAME = "weather_store"
        const val MAX_WEATHER_AGE_MS = 6L * 3600L * 1000L
        private const val KEY_WEATHER_JSON = "last_weather_json"
        private const val KEY_SAVED_AT_MS = "last_weather_saved_at_ms"
        private const val KEY_PLACE_MODE = "place_mode"
        private const val KEY_MANUAL_CITY = "manual_city"
        private const val KEY_LOCATION_PROMPTED = "location_prompted_once"

        fun create(context: Context): WeatherStore {
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return WeatherStore(sp)
        }
    }

    val placeMode: PlaceMode
        get() = when (prefs.getString(KEY_PLACE_MODE, PlaceMode.AUTO.name)) {
            PlaceMode.MANUAL.name -> PlaceMode.MANUAL
            else -> PlaceMode.AUTO
        }

    val manualCity: String?
        get() = prefs.getString(KEY_MANUAL_CITY, null)?.trim()?.takeIf { it.isNotEmpty() }

    var hasPromptedLocationOnce: Boolean
        get() = prefs.getBoolean(KEY_LOCATION_PROMPTED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCATION_PROMPTED, value).apply()
        }

    fun setManualCity(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        prefs.edit()
            .putString(KEY_MANUAL_CITY, clean)
            .putString(KEY_PLACE_MODE, PlaceMode.MANUAL.name)
            .apply()
    }

    fun setAuto() {
        prefs.edit()
            .putString(KEY_PLACE_MODE, PlaceMode.AUTO.name)
            .apply()
    }

    fun saveWeather(weather: Weather) {
        val root = JSONObject().apply {
            put("place", weather.place)
            put("fetchedAtMillis", weather.fetchedAtMillis)
            put("tempC", weather.tempC)
            put("feelsLikeC", weather.feelsLikeC)
            put("condition", weather.condition.apiValue)
            put("precipMm", weather.precipMm)
            put("windKph", weather.windKph)
            put("isDay", weather.isDay)
            val daysArr = JSONArray()
            for (d in weather.days) {
                daysArr.put(
                    JSONObject().apply {
                        put("date", d.date.toString())
                        put("minC", d.minC)
                        put("maxC", d.maxC)
                        put("rainChance", d.rainChance)
                        put("snowChance", d.snowChance)
                    }
                )
            }
            put("days", daysArr)
        }
        prefs.edit()
            .putString(KEY_WEATHER_JSON, root.toString())
            .putLong(KEY_SAVED_AT_MS, clock())
            .apply()
    }

    fun loadWeather(): Weather? {
        val raw = prefs.getString(KEY_WEATHER_JSON, null) ?: return null
        val savedAt = prefs.getLong(KEY_SAVED_AT_MS, 0L)
        val now = clock()
        if (savedAt <= 0L || now - savedAt > MAX_WEATHER_AGE_MS) {
            return null
        }
        return try {
            val root = JSONObject(raw)
            val days = mutableListOf<DayForecast>()
            val arr = root.optJSONArray("days")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val date = try {
                        LocalDate.parse(o.optString("date", ""))
                    } catch (_: Exception) {
                        continue
                    }
                    days.add(
                        DayForecast(
                            date = date,
                            minC = o.optDouble("minC", 0.0),
                            maxC = o.optDouble("maxC", 0.0),
                            rainChance = o.optInt("rainChance", 0),
                            snowChance = o.optInt("snowChance", 0)
                        )
                    )
                }
            }
            Weather(
                place = root.optString("place", ""),
                fetchedAtMillis = root.optLong("fetchedAtMillis", savedAt),
                tempC = root.optDouble("tempC", 0.0),
                feelsLikeC = root.optDouble("feelsLikeC", 0.0),
                condition = Condition.fromApi(root.optString("condition", "cloudy")),
                precipMm = root.optDouble("precipMm", 0.0),
                windKph = root.optDouble("windKph", 0.0),
                days = days,
                isDay = root.optBoolean("isDay", true)
            )
        } catch (_: Exception) {
            null
        }
    }
}
