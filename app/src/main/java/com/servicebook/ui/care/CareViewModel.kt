package com.servicebook.ui.care

import android.content.Context
import com.servicebook.BuildConfig
import com.servicebook.data.weather.PlaceMode
import com.servicebook.data.weather.Weather
import com.servicebook.data.weather.WeatherApiClient
import com.servicebook.data.weather.WeatherApiException
import com.servicebook.data.weather.WeatherQuery
import com.servicebook.data.weather.WeatherStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

sealed class LoadResult {
    data class Fresh(val weather: Weather) : LoadResult()
    data class Stale(val weather: Weather) : LoadResult()
    data object NoLocation : LoadResult()
    data class Failed(val saved: Weather?) : LoadResult()
    data object CityNotFound : LoadResult()
}

class WeatherLoader(
    private val store: WeatherStore,
    private val fetch: (WeatherQuery) -> Weather,
    private val coarseLocation: () -> Pair<Double, Double>?,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val cityGeocoder: CityGeocoder = CityGeocoder { _, _ -> null }
) {

    fun savedWeather(): Weather? = store.loadWeather()

    suspend fun refresh(): LoadResult = withContext(dispatcher) {
        if (store.placeMode == PlaceMode.MANUAL) {
            val city = store.manualCity?.trim()
            if (!city.isNullOrBlank()) {
                val res = fetchAndSave(WeatherQuery.City(city))
                if (res is LoadResult.Fresh) {
                    val localized = localizeManualCity(city, res.weather)
                    if (localized.place != city) {
                        store.setManualCity(localized.place)
                    }
                    if (localized != res.weather) {
                        store.saveWeather(localized)
                        return@withContext LoadResult.Fresh(localized)
                    }
                }
                return@withContext res
            }
        }

        val coords = coarseLocation()
        if (coords == null) {
            val saved = store.loadWeather()
            return@withContext if (saved != null) LoadResult.Stale(saved) else LoadResult.NoLocation
        }

        val result = fetchAndSave(WeatherQuery.Coords.rounded(coords.first, coords.second))
        if (result is LoadResult.Fresh) {
            val cityName = resolveCityName(
                geocoder = cityGeocoder,
                latitude = coords.first,
                longitude = coords.second,
                fallback = result.weather.place
            )
            if (cityName != result.weather.place) {
                val weatherWithCity = result.weather.copy(place = cityName)
                store.saveWeather(weatherWithCity)
                return@withContext LoadResult.Fresh(weatherWithCity)
            }
        }
        result
    }

    suspend fun chooseCity(name: String): LoadResult = withContext(dispatcher) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return@withContext LoadResult.CityNotFound
        return@withContext try {
            val weather = fetch(WeatherQuery.City(trimmed))
            val localizedWeather = localizeManualCity(trimmed, weather)
            store.setManualCity(localizedWeather.place)
            store.saveWeather(localizedWeather)
            LoadResult.Fresh(localizedWeather)
        } catch (e: WeatherApiException) {
            if (e.isCityNotFound) LoadResult.CityNotFound else LoadResult.Failed(store.loadWeather())
        } catch (_: Exception) {
            LoadResult.Failed(store.loadWeather())
        }
    }

    private fun localizeManualCity(inputCity: String, weather: Weather): Weather {
        val hasCyrillicInput = inputCity.any { it in '\u0400'..'\u04FF' }
        val hasLatinAnywhere = weather.place.any { it in 'A'..'Z' || it in 'a'..'z' } ||
            inputCity.any { it in 'A'..'Z' || it in 'a'..'z' }
        val displayCity = if (hasCyrillicInput && hasLatinAnywhere) {
            val cyrillicParts = inputCity.split(",")
                .map { it.trim() }
                .filter { part -> part.isNotEmpty() && !part.any { it in 'A'..'Z' || it in 'a'..'z' } }
            val cleaned = cyrillicParts.joinToString(", ")
                .ifBlank { inputCity.substringBefore(",").trim().ifBlank { inputCity.trim() } }
            cleaned.replaceFirstChar { it.titlecase() }
        } else {
            weather.place.ifBlank { inputCity }
        }
        return if (displayCity != weather.place) weather.copy(place = displayCity) else weather
    }

    fun chooseAuto() {
        store.setAuto()
    }

    private fun fetchAndSave(query: WeatherQuery): LoadResult {
        return try {
            val weather = fetch(query)
            store.saveWeather(weather)
            LoadResult.Fresh(weather)
        } catch (e: WeatherApiException) {
            if (e.isCityNotFound) LoadResult.CityNotFound else LoadResult.Failed(store.loadWeather())
        } catch (_: Exception) {
            LoadResult.Failed(store.loadWeather())
        }
    }
}

