package com.servicebook.ui.care

import android.content.Context
import android.location.Geocoder
import java.util.Locale

class AndroidCityGeocoder(context: Context) : CityGeocoder {
    private val geocoder = Geocoder(context, Locale.getDefault())

    @Suppress("DEPRECATION")
    override fun reverseGeocode(latitude: Double, longitude: Double): GeocodedPlace? {
        if (!Geocoder.isPresent()) return null
        val address = geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() ?: return null
        return GeocodedPlace(
            locality = address.locality,
            subAdminArea = address.subAdminArea
        )
    }
}
