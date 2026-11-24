package com.example.containment.location

/**
 * Interface checking Google Play Services availability.
 */
interface PlayServicesAvailabilityChecker {
    fun isPlayServicesAvailable(): Boolean
}

/**
 * Interface checking location permissions.
 */
interface LocationPermissionChecker {
    fun hasFinePermission(): Boolean
    fun hasCoarsePermission(): Boolean
}

/**
 * Result of checking location settings.
 */
sealed interface SettingsCheckResult {
    data object Satisfied : SettingsCheckResult
    data class Unsatisfied(val resolution: SettingsResolution?) : SettingsCheckResult
}

/**
 * Interface checking if location settings are satisfied.
 */
interface LocationSettingsChecker {
    suspend fun checkLocationSettings(): SettingsCheckResult
}

/**
 * Interface supplying a single current location reading.
 */
interface LocationSource {
    suspend fun getCurrentLocation(): RawLocation?
}
