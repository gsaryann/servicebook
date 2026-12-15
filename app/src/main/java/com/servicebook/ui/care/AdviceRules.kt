package com.servicebook.ui.care

import com.servicebook.ui.screens.AppSeason

enum class ThresholdKind {
    LE,
    GE,
    PRECIP_ONLY
}

/**
 * Single source of truth for weather-based care recommendations.
 * Values are general recommendations, never manufacturer norms.
 */
data class Threshold(
    val itemId: String,
    val season: AppSeason?,
    val kind: ThresholdKind,
    val celsius: Double?,
    val onPrecip: Boolean,
    val isGuideTopic: Boolean = false
)

val ADVICE_THRESHOLDS: List<Threshold> = listOf(
    // Winter checklist
    Threshold(itemId = "w1", season = AppSeason.WINTER, kind = ThresholdKind.LE, celsius = -10.0, onPrecip = false),
    Threshold(itemId = "w2", season = AppSeason.WINTER, kind = ThresholdKind.LE, celsius = -20.0, onPrecip = false),
    Threshold(itemId = "w3", season = AppSeason.WINTER, kind = ThresholdKind.LE, celsius = 0.0, onPrecip = true),
    Threshold(itemId = "w4", season = AppSeason.WINTER, kind = ThresholdKind.LE, celsius = -5.0, onPrecip = true),
    Threshold(itemId = "w5", season = AppSeason.WINTER, kind = ThresholdKind.LE, celsius = -5.0, onPrecip = false),
    Threshold(itemId = "w6", season = AppSeason.WINTER, kind = ThresholdKind.LE, celsius = -15.0, onPrecip = false),
    // Spring checklist
    Threshold(itemId = "sp1", season = AppSeason.SPRING, kind = ThresholdKind.GE, celsius = 7.0, onPrecip = false),
    // Summer checklist
    Threshold(itemId = "su1", season = AppSeason.SUMMER, kind = ThresholdKind.GE, celsius = 25.0, onPrecip = false),
    Threshold(itemId = "su2", season = AppSeason.SUMMER, kind = ThresholdKind.GE, celsius = 25.0, onPrecip = false),
    Threshold(itemId = "su3", season = AppSeason.SUMMER, kind = ThresholdKind.GE, celsius = 25.0, onPrecip = false),
    // Autumn checklist
    Threshold(itemId = "au1", season = AppSeason.AUTUMN, kind = ThresholdKind.PRECIP_ONLY, celsius = null, onPrecip = true),
    Threshold(itemId = "au3", season = AppSeason.AUTUMN, kind = ThresholdKind.LE, celsius = 5.0, onPrecip = false),
    Threshold(itemId = "au4", season = AppSeason.AUTUMN, kind = ThresholdKind.LE, celsius = 5.0, onPrecip = false),
    // Driver guide topics (any season)
    Threshold(itemId = "frost", season = null, kind = ThresholdKind.LE, celsius = -10.0, onPrecip = false, isGuideTopic = true),
    Threshold(itemId = "overheat", season = null, kind = ThresholdKind.GE, celsius = 30.0, onPrecip = false, isGuideTopic = true)
)

val GUIDE_TO_CHECKLIST_ITEM: Map<String, String> = mapOf(
    "frost" to "w1",
    "overheat" to "su1"
)

const val PRECIP_CHANCE_THRESHOLD = 50

const val CARE_DISCLAIMER =
    "Советы носят общий рекомендательный характер. Точные параметры для вашей модели смотрите в руководстве производителя."

const val WEATHER_CREDIT = "Погода: WeatherAPI.com"
