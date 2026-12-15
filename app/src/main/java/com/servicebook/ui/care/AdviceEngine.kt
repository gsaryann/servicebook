package com.servicebook.ui.care

import com.servicebook.data.weather.Condition
import com.servicebook.data.weather.DayForecast
import com.servicebook.data.weather.Weather
import com.servicebook.ui.screens.AppSeason
import com.servicebook.ui.screens.DRIVER_GUIDE_TOPICS
import com.servicebook.ui.screens.seasonalChecklistFor
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ActionKind {
    CHECKLIST,
    GUIDE
}

data class Advice(
    val itemId: String?,
    val topicId: String?,
    val title: String,
    val why: String,
    val weatherReason: String?,
    val actionKind: ActionKind
)

private data class MatchResult(
    val threshold: Threshold,
    val reason: String,
    val severityScore: Double,
    val fromForecastOnly: Boolean
)

fun formatTempCelsius(celsius: Double): String {
    val rounded = celsius.roundToInt()
    return when {
        rounded < 0 -> "\u2212${-rounded} °C"
        rounded > 0 -> "+$rounded °C"
        else -> "0 °C"
    }
}

fun conditionLabelRu(condition: Condition): String = when (condition) {
    Condition.CLEAR -> "Ясно"
    Condition.CLOUDY -> "Облачно"
    Condition.FOG -> "Туман"
    Condition.RAIN -> "Дождь"
    Condition.SLEET -> "Мокрый снег"
    Condition.SNOW -> "Снег"
    Condition.STORM -> "Гроза"
}

private fun tomorrowDay(weather: Weather, today: LocalDate): DayForecast? {
    val exact = weather.days.firstOrNull { it.date == today.plusDays(1) }
    if (exact != null) return exact
    return weather.days.firstOrNull { it.date.isAfter(today) }
}

private fun isSnowCondition(condition: Condition): Boolean =
    condition == Condition.SNOW || condition == Condition.SLEET

private fun isRainOrSleetCondition(condition: Condition): Boolean =
    condition == Condition.RAIN || condition == Condition.SLEET || condition == Condition.STORM

private fun evaluateThreshold(
    threshold: Threshold,
    weather: Weather,
    today: LocalDate,
    includeForecast: Boolean = true
): MatchResult? {
    val tomorrow = if (includeForecast) tomorrowDay(weather, today) else null

    // 1. Check current weather first (air tempC only — feelsLikeC is ignored)
    when (threshold.kind) {
        ThresholdKind.LE -> {
            val limit = threshold.celsius
            if (limit != null && weather.tempC <= limit) {
                val severity = abs(limit) * 100.0 + (limit - weather.tempC)
                return MatchResult(
                    threshold = threshold,
                    reason = "Актуально при ${formatTempCelsius(weather.tempC)}",
                    severityScore = severity,
                    fromForecastOnly = false
                )
            }
            if (threshold.onPrecip && isSnowCondition(weather.condition)) {
                return MatchResult(
                    threshold = threshold,
                    reason = "Актуально при снеге",
                    severityScore = 50.0,
                    fromForecastOnly = false
                )
            }
        }

        ThresholdKind.GE -> {
            val limit = threshold.celsius
            if (limit != null && weather.tempC >= limit) {
                val severity = limit * 100.0 + (weather.tempC - limit)
                return MatchResult(
                    threshold = threshold,
                    reason = "Актуально при ${formatTempCelsius(weather.tempC)}",
                    severityScore = severity,
                    fromForecastOnly = false
                )
            }
        }

        ThresholdKind.PRECIP_ONLY -> {
            if (threshold.onPrecip && isRainOrSleetCondition(weather.condition)) {
                val label = if (weather.condition == Condition.SLEET) {
                    "Актуально при мокром снеге"
                } else {
                    "Актуально в дождь"
                }
                return MatchResult(
                    threshold = threshold,
                    reason = label,
                    severityScore = 100.0,
                    fromForecastOnly = false
                )
            }
        }
    }

    // 2. Check tomorrow's forecast (LE uses minC, GE uses maxC, precip uses chance >= 50)
    if (tomorrow != null) {
        when (threshold.kind) {
            ThresholdKind.LE -> {
                val limit = threshold.celsius
                if (limit != null && tomorrow.minC <= limit) {
                    val severity = abs(limit) * 100.0 + (limit - tomorrow.minC) - 10.0
                    return MatchResult(
                        threshold = threshold,
                        reason = "Завтра ночью ${formatTempCelsius(tomorrow.minC)}",
                        severityScore = severity,
                        fromForecastOnly = true
                    )
                }
                if (threshold.onPrecip && tomorrow.snowChance >= PRECIP_CHANCE_THRESHOLD) {
                    return MatchResult(
                        threshold = threshold,
                        reason = "Завтра ожидается снег",
                        severityScore = 40.0,
                        fromForecastOnly = true
                    )
                }
            }

            ThresholdKind.GE -> {
                val limit = threshold.celsius
                if (limit != null && tomorrow.maxC >= limit) {
                    val severity = limit * 100.0 + (tomorrow.maxC - limit) - 10.0
                    return MatchResult(
                        threshold = threshold,
                        reason = "Завтра днём ${formatTempCelsius(tomorrow.maxC)}",
                        severityScore = severity,
                        fromForecastOnly = true
                    )
                }
            }

            ThresholdKind.PRECIP_ONLY -> {
                if (threshold.onPrecip &&
                    (tomorrow.rainChance >= PRECIP_CHANCE_THRESHOLD || tomorrow.snowChance >= PRECIP_CHANCE_THRESHOLD)
                ) {
                    return MatchResult(
                        threshold = threshold,
                        reason = "Завтра ожидаются осадки",
                        severityScore = 90.0,
                        fromForecastOnly = true
                    )
                }
            }
        }
    }

    return null
}

