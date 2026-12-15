package com.servicebook.ui.care

import com.servicebook.data.weather.Condition
import com.servicebook.data.weather.DayForecast
import com.servicebook.data.weather.PlaceMode
import com.servicebook.data.weather.Weather
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareUiStateTest {

    private val today = LocalDate.of(2026, 12, 15)
    private val nowMs = 1_700_000_000_000L

    private fun sampleWeather(
        place: String = "Казань",
        tempC: Double = -12.0,
        fetchedAt: Long = nowMs,
        days: List<DayForecast> = listOf(
            DayForecast(today, -15.0, -8.0, 0, 20),
            DayForecast(today.plusDays(1), -27.0, -18.0, 0, 60)
        )
    ) = Weather(
        place = place,
        fetchedAtMillis = fetchedAt,
        tempC = tempC,
        feelsLikeC = tempC - 3.0,
        condition = Condition.SNOW,
        precipMm = 1.5,
        windKph = 14.0,
        days = days
    )

    @Test
    fun noWeatherShowsUnavailableBlockWithBothButtons() {
        val state = careUiState(LoadResult.NoLocation, emptyList(), today, nowMs)
        assertFalse(state.weatherAvailable)
        assertTrue(state.showUnavailableBlock)
        assertTrue(state.showAllowLocationButton)
        assertTrue(state.showChooseCityButton)
        assertNull(state.forecastText)
    }

    @Test
    fun staleWeatherShowsUpdatedHoursAgo() {
        val w = sampleWeather(fetchedAt = nowMs - 3 * 3_600_000L)
        val state = careUiState(LoadResult.Stale(w), emptyList(), today, nowMs)
        assertTrue(state.weatherAvailable)
        assertFalse(state.showUnavailableBlock)
        assertEquals("обновлено 3 ч назад", state.updatedAgoText)
    }

    @Test
    fun freshWeatherShowsPlaceChipAndForecastLine() {
        val w = sampleWeather(place = "Москва", tempC = -12.0)
        val state = careUiState(LoadResult.Fresh(w), emptyList(), today, nowMs)
        assertTrue(state.weatherAvailable)
        assertEquals("\u221212 °C", state.temperatureText)
        assertEquals("Снег", state.conditionText)
        assertNotNull(state.placeChipText)
        assertTrue(state.placeChipText!!.contains("Москва"))
        assertNotNull(state.forecastText)
        assertTrue(state.forecastText!!.contains("\u221227 °C"))
        assertNull(state.updatedAgoText)
    }

    @Test
    fun zeroDaysHidesForecastLine() {
        val w = sampleWeather(days = emptyList())
        val state = careUiState(LoadResult.Fresh(w), emptyList(), today, nowMs)
        assertNull(state.forecastText)
    }

    @Test
    fun placeChipTextUsesProviderPlace() {
        val w = sampleWeather(place = "Пермь")
        val autoState = careUiState(LoadResult.Fresh(w), emptyList(), today, nowMs, PlaceMode.AUTO)
        val manualState = careUiState(LoadResult.Fresh(w), emptyList(), today, nowMs, PlaceMode.MANUAL)
        assertTrue(autoState.placeChipText!!.contains("Пермь"))
        assertTrue(manualState.placeChipText!!.contains("Пермь"))
    }
}
