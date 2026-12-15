package com.servicebook.ui.care

import com.servicebook.data.weather.Condition
import com.servicebook.data.weather.Weather
import com.servicebook.ui.screens.AppSeason
import com.servicebook.ui.screens.effectiveSeason
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectiveSeasonTest {

    private fun weather(
        tempC: Double,
        condition: Condition = Condition.CLEAR,
        isDay: Boolean = true
    ) = Weather(
        place = "Test",
        fetchedAtMillis = 1_700_000_000_000L,
        tempC = tempC,
        feelsLikeC = tempC,
        condition = condition,
        precipMm = 0.0,
        windKph = 10.0,
        days = emptyList(),
        isDay = isDay
    )

    @Test
    fun lagosDecemberAt30IsSummer() {
        val dec = LocalDate.of(2026, 12, 15)
        assertEquals(AppSeason.SUMMER, effectiveSeason(dec, weather(30.0)))
    }

    @Test
    fun sochiJanuaryAt16IsSpring() {
        val jan = LocalDate.of(2027, 1, 15)
        assertEquals(AppSeason.SPRING, effectiveSeason(jan, weather(16.0, Condition.RAIN)))
    }

    @Test
    fun moscowDecemberAtMinus10StaysWinter() {
        val dec = LocalDate.of(2026, 12, 15)
        assertEquals(AppSeason.WINTER, effectiveSeason(dec, weather(-10.0, Condition.SNOW)))
    }

    @Test
    fun novemberFrostSwitchesToWinter() {
        val nov = LocalDate.of(2026, 11, 20)
        assertEquals(AppSeason.WINTER, effectiveSeason(nov, weather(-8.0, Condition.CLOUDY)))
    }

    @Test
    fun julyFreezingSwitchesToWinter() {
        val jul = LocalDate.of(2026, 7, 15)
        assertEquals(AppSeason.WINTER, effectiveSeason(jul, weather(-2.0, Condition.SNOW)))
    }

    @Test
    fun noWeatherFallsBackToCalendarSeason() {
        assertEquals(AppSeason.WINTER, effectiveSeason(LocalDate.of(2026, 12, 15), null))
        assertEquals(AppSeason.SUMMER, effectiveSeason(LocalDate.of(2026, 7, 15), null))
    }

    @Test
    fun lagosDecemberAdviceRecommendsCoolingAndOverheatNotWinterItems() {
        val dec = LocalDate.of(2026, 12, 15)
        val lagosWeather = weather(31.0, Condition.CLEAR)
        val season = effectiveSeason(dec, lagosWeather)
        val advice = buildAdvice(season, lagosWeather, emptySet(), dec)

        assertTrue(advice.any { it.itemId == "su1" })
        assertTrue(advice.any { it.topicId == "overheat" })
        assertFalse(advice.any { it.itemId?.startsWith("w") == true })
    }
}