fun relevanceLabel(
    itemId: String,
    weather: Weather?,
    today: LocalDate = LocalDate.now()
): String? {
    if (weather == null) return null
    val threshold = ADVICE_THRESHOLDS.firstOrNull { it.itemId == itemId } ?: return null
    return evaluateThreshold(threshold, weather, today, includeForecast = true)?.reason
}

fun guideTopicFor(
    weather: Weather?,
    today: LocalDate = LocalDate.now()
): String? {
    if (weather == null) return null
    val matches = ADVICE_THRESHOLDS
        .filter { it.isGuideTopic }
        .mapNotNull { evaluateThreshold(it, weather, today, includeForecast = true) }
        .sortedByDescending { it.severityScore }
    return matches.firstOrNull()?.threshold?.itemId
}

fun forecastLine(
    weather: Weather?,
    today: LocalDate = LocalDate.now()
): String? {
    if (weather == null || weather.days.isEmpty()) return null
    val tomorrow = tomorrowDay(weather, today) ?: return null
    val base = when {
        tomorrow.minC <= 5.0 -> "Завтра ночью ${formatTempCelsius(tomorrow.minC)}"
        tomorrow.maxC >= 25.0 -> "Завтра днём ${formatTempCelsius(tomorrow.maxC)}"
        else -> "Завтра ${formatTempCelsius(tomorrow.minC)}…${formatTempCelsius(tomorrow.maxC)}"
    }
    val precipSuffix = when {
        tomorrow.snowChance >= PRECIP_CHANCE_THRESHOLD -> ", снег"
        tomorrow.rainChance >= PRECIP_CHANCE_THRESHOLD -> ", дождь"
        else -> ""
    }
    return base + precipSuffix
}