/**
 * Process-wide weather state holder shared between DashboardScreen and CareScreen.
 * Shows cached weather immediately so cold-starting backend never blocks the UI.
 */
object CareWeatherHolder {

    private var initialized = false
    private lateinit var store: WeatherStore
    private lateinit var loader: WeatherLoader

    private val _loadResult = MutableStateFlow<LoadResult>(LoadResult.NoLocation)
    val loadResult: StateFlow<LoadResult> = _loadResult.asStateFlow()

    private val _placeMode = MutableStateFlow(PlaceMode.AUTO)
    val placeMode: StateFlow<PlaceMode> = _placeMode.asStateFlow()

    private val _manualCity = MutableStateFlow<String?>(null)
    val manualCity: StateFlow<String?> = _manualCity.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _cityError = MutableStateFlow<String?>(null)
    val cityError: StateFlow<String?> = _cityError.asStateFlow()

    fun ensureInitialized(context: Context) {
        if (initialized) return
        val appCtx = context.applicationContext
        store = WeatherStore.create(appCtx)
        loader = WeatherLoader(
            store = store,
            fetch = { query -> WeatherApiClient.fetch(BuildConfig.AUTH_API_BASE_URL, query) },
            coarseLocation = { LocationProvider.lastCoarse(appCtx) },
            cityGeocoder = AndroidCityGeocoder(appCtx)
        )
        _placeMode.value = store.placeMode
        _manualCity.value = store.manualCity
        val cached = store.loadWeather()
        _loadResult.value = if (cached != null) LoadResult.Stale(cached) else LoadResult.NoLocation
        initialized = true
    }

    fun hasPromptedLocationOnce(context: Context): Boolean {
        ensureInitialized(context)
        return store.hasPromptedLocationOnce
    }

    fun markLocationPrompted(context: Context) {
        ensureInitialized(context)
        store.hasPromptedLocationOnce = true
    }

    suspend fun refresh(context: Context) {
        ensureInitialized(context)
        _isLoading.value = true
        try {
            val result = loader.refresh()
            _placeMode.value = store.placeMode
            _manualCity.value = store.manualCity
            _loadResult.value = result
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun chooseCity(context: Context, name: String): Boolean {
        ensureInitialized(context)
        _isLoading.value = true
        _cityError.value = null
        return try {
            val result = loader.chooseCity(name)
            _placeMode.value = store.placeMode
            _manualCity.value = store.manualCity
            when (result) {
                is LoadResult.Fresh -> {
                    _loadResult.value = result
                    true
                }
                is LoadResult.CityNotFound -> {
                    _cityError.value = "Город не найден, проверьте название"
                    false
                }
                else -> {
                    _cityError.value = "Не удалось связаться с сервером, попробуйте позже"
                    false
                }
            }
        } finally {
            _isLoading.value = false
        }
    }

    fun clearCityError() {
        _cityError.value = null
    }

    suspend fun chooseAuto(context: Context) {
        ensureInitialized(context)
        loader.chooseAuto()
        _placeMode.value = store.placeMode
        _cityError.value = null
        refresh(context)
    }
}
