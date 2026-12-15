package com.servicebook.ui.care

import org.junit.Assert.assertEquals
import org.junit.Test

class CityNameResolverTest {

    @Test
    fun prefersLocalityOverSubAdminArea() {
        val geocoder = CityGeocoder { _, _ ->
            GeocodedPlace(locality = "Уфа", subAdminArea = "Уфимский район")
        }

        assertEquals("Уфа", resolveCityName(geocoder, 54.7, 55.9, "Республика Башкортостан"))
    }

    @Test
    fun usesSubAdminAreaWhenLocalityIsMissing() {
        val geocoder = CityGeocoder { _, _ ->
            GeocodedPlace(locality = " ", subAdminArea = "Октябрьский район")
        }

        assertEquals("Октябрьский район", resolveCityName(geocoder, 54.48, 53.47, "Октябрьский, Республика Башкортостан"))
    }

    @Test
    fun fallsBackToServerPlaceWhenGeocoderReturnsNothing() {
        val geocoder = CityGeocoder { _, _ -> null }

        assertEquals(
            "Октябрьский, Республика Башкортостан",
            resolveCityName(geocoder, 54.48, 53.47, "Октябрьский, Республика Башкортостан")
        )
    }

    @Test
    fun fallsBackToServerPlaceWhenGeocoderThrows() {
        val geocoder = CityGeocoder { _, _ -> throw IllegalStateException("Geocoder unavailable") }

        assertEquals(
            "Октябрьский, Республика Башкортостан",
            resolveCityName(geocoder, 54.48, 53.47, "Октябрьский, Республика Башкортостан")
        )
    }
}
