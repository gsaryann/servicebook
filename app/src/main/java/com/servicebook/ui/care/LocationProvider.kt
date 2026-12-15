package com.servicebook.ui.care

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat

object LocationProvider {

    fun hasFinePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasCoarsePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasAnyPermission(context: Context): Boolean = hasFinePermission(context) || hasCoarsePermission(context)

    fun permissionLabel(context: Context): String = when {
        hasFinePermission(context) -> "Точная"
        hasCoarsePermission(context) -> "Приблизительная"
        else -> "Выключена"
    }

    @Suppress("MissingPermission")
    fun lastCoarse(context: Context): Pair<Double, Double>? {
        if (!hasAnyPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            try {
                if (!manager.isProviderEnabled(provider)) continue
                val loc = manager.getLastKnownLocation(provider) ?: continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            } catch (_: SecurityException) {
                // This provider requires a permission not currently granted (e.g. GPS_PROVIDER with coarse-only).
                continue
            } catch (_: Exception) {
                // Provider unavailable on this device
            }
        }
        return best?.let { it.latitude to it.longitude }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
