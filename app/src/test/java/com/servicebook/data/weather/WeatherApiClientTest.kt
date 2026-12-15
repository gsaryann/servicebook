package com.servicebook.data.weather

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class WeatherApiClientTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private var lastQuery: String? = null
    private var responseCode: Int = 200
    private var responseBody: String = "{}"

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/weather") { exchange ->
            lastQuery = exchange.requestURI.rawQuery
            val bytes = responseBody.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(responseCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun parsesServerJsonIntoWeather() {
        responseCode = 200
        responseBody = """
            {
              "place": "Пермь",
              "fetched_at": "2026-12-15T10:00:00+00:00",
              "source": "weatherapi.com",
              "current": {
                "temp_c": -12.5,
                "feels_like_c": -17.0,
                "condition": "snow",
                "precip_mm": 0.8,
                "wind_kph": 14.2
              },
              "days": [
                {"date": "2026-12-15", "min_c": -16.0, "max_c": -10.0, "rain_chance": 0, "snow_chance": 85},
                {"date": "2026-12-16", "min_c": -27.0, "max_c": -18.0, "rain_chance": 5, "snow_chance": 60}
              ]
            }
        """.trimIndent()

        val w = WeatherApiClient.fetch(baseUrl, WeatherQuery.City("Пермь"))
        assertEquals("Пермь", w.place)
        assertEquals(-12.5, w.tempC, 0.01)
        assertEquals(-17.0, w.feelsLikeC, 0.01)
        assertEquals(Condition.SNOW, w.condition)
        assertEquals(0.8, w.precipMm, 0.01)
        assertEquals(14.2, w.windKph, 0.01)
        assertEquals(2, w.days.size)
        assertEquals(LocalDate.of(2026, 12, 16), w.days[1].date)
        assertEquals(-27.0, w.days[1].minC, 0.01)
        assertEquals(60, w.days[1].snowChance)
    }

    @Test
    fun sendsRoundedCoordinatesOnly() {
        responseCode = 200
        responseBody = """
            {
              "place": "Moscow",
              "fetched_at": "2026-12-15T10:00:00+00:00",
              "source": "weatherapi.com",
              "current": {"temp_c": -5.0, "feels_like_c": -9.0, "condition": "cloudy", "precip_mm": 0.0, "wind_kph": 5.0},
              "days": []
            }
        """.trimIndent()

        WeatherApiClient.fetch(baseUrl, WeatherQuery.Coords.rounded(55.7512, 37.6184))
        assertEquals("lat=55.8&lon=37.6", lastQuery)
    }

    @Test
    fun sendsCityParamUrlEncoded() {
        responseCode = 200
        responseBody = """
            {
              "place": "Нижний Новгород",
              "fetched_at": "2026-12-15T10:00:00+00:00",
              "source": "weatherapi.com",
              "current": {"temp_c": -3.0, "feels_like_c": -6.0, "condition": "clear", "precip_mm": 0.0, "wind_kph": 4.0},
              "days": []
            }
        """.trimIndent()

        WeatherApiClient.fetch(baseUrl, WeatherQuery.City("Нижний Новгород"))
        assertTrue("Expected url-encoded city query, got $lastQuery", lastQuery?.startsWith("city=") == true)
        assertTrue("Space must be encoded", lastQuery?.contains(" ") == false)
    }

    @Test
    fun http404MapsToCityNotFound() {
        responseCode = 404
        responseBody = """{"detail": "Город не найден"}"""
        try {
            WeatherApiClient.fetch(baseUrl, WeatherQuery.City("НетТакого"))
            fail("Expected WeatherApiException")
        } catch (ex: WeatherApiException) {
            assertEquals(404, ex.statusCode)
            assertTrue(ex.isCityNotFound)
        }
    }

    @Test
    fun emptyDaysIsEmptyList() {
        responseCode = 200
        responseBody = """
            {
              "place": "Казань",
              "fetched_at": "2026-12-15T10:00:00+00:00",
              "source": "weatherapi.com",
              "current": {"temp_c": 2.0, "feels_like_c": 0.0, "condition": "rain", "precip_mm": 1.2, "wind_kph": 10.0},
              "days": []
            }
        """.trimIndent()

        val w = WeatherApiClient.fetch(baseUrl, WeatherQuery.City("Казань"))
        assertTrue(w.days.isEmpty())
        assertEquals(Condition.RAIN, w.condition)
    }
}
