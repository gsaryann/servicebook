package com.servicebook.data.weather

import com.servicebook.data.FakeSharedPreferences
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class WeatherStoreTest {

    private lateinit var prefs: FakeSharedPreferences
    private var nowMillis: Long = 1_700_000_000_000L
    private lateinit var store: WeatherStore

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        nowMillis = 1_700_000_000_000L
        store = WeatherStore(prefs) { nowMillis }
    }

    private fun sampleWeather(fetchedAt: Long = nowMillis): Weather = Weather(
        place = "Пермь",
        fetchedAtMillis = fetchedAt,
        tempC = -11.0,
        feelsLikeC = -15.0,
        condition = Condition.SNOW,
        precipMm = 0.5,
        windKph = 11.0,
        days = listOf(DayForecast(LocalDate.of(2026, 12, 16), -20.0, -12.0, 0, 75))
    )

    @Test
    fun loadReturnsFreshWeather() {
        store.saveWeather(sampleWeather(nowMillis))
        nowMillis += 5L * 3600L * 1000L // 5 hours later (< 6 h)
        val loaded = store.loadWeather()
        assertNotNull(loaded)
        assertEquals("Пермь", loaded!!.place)
        assertEquals(Condition.SNOW, loaded.condition)
        assertEquals(1, loaded.days.size)
    }

    @Test
    fun loadReturnsNullAfterSixHours() {
        store.saveWeather(sampleWeather(nowMillis))
        nowMillis += 6L * 3600L * 1000L + 1L // > 6 hours
        assertNull(store.loadWeather())
    }

    @Test
    fun manualCityPersistsAndSwitchesModeToManual() {
        assertEquals(PlaceMode.AUTO, store.placeMode)
        assertNull(store.manualCity)

        store.setManualCity("Казань")
        assertEquals(PlaceMode.MANUAL, store.placeMode)
        assertEquals("Казань", store.manualCity)

        val reloaded = WeatherStore(prefs) { nowMillis }
        assertEquals(PlaceMode.MANUAL, reloaded.placeMode)
        assertEquals("Казань", reloaded.manualCity)
    }

    @Test
    fun setAutoKeepsCityButChangesMode() {
        store.setManualCity("Казань")
        store.setAuto()
        assertEquals(PlaceMode.AUTO, store.placeMode)
        assertEquals("Казань", store.manualCity)
    }
}
