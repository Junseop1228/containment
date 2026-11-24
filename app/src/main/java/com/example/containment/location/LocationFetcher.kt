package com.example.containment.location

import com.example.containment.judge.JudgeConfig
import com.example.containment.judge.LocationReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Testable orchestrator for fetching a single location reading.
 *
 * Checks preconditions in order:
 * 1. Play services availability -> [LocationFetchResult.PlayServicesUnavailable]
 * 2. Location permissions (FINE required, COARSE only -> [LocationFetchResult.ApproximateOnly], NO permission -> [LocationFetchResult.PermissionDenied])
 * 3. Location settings -> [LocationFetchResult.LocationDisabled]
 * 4. Current location with timeout (15s) -> [LocationFetchResult.Timeout] on timeout, [LocationFetchResult.Unavailable] on null / exception / missing accuracy
 * 5. Mock location detection -> [LocationFetchResult.MockLocationRejected]
 * 6. Success -> [LocationFetchResult.Success]
 *
 * @property playServicesChecker Checks Play services.
 * @property permissionChecker Checks FINE/COARSE permissions.
 * @property settingsChecker Checks location settings.
 * @property locationSource Fetches current raw location.
 * @property timeoutMs Fetch timeout in milliseconds.
 */
class LocationFetcher(
    private val playServicesChecker: PlayServicesAvailabilityChecker,
    private val permissionChecker: LocationPermissionChecker,
    private val settingsChecker: LocationSettingsChecker,
    private val locationSource: LocationSource,
    private val timeoutMs: Long = JudgeConfig.LOCATION_FETCH_TIMEOUT_MS
) {
    /**
     * Fetches location and returns the evaluation outcome.
     */
    suspend fun fetch(): LocationFetchResult {
        if (!playServicesChecker.isPlayServicesAvailable()) {
            return LocationFetchResult.PlayServicesUnavailable
        }

        if (!permissionChecker.hasFinePermission()) {
            return if (permissionChecker.hasCoarsePermission()) {
                LocationFetchResult.ApproximateOnly
            } else {
                LocationFetchResult.PermissionDenied
            }
        }

        val settingsResult = settingsChecker.checkLocationSettings()
        if (settingsResult is SettingsCheckResult.Unsatisfied) {
            return LocationFetchResult.LocationDisabled(settingsResult.resolution)
        }

        val rawLocation = try {
            withTimeout(timeoutMs) {
                locationSource.getCurrentLocation()
            }
        } catch (e: TimeoutCancellationException) {
            return LocationFetchResult.Timeout
        } catch (e: CancellationException) {
            throw e // Rethrow caller cancellation so caller scope cancellation is preserved!
        } catch (e: Exception) {
            return LocationFetchResult.Unavailable
        } ?: return LocationFetchResult.Unavailable

        if (rawLocation.accuracyMeters == null) {
            return LocationFetchResult.Unavailable
        }

        if (rawLocation.isMock) {
            return LocationFetchResult.MockLocationRejected
        }

        return LocationFetchResult.Success(
            LocationReading(
                latitude = rawLocation.latitude,
                longitude = rawLocation.longitude,
                accuracyMeters = rawLocation.accuracyMeters
            )
        )
    }
}
