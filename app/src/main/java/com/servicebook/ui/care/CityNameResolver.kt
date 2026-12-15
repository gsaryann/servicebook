package com.servicebook.ui.care

data class GeocodedPlace(
    val locality: String?,
    val subAdminArea: String?
)

fun interface CityGeocoder {
    fun reverseGeocode(latitude: Double, longitude: Double): GeocodedPlace?
}

/** Prefer a city from Android Geocoder and fall back to the server's place. */
fun resolveCityName(
    geocoder: CityGeocoder,
    latitude: Double,
    longitude: Double,
    fallback: String
): String {
    val address = try {
        geocoder.reverseGeocode(latitude, longitude)
    } catch (_: Exception) {
        null
    }

    return address?.locality?.trim()?.takeIf { it.isNotEmpty() }
        ?: address?.subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
        ?: fallback.trim()
}
