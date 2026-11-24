package com.example.containment.location

import com.example.containment.judge.LocationReading

/**
 * Result of fetching location via [LocationFetcher].
 * Spec reference: docs/spec/c-sensor-judge.md DEC-09 and docs/tasks/C.md TASK-C4-02.
 */
sealed interface LocationFetchResult {
    data object PlayServicesUnavailable : LocationFetchResult
    data object PermissionDenied : LocationFetchResult
    data object ApproximateOnly : LocationFetchResult
    data class LocationDisabled(val resolution: SettingsResolution?) : LocationFetchResult
    data object Timeout : LocationFetchResult
    data object Unavailable : LocationFetchResult
    data object MockLocationRejected : LocationFetchResult
    data class Success(val reading: LocationReading) : LocationFetchResult
}
