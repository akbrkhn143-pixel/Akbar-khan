package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val bearing: Double,
    val accuracyMeters: Double,
    val timestampMs: Long
)

class LocationTracker(private val context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context.applicationContext)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentFix(): GpsFix? {
        if (!hasLocationPermission()) return null
        val fresh = try {
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
        } catch (_: Exception) {
            null
        }
        val location: Location? = fresh ?: try {
            fusedClient.lastLocation.await()
        } catch (_: Exception) {
            null
        }
        return location?.toGpsFix()
    }

    @SuppressLint("MissingPermission")
    fun locationUpdates(intervalMs: Long = 15_000L): Flow<GpsFix> = callbackFlow {
        if (!hasLocationPermission()) {
            close(SecurityException("Location permission not granted"))
            return@callbackFlow
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(8_000L)
            .setMinUpdateDistanceMeters(15f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    trySend(loc.toGpsFix())
                }
            }
        }

        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }

    private fun Location.toGpsFix(): GpsFix = GpsFix(
        latitude = latitude,
        longitude = longitude,
        speedKmh = if (hasSpeed()) (speed * 3.6).coerceAtLeast(0.0) else 0.0,
        bearing = if (hasBearing()) bearing.toDouble().coerceIn(0.0, 360.0) else 0.0,
        accuracyMeters = if (hasAccuracy()) accuracy.toDouble().coerceAtLeast(0.0) else 0.0,
        timestampMs = if (time > 0L) time else System.currentTimeMillis()
    )
}
