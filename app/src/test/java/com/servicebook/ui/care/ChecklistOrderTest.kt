package com.servicebook.ui.care

import com.servicebook.data.weather.Condition
import com.servicebook.data.weather.Weather
import com.servicebook.ui.screens.AppSeason
import com.servicebook.ui.screens.orderChecklistItems
import com.servicebook.ui.screens.seasonalChecklistFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistOrderTest {

    private fun sampleWeather(tempC: Double, condition: Condition = Condition.CLOUDY) = Weather(
        place = "Москва",
        fetchedAtMillis = 1_700_000_000_000L,
        tempC = tempC,
        feelsLikeC = tempC,
        condition = condition,
        precipMm = 0.0,
        windKph = 8.0,
        days = emptyList()
    )

    @Test
    fun orderPutsRelevantFirstKeepingOriginalOrder() {
        val items = seasonalChecklistFor(AppSeason.WINTER)
        // At -12 C: relevant are w1 (<= -10), w3 (<= 0), w4 (<= -5), w5 (<= -5)
        // Not relevant: w2 (<= -20), w6 (<= -15)
        val ordered = orderChecklistItems(items, sampleWeather(-12.0))
        assertEquals(listOf("w1", "w3", "w4", "w5", "w2", "w6"), ordered.map { it.id })
    }

    @Test
    fun orderWithoutWeatherIsOriginal() {
        val items = seasonalChecklistFor(AppSeason.WINTER)
        val ordered = orderChecklistItems(items, null)
        assertEquals(items.map { it.id }, ordered.map { it.id })
    }

    @Test
    fun orderComputedOnceMeansSameInputSameOutput() {
        val items = seasonalChecklistFor(AppSeason.AUTUMN)
        val w = sampleWeather(4.0, Condition.RAIN)
        val first = orderChecklistItems(items, w, checkedIds = setOf("au1"))
        val second = orderChecklistItems(items, w, checkedIds = setOf("au1"))
        assertEquals(first, second)
        // Checked item au1 goes to the bottom
        assertEquals("au1", first.last().id)
        // Unchecked relevant items (au3, au4 at <= +5) come before non-relevant (au2)
        assertTrue(first.indexOfFirst { it.id == "au3" } < first.indexOfFirst { it.id == "au2" })
    }
}
