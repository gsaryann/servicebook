package com.servicebook.ui.care

import com.servicebook.data.weather.Condition
import com.servicebook.data.weather.DayForecast
import com.servicebook.data.weather.Weather
import com.servicebook.ui.screens.AppSeason
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdviceEngineTest {

    private val today = LocalDate.of(2026, 12, 15)

    private fun sampleWeather(
        tempC: Double,
        feelsLikeC: Double = tempC,
        condition: Condition = Condition.CLOUDY,
        days: List<DayForecast> = emptyList()
    ) = Weather(
        place = "Москва",
        fetchedAtMillis = 1_700_000_000_000L,
        tempC = tempC,
        feelsLikeC = feelsLikeC,
        condition = condition,
        precipMm = 0.0,
        windKph = 10.0,
        days = days
    )

    @Test
    fun winterAtMinus12ShowsBatteryAndWasherFirst() {
        val weather = sampleWeather(tempC = -12.0)
        val advice = buildAdvice(AppSeason.WINTER, weather, emptySet(), today)
        assertTrue(advice.size in 2..3)
        assertEquals("w1", advice[0].itemId)
        assertEquals("w4", advice[1].itemId)
    }

    @Test
    fun winterAtMinus27AddsSparkPlugsAndFrostTopic() {
        val weather = sampleWeather(tempC = -27.0)
        val advice = buildAdvice(AppSeason.WINTER, weather, emptySet(), today)
        val itemIds = advice.mapNotNull { it.itemId }
        val topicIds = advice.mapNotNull { it.topicId }
        assertTrue("Expected w2 in $advice", "w2" in itemIds)
        assertTrue("Expected frost guide topic in $advice", "frost" in topicIds)
    }

    @Test
    fun checkedItemIsExcluded() {
        val weather = sampleWeather(tempC = -12.0)
        val advice = buildAdvice(AppSeason.WINTER, weather, setOf("w1"), today)
        assertFalse(advice.any { it.itemId == "w1" })
    }

    @Test
    fun neverMoreThanThree() {
        val weather = sampleWeather(tempC = -30.0, condition = Condition.SNOW)
        val advice = buildAdvice(AppSeason.WINTER, weather, emptySet(), today)
        assertEquals(3, advice.size)
    }

    @Test
    fun noWeatherReturnsSeasonOnlyInChecklistOrder() {
        val advice = buildAdvice(AppSeason.WINTER, null, emptySet(), today)
        assertEquals(listOf("w1", "w2", "w3"), advice.map { it.itemId })
        assertTrue(advice.all { it.weatherReason == null })
    }

    @Test
    fun summerAt30ShowsCoolingAndOverheat() {
        val weather = sampleWeather(tempC = 30.0, condition = Condition.CLEAR)
        val advice = buildAdvice(AppSeason.SUMMER, weather, emptySet(), LocalDate.of(2026, 7, 15))
        assertTrue(advice.any { it.itemId == "su1" })
        assertTrue(advice.any { it.topicId == "overheat" && it.actionKind == ActionKind.GUIDE })
    }

    @Test
    fun autumnRainShowsAu1() {
        val weather = sampleWeather(tempC = 10.0, condition = Condition.RAIN)
        val advice = buildAdvice(AppSeason.AUTUMN, weather, emptySet(), LocalDate.of(2026, 10, 15))
        assertEquals("au1", advice.first().itemId)
    }

    @Test
    fun forecastNightMinimumUsedForLeRules() {
        val tomorrow = today.plusDays(1)
        val weather = sampleWeather(
            tempC = 2.0,
            days = listOf(
                DayForecast(today, minC = 0.0, maxC = 3.0, rainChance = 0, snowChance = 0),
                DayForecast(tomorrow, minC = -27.0, maxC = -15.0, rainChance = 0, snowChance = 20)
            )
        )
        val advice = buildAdvice(AppSeason.WINTER, weather, emptySet(), today)
        assertTrue("Expected w2 relevant via tomorrow night minimum in $advice", advice.any { it.itemId == "w2" })
    }

    @Test
    fun precipExpectedWhenChanceAtLeast50() {
        val tomorrow = today.plusDays(1)
        val weather50 = sampleWeather(
            tempC = 12.0,
            condition = Condition.CLOUDY,
            days = listOf(
                DayForecast(today, minC = 10.0, maxC = 14.0, rainChance = 0, snowChance = 0),
                DayForecast(tomorrow, minC = 9.0, maxC = 13.0, rainChance = 50, snowChance = 0)
            )
        )
        val weather49 = sampleWeather(
            tempC = 12.0,
            condition = Condition.CLOUDY,
            days = listOf(
                DayForecast(today, minC = 10.0, maxC = 14.0, rainChance = 0, snowChance = 0),
                DayForecast(tomorrow, minC = 9.0, maxC = 13.0, rainChance = 49, snowChance = 0)
            )
        )
        assertNotNull(relevanceLabel("au1", weather50, today))
        assertNull(relevanceLabel("au1", weather49, today))
    }

    @Test
    fun forecastLineNullWhenNoDays() {
        val weather = sampleWeather(tempC = -10.0, days = emptyList())
        assertNull(forecastLine(weather, today))
        assertNull(forecastLine(null, today))
    }

    @Test
    fun feelsLikeIgnored() {
        // Air temp is -5, feelsLike is -25 -> w2 (<= -20) must NOT trigger
        val weather = sampleWeather(tempC = -5.0, feelsLikeC = -25.0)
        assertNull(relevanceLabel("w2", weather))
        assertNull(guideTopicFor(weather))
    }

    @Test
    fun relevanceLabelFormatsMinusSign() {
        val weather = sampleWeather(tempC = -12.0)
        val label = relevanceLabel("w1", weather)
        assertEquals("Актуально при \u221212 °C", label)
    }
}
