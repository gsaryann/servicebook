package com.servicebook.ui.care

import com.servicebook.data.FakeSharedPreferences
import com.servicebook.data.weather.Condition
import com.servicebook.data.weather.PlaceMode
import com.servicebook.data.weather.Weather
import com.servicebook.data.weather.WeatherApiException
import com.servicebook.data.weather.WeatherQuery
import com.servicebook.data.weather.WeatherStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WeatherLoaderTest {

    private lateinit var prefs: FakeSharedPreferences
    private var nowMs: Long = 1_700_000_000_000L
    private lateinit var store: WeatherStore

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        nowMs = 1_700_000_000_000L
        store = WeatherStore(prefs, clock = { nowMs })
    }

    private fun sampleWeather(place: String = "Москва", tempC: Double = -8.0, fetchedAt: Long = nowMs) =
        Weather(
            place = place,
            fetchedAtMillis = fetchedAt,
            tempC = tempC,
            feelsLikeC = tempC - 2.0,
            condition = Condition.SNOW,
            precipMm = 1.0,
            windKph = 12.0,
            days = emptyList()
        )

    @Test
    fun autoModeUsesRoundedCoords() = runBlocking {
        var receivedQuery: WeatherQuery? = null
        val loader = WeatherLoader(
            store = store,
            fetch = { q ->
                receivedQuery = q
                sampleWeather("Москва")
            },
            coarseLocation = { 55.7512 to 37.6184 },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh()
        assertTrue(res is LoadResult.Fresh)
        val coords = receivedQuery as WeatherQuery.Coords
        assertEquals(55.8, coords.lat, 0.0001)
        assertEquals(37.6, coords.lon, 0.0001)
    }


    @Test
    fun autoModePrefersGeocoderLocalityAndPersistsIt() = runBlocking {
        val loader = WeatherLoader(
            store = store,
            fetch = { sampleWeather("Октябрьский, Республика Башкортостан") },
            coarseLocation = { 54.48 to 53.47 },
            cityGeocoder = CityGeocoder { _, _ ->
                GeocodedPlace(locality = "Октябрьский", subAdminArea = "Октябрьский район")
            },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val result = loader.refresh() as LoadResult.Fresh

        assertEquals("Октябрьский", result.weather.place)
        assertEquals("Октябрьский", store.loadWeather()?.place)
    }

    @Test
    fun autoModeFallsBackToServerPlaceWhenGeocoderIsUnavailable() = runBlocking {
        val loader = WeatherLoader(
            store = store,
            fetch = { sampleWeather("Октябрьский, Республика Башкортостан") },
            coarseLocation = { 54.48 to 53.47 },
            cityGeocoder = CityGeocoder { _, _ -> null },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val result = loader.refresh() as LoadResult.Fresh

        assertEquals("Октябрьский, Республика Башкортостан", result.weather.place)
    }

    @Test
    fun manualModeUsesCityAndNeverAsksLocation() = runBlocking {
        store.setManualCity("Казань")
        var locationAsked = false
        var receivedQuery: WeatherQuery? = null
        val loader = WeatherLoader(
            store = store,
            fetch = { q ->
                receivedQuery = q
                sampleWeather("Казань")
            },
            coarseLocation = {
                locationAsked = true
                55.75 to 37.61
            },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh()
        assertFalse(locationAsked)
        assertTrue(res is LoadResult.Fresh)
        assertEquals(WeatherQuery.City("Казань"), receivedQuery)
    }

    @Test
    fun manualModeWinsEvenWhenGpsAvailable() = runBlocking {
        store.setManualCity("Сочи")
        val loader = WeatherLoader(
            store = store,
            fetch = { q ->
                when (q) {
                    is WeatherQuery.City -> sampleWeather(q.name, tempC = 18.0)
                    is WeatherQuery.Coords -> sampleWeather("Москва", tempC = -15.0)
                }
            },
            coarseLocation = { 55.75 to 37.61 },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh() as LoadResult.Fresh
        assertEquals("Сочи", res.weather.place)
        assertEquals(18.0, res.weather.tempC, 0.001)
    }

    @Test
    fun autoModeWithoutLocationReturnsNoLocation() = runBlocking {
        val loader = WeatherLoader(
            store = store,
            fetch = { error("should not fetch") },
            coarseLocation = { null },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh()
        assertEquals(LoadResult.NoLocation, res)
    }

    @Test
    fun autoModeWithoutLocationButSavedFreshWeatherShowsStale() = runBlocking {
        val saved = sampleWeather("Казань", fetchedAt = nowMs - 2 * 3_600_000L)
        store.saveWeather(saved)
        val loader = WeatherLoader(
            store = store,
            fetch = { error("should not fetch") },
            coarseLocation = { null },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh()
        assertTrue(res is LoadResult.Stale)
        assertEquals("Казань", (res as LoadResult.Stale).weather.place)
    }

    @Test
    fun networkFailureKeepsSavedWeatherUnder6h() = runBlocking {
        val saved = sampleWeather("Москва", fetchedAt = nowMs - 3 * 3_600_000L)
        store.saveWeather(saved)
        val loader = WeatherLoader(
            store = store,
            fetch = { throw WeatherApiException("network down", 502) },
            coarseLocation = { 55.75 to 37.61 },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh() as LoadResult.Failed
        assertEquals("Москва", res.saved?.place)
    }

    @Test
    fun weatherOlderThanSixHoursIsAbsent() = runBlocking {
        val old = sampleWeather("Москва", fetchedAt = nowMs)
        store.saveWeather(old)
        nowMs += 6 * 3_600_000L + 1_000L
        val loader = WeatherLoader(
            store = store,
            fetch = { throw WeatherApiException("offline", 0) },
            coarseLocation = { 55.75 to 37.61 },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh() as LoadResult.Failed
        assertNull(res.saved)
    }

    @Test
    fun failedCitySearchKeepsPreviousChoiceAndWeather() = runBlocking {
        store.setManualCity("Казань")
        val saved = sampleWeather("Казань")
        store.saveWeather(saved)

        val loader = WeatherLoader(
            store = store,
            fetch = { throw WeatherApiException("city not found", 404) },
            coarseLocation = { null },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.chooseCity("НесуществующийГород123")
        assertEquals(LoadResult.CityNotFound, res)
        assertEquals(PlaceMode.MANUAL, store.placeMode)
        assertEquals("Казань", store.manualCity)
        assertEquals("Казань", store.loadWeather()?.place)
    }

    @Test
    fun chooseAutoSwitchesModeAndKeepsCityText() {
        store.setManualCity("Казань")
        val loader = WeatherLoader(
            store = store,
            fetch = { sampleWeather() },
            coarseLocation = { null },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        loader.chooseAuto()
        assertEquals(PlaceMode.AUTO, store.placeMode)
        assertEquals("Казань", store.manualCity)
    }

    @Test
    fun successfulFetchIsSaved() = runBlocking {
        val fresh = sampleWeather("Пермь", tempC = -14.0)
        val loader = WeatherLoader(
            store = store,
            fetch = { fresh },
            coarseLocation = { 58.01 to 56.25 },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.refresh()
        assertTrue(res is LoadResult.Fresh)
        val loaded = store.loadWeather()
        assertEquals("Пермь", loaded?.place)
        assertEquals(-14.0, loaded?.tempC ?: 0.0, 0.001)
    }

    @Test
    fun manualCyrillicCityDropsEnglishRegionSuffixFromServer() = runBlocking {
        val loader = WeatherLoader(
            store = store,
            fetch = { sampleWeather("Лос-Анджелес, California", tempC = 22.0) },
            coarseLocation = { null },
            clock = { nowMs },
            dispatcher = Dispatchers.Unconfined
        )

        val res = loader.chooseCity("лос-анджелес") as LoadResult.Fresh
        assertEquals("Лос-анджелес", res.weather.place)
        assertEquals("Лос-анджелес", store.manualCity)
    }
}
