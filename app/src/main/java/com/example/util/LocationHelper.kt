package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.example.service.BloodAlertForegroundService
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class LocationDetails(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val addressSnippet: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

object LocationHelper {
    private const val TAG = "LocationHelper"

    /**
     * Opens system location settings so the user can enable GPS directly.
     */
    fun openLocationSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    /**
     * Fetches current high-accuracy GPS coordinates with address reverse-geocoding.
     */
    @SuppressLint("MissingPermission")
    fun fetchAccurateLocation(
        context: Context,
        scope: CoroutineScope,
        onSuccess: (LocationDetails) -> Unit,
        onError: ((String) -> Unit)? = null
    ) {
        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()

            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { loc: Location? ->
                    if (loc != null && BloodAlertForegroundService.isValidCoordinate(loc.latitude, loc.longitude)) {
                        processLocationResult(context, loc, scope, onSuccess)
                    } else {
                        // Fallback to lastLocation if getCurrentLocation is null
                        fusedClient.lastLocation.addOnSuccessListener { lastLoc: Location? ->
                            if (lastLoc != null && BloodAlertForegroundService.isValidCoordinate(lastLoc.latitude, lastLoc.longitude)) {
                                processLocationResult(context, lastLoc, scope, onSuccess)
                            } else {
                                onError?.invoke("অবস্থান পাওয়া যায়নি। অনুগ্রহ করে জিপিএস চালু করুন।")
                            }
                        }.addOnFailureListener {
                            onError?.invoke("অবস্থান পেতে সমস্যা হয়েছে: ${it.localizedMessage}")
                        }
                    }
                }
                .addOnFailureListener {
                    onError?.invoke("জিপিএস অবস্থান সংগ্রহ ব্যর্থ: ${it.localizedMessage}")
                }
        } catch (e: SecurityException) {
            onError?.invoke("লোকেশন ব্যবহারের অনুমতি প্রয়োজন।")
        } catch (e: Exception) {
            onError?.invoke("ত্রুটি: ${e.message}")
        }
    }

    private fun processLocationResult(
        context: Context,
        location: Location,
        scope: CoroutineScope,
        onSuccess: (LocationDetails) -> Unit
    ) {
        // Cache location for background service & alerts
        BloodAlertForegroundService.saveUserLocation(context, location.latitude, location.longitude)

        scope.launch(Dispatchers.Main) {
            val address = GeoUtils.getAddressFromCoordinates(context, location.latitude, location.longitude)
            val details = LocationDetails(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracy = location.accuracy,
                addressSnippet = address,
                timestamp = location.time
            )
            onSuccess(details)
        }
    }

    /**
     * Starts continuous location updates for live tracking while the app is actively in use.
     */
    @SuppressLint("MissingPermission")
    fun startRealtimeLocationUpdates(
        context: Context,
        scope: CoroutineScope,
        onLocationUpdate: (LocationDetails) -> Unit
    ): LocationCallback? {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 15000L)
                .setMinUpdateIntervalMillis(8000L)
                .setMinUpdateDistanceMeters(25f)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    if (BloodAlertForegroundService.isValidCoordinate(loc.latitude, loc.longitude)) {
                        processLocationResult(context, loc, scope, onLocationUpdate)
                    }
                }
            }

            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            callback
        } catch (e: Exception) {
            Log.w(TAG, "Cannot start location updates: ${e.message}")
            null
        }
    }

    fun stopLocationUpdates(context: Context, callback: LocationCallback?) {
        if (callback == null) return
        try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.removeLocationUpdates(callback)
        } catch (_: Exception) {}
    }
}
