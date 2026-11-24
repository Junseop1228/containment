package com.example.containment.location

/**
 * Pure Kotlin representation of a location reading from a sensor/GPS provider.
 *
 * @property latitude Latitude in degrees.
 * @property longitude Longitude in degrees.
 * @property accuracyMeters Estimated horizontal accuracy in meters (nullable if missing/unspecified).
 * @property isMock True if location is generated from a mock provider / location spoofer.
 */
data class RawLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val isMock: Boolean
)
