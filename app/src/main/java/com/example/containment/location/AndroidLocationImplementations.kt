package com.example.containment.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.containment.judge.JudgeConfig
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Android implementation of [PlayServicesAvailabilityChecker].
 */
class AndroidPlayServicesAvailabilityChecker(private val context: Context) : PlayServicesAvailabilityChecker {
    override fun isPlayServicesAvailable(): Boolean {
        val result = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return result == ConnectionResult.SUCCESS
    }
}

/**
 * Android implementation of [LocationPermissionChecker].
 */
class AndroidLocationPermissionChecker(private val context: Context) : LocationPermissionChecker {
    override fun hasFinePermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    override fun hasCoarsePermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}

/**
 * Android implementation of [LocationSettingsChecker].
 */
class AndroidLocationSettingsChecker(private val context: Context) : LocationSettingsChecker {
    override suspend fun checkLocationSettings(): SettingsCheckResult {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L).build()
        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .build()

        val settingsClient = LocationServices.getSettingsClient(context)
        return try {
            settingsClient.checkLocationSettings(settingsRequest).await()
            SettingsCheckResult.Satisfied
        } catch (e: ResolvableApiException) {
            SettingsCheckResult.Unsatisfied(AndroidSettingsResolution(e.resolution))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SettingsCheckResult.Unsatisfied(null)
        }
    }
}

/**
 * Android implementation of [LocationSource] wrapping FusedLocationProviderClient.
 */
class AndroidLocationSource(private val context: Context) : LocationSource {
    override suspend fun getCurrentLocation(): RawLocation? {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(JudgeConfig.LOCATION_MAX_AGE_MS)
            .build()

        val cancellationTokenSource = CancellationTokenSource()
        val rawLoc: Location? = try {
            fusedClient.getCurrentLocation(request, cancellationTokenSource.token)
                .await(cancellationTokenSource)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

        val loc = rawLoc ?: return null

        val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            loc.isMock
        } else {
            @Suppress("DEPRECATION")
            loc.isFromMockProvider
        }

        val accuracy = if (loc.hasAccuracy()) loc.accuracy else null

        return RawLocation(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyMeters = accuracy,
            isMock = isMock
        )
    }
}
