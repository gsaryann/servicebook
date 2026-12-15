package com.servicebook.data.weather

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import org.json.JSONException
import org.json.JSONObject

class WeatherApiException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null
) : IOException(message, cause) {
    val isCityNotFound: Boolean
        get() = statusCode == 404
}

object WeatherApiClient {
    private const val CONNECT_TIMEOUT_MS = 30_000
    private const val READ_TIMEOUT_MS = 45_000
    private const val MAX_RESPONSE_BYTES = 128 * 1024

    fun fetch(baseUrl: String, query: WeatherQuery): Weather {
        val normalizedBase = baseUrl.trim().trimEnd('/')
        if (!normalizedBase.startsWith("http://") && !normalizedBase.startsWith("https://")) {
            throw WeatherApiException("Некорректный адрес сервера погоды")
        }

        val queryString = when (query) {
            is WeatherQuery.Coords -> {
                val rLat = WeatherQuery.Coords.roundTenth(query.lat)
                val rLon = WeatherQuery.Coords.roundTenth(query.lon)
                String.format(Locale.US, "lat=%.1f&lon=%.1f", rLat, rLon)
            }
            is WeatherQuery.City -> {
                val encoded = URLEncoder.encode(query.name.trim(), Charsets.UTF_8.name())
                "city=$encoded"
            }
        }

        val connection = try {
            (URL("$normalizedBase/api/v1/weather?$queryString").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
            }
        } catch (error: Exception) {
            throw WeatherApiException("Не удалось подключиться к серверу погоды", cause = error)
        }

        try {
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read < 0) break
                    total += read
                    if (total > MAX_RESPONSE_BYTES) {
                        throw WeatherApiException("Ответ сервера погоды слишком большой")
                    }
                    out.write(buf, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }.orEmpty()

            if (statusCode !in 200..299) {
                val detail = try {
                    JSONObject(responseText).optString("detail").ifBlank { "Ошибка сервера погоды (HTTP $statusCode)" }
                } catch (_: JSONException) {
                    "Ошибка сервера погоды (HTTP $statusCode)"
                }
                throw WeatherApiException(detail, statusCode = statusCode)
            }

            return parseWeatherJson(JSONObject(responseText))
        } catch (error: WeatherApiException) {
            throw error
        } catch (error: Exception) {
            throw WeatherApiException("Не удалось получить данные о погоде", cause = error)
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseWeatherJson(json: JSONObject): Weather {
        val place = json.optString("place", "").trim()
        val fetchedStr = json.optString("fetched_at", "")
        val fetchedMillis = try {
            if (fetchedStr.isNotBlank()) Instant.parse(fetchedStr).toEpochMilli() else System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }

        val cur = json.optJSONObject("current") ?: JSONObject()
        val tempC = cur.optDouble("temp_c", 0.0)
        val feelsLikeC = cur.optDouble("feels_like_c", tempC)
        val condition = Condition.fromApi(cur.optString("condition", "cloudy"))
        val precipMm = cur.optDouble("precip_mm", 0.0)
        val windKph = cur.optDouble("wind_kph", 0.0)
        val isDay = cur.optBoolean("is_day", true)

        val daysList = mutableListOf<DayForecast>()
        val daysArr = json.optJSONArray("days")
        if (daysArr != null) {
            for (i in 0 until daysArr.length()) {
                val obj = daysArr.optJSONObject(i) ?: continue
                val dateStr = obj.optString("date", "")
                val parsedDate = try {
                    LocalDate.parse(dateStr)
                } catch (_: Exception) {
                    continue
                }
                daysList.add(
                    DayForecast(
                        date = parsedDate,
                        minC = obj.optDouble("min_c", tempC),
                        maxC = obj.optDouble("max_c", tempC),
                        rainChance = obj.optInt("rain_chance", 0),
                        snowChance = obj.optInt("snow_chance", 0)
                    )
                )
            }
        }

        return Weather(
            place = place,
            fetchedAtMillis = fetchedMillis,
            tempC = tempC,
            feelsLikeC = feelsLikeC,
            condition = condition,
            precipMm = precipMm,
            windKph = windKph,
            days = daysList,
            isDay = isDay
        )
    }
}
