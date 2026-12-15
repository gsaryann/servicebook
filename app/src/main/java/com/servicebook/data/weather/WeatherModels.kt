package com.servicebook.data.weather

import java.time.LocalDate
import kotlin.math.roundToInt

enum class Condition(val apiValue: String, val labelRu: String) {
    CLEAR("clear", "Ясно"),
    CLOUDY("cloudy", "Облачно"),
    FOG("fog", "Туман"),
    RAIN("rain", "Дождь"),
    SLEET("sleet", "Мокрый снег"),
    SNOW("snow", "Снег"),
    STORM("storm", "Гроза");

    companion object {
        fun fromApi(value: String?): Condition {
            val lower = value?.trim()?.lowercase() ?: return CLOUDY
            return values().firstOrNull { it.apiValue == lower } ?: CLOUDY
        }
    }
}

data class DayForecast(
    val date: LocalDate,
    val minC: Double,
    val maxC: Double,
    val rainChance: Int,
    val snowChance: Int
)

data class Weather(
    val place: String,
    val fetchedAtMillis: Long,
    val tempC: Double,
    val feelsLikeC: Double,
    val condition: Condition,
    val precipMm: Double,
    val windKph: Double,
    val days: List<DayForecast>,
    val isDay: Boolean = true
)

sealed class WeatherQuery {
    data class Coords(val lat: Double, val lon: Double) : WeatherQuery() {
        companion object {
            fun roundTenth(v: Double): Double = (v * 10.0).roundToInt() / 10.0
            fun rounded(lat: Double, lon: Double): Coords = Coords(roundTenth(lat), roundTenth(lon))
        }
    }

    data class City(val name: String) : WeatherQuery()
}

enum class PlaceMode {
    AUTO,
    MANUAL
}
