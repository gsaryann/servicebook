package com.servicebook.ui.care

import com.servicebook.data.weather.PlaceMode
import com.servicebook.data.weather.Weather
import java.time.LocalDate

data class CareUiState(
    val weatherAvailable: Boolean,
    val showUnavailableBlock: Boolean,
    val showAllowLocationButton: Boolean,
    val showChooseCityButton: Boolean,
    val temperatureText: String?,
    val conditionText: String?,
    val placeChipText: String?,
    val placeModeLabel: String?,
    val updatedAgoText: String?,
    val forecastText: String?,
    val advice: List<Advice>
)

fun LoadResult.weatherOrNull(): Weather? = when (this) {
    is LoadResult.Fresh -> weather
    is LoadResult.Stale -> weather
    is LoadResult.Failed -> saved
    LoadResult.NoLocation, LoadResult.CityNotFound -> null
}

fun careUiState(
    result: LoadResult,
    advice: List<Advice>,
    today: LocalDate,
    nowMs: Long = System.currentTimeMillis(),
    placeMode: PlaceMode = PlaceMode.AUTO
): CareUiState {
    val weather = result.weatherOrNull()
    if (weather == null) {
        return CareUiState(
            weatherAvailable = false,
            showUnavailableBlock = true,
            showAllowLocationButton = true,
            showChooseCityButton = true,
            temperatureText = null,
            conditionText = null,
            placeChipText = null,
            placeModeLabel = null,
            updatedAgoText = null,
            forecastText = null,
            advice = advice
        )
    }

    val isStale = result is LoadResult.Stale || result is LoadResult.Failed
    val updatedAgo = if (isStale) {
        val hours = ((nowMs - weather.fetchedAtMillis).coerceAtLeast(0L) / 3_600_000L).toInt().coerceAtLeast(1)
        "обновлено $hours ч назад"
    } else {
        null
    }

    val modeLabel = if (placeMode == PlaceMode.MANUAL) {
        "Ваш город: ${weather.place}"
    } else {
        "Определено: ${weather.place}"
    }

    return CareUiState(
        weatherAvailable = true,
        showUnavailableBlock = false,
        showAllowLocationButton = false,
        showChooseCityButton = false,
        temperatureText = formatTempCelsius(weather.tempC),
        conditionText = conditionLabelRu(weather.condition),
        placeChipText = "Где вы сейчас: ${weather.place}",
        placeModeLabel = modeLabel,
        updatedAgoText = updatedAgo,
        forecastText = forecastLine(weather, today),
        advice = advice
    )
}