fun forecastTomorrowAdvice(
    season: AppSeason,
    weather: Weather?,
    checkedIds: Set<String>,
    today: LocalDate = LocalDate.now()
): Advice? {
    if (weather == null || weather.days.isEmpty()) return null
    val tomorrow = tomorrowDay(weather, today) ?: return null
    val checklist = seasonalChecklistFor(season)
    val checklistById = checklist.associateBy { it.id }

    val newlyRelevantTomorrow = checklist.mapIndexedNotNull { index, item ->
        if (item.id in checkedIds) return@mapIndexedNotNull null
        val threshold = ADVICE_THRESHOLDS.firstOrNull { !it.isGuideTopic && it.itemId == item.id }
            ?: return@mapIndexedNotNull null
        val currentMatch = evaluateThreshold(threshold, weather, today, includeForecast = false)
        if (currentMatch != null) return@mapIndexedNotNull null
        val fullMatch = evaluateThreshold(threshold, weather, today, includeForecast = true)
            ?: return@mapIndexedNotNull null
        if (!fullMatch.fromForecastOnly) return@mapIndexedNotNull null
        Triple(item, fullMatch, index)
    }.sortedWith(
        compareByDescending<Triple<com.servicebook.ui.screens.SeasonalCheckItem, MatchResult, Int>> { it.second.severityScore }
            .thenBy { it.third }
    )

    val top = newlyRelevantTomorrow.firstOrNull() ?: return null
    val item = checklistById[top.first.id] ?: return null
    return Advice(
        itemId = item.id,
        topicId = null,
        title = item.title,
        why = item.detail,
        weatherReason = top.second.reason,
        actionKind = ActionKind.CHECKLIST
    )
}

fun buildAdvice(
    season: AppSeason,
    weather: Weather?,
    checkedIds: Set<String>,
    today: LocalDate = LocalDate.now()
): List<Advice> {
    val checklist = seasonalChecklistFor(season)
    val unchecked = checklist.filter { it.id !in checkedIds }

    if (weather == null) {
        return unchecked.take(3).map { item ->
            Advice(
                itemId = item.id,
                topicId = null,
                title = item.title,
                why = item.detail,
                weatherReason = null,
                actionKind = ActionKind.CHECKLIST
            )
        }
    }

    val matchedChecklist = mutableListOf<Pair<Advice, Pair<Double, Int>>>()
    val seasonOnlyChecklist = mutableListOf<Advice>()

    unchecked.forEachIndexed { index, item ->
        val threshold = ADVICE_THRESHOLDS.firstOrNull { !it.isGuideTopic && it.itemId == item.id }
        val match = threshold?.let { evaluateThreshold(it, weather, today, includeForecast = true) }
        val advice = Advice(
            itemId = item.id,
            topicId = null,
            title = item.title,
            why = item.detail,
            weatherReason = match?.reason,
            actionKind = ActionKind.CHECKLIST
        )
        if (match != null) {
            matchedChecklist.add(advice to (match.severityScore to index))
        } else {
            seasonOnlyChecklist.add(advice)
        }
    }

    val sortedChecklist = matchedChecklist
        .sortedWith(
            compareByDescending<Pair<Advice, Pair<Double, Int>>> { it.second.first }
                .thenBy { it.second.second }
        )
        .map { it.first }

    val matchedGuide = ADVICE_THRESHOLDS
        .filter { it.isGuideTopic }
        .mapNotNull { threshold ->
            val match = evaluateThreshold(threshold, weather, today, includeForecast = true) ?: return@mapNotNull null
            val topic = DRIVER_GUIDE_TOPICS.firstOrNull { it.id == threshold.itemId } ?: return@mapNotNull null
            val summary = topic.warning ?: topic.steps.firstOrNull().orEmpty()
            Advice(
                itemId = null,
                topicId = topic.id,
                title = topic.chipLabel,
                why = summary,
                weatherReason = match.reason,
                actionKind = ActionKind.GUIDE
            ) to match.severityScore
        }
        .sortedByDescending { it.second }
        .map { it.first }
        .firstOrNull()

    val result = mutableListOf<Advice>()
    if (matchedGuide != null) {
        // Reserve up to 2 top weather-matched checklist items, then add the relevant guide topic
        result.addAll(sortedChecklist.take(2))
        result.add(matchedGuide)
        if (result.size < 3) {
            result.addAll(sortedChecklist.drop(2).take(3 - result.size))
        }
    } else {
        result.addAll(sortedChecklist.take(3))
    }

    if (result.size < 3) {
        result.addAll(seasonOnlyChecklist.take(3 - result.size))
    }

    return result.take(3)
}
