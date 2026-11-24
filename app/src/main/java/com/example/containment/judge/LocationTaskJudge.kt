package com.example.containment.judge

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Representation of a geographic location reading.
 * Pure Kotlin data class mapped from Android Location later in C4-02.
 *
 * @property latitude Latitude in degrees.
 * @property longitude Longitude in degrees.
 * @property accuracyMeters Estimated horizontal accuracy in meters.
 */
data class LocationReading(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float
)

/**
 * Configuration thresholds for location task judgment.
 *
 * @property targetLatitude Target latitude in degrees.
 * @property targetLongitude Target longitude in degrees.
 * @property radiusMeters Target radius boundary in meters.
 * @property maxAccuracyMeters Maximum allowed location accuracy radius in meters.
 */
data class LocationTaskConfig(
    val targetLatitude: Double = JudgeConfig.LOCATION_TARGET_LATITUDE,
    val targetLongitude: Double = JudgeConfig.LOCATION_TARGET_LONGITUDE,
    val radiusMeters: Double = JudgeConfig.LOCATION_RADIUS_METERS,
    val maxAccuracyMeters: Float = JudgeConfig.LOCATION_MAX_ACCURACY_METERS
)

/**
 * Outcome of evaluating a location reading.
 */
sealed interface LocationTaskOutcome {
    data object InvalidInput : LocationTaskOutcome
    data class AccuracyTooLow(val accuracyMeters: Float) : LocationTaskOutcome
    data class Inside(val distanceMeters: Double) : LocationTaskOutcome
    data class Outside(val distanceMeters: Double) : LocationTaskOutcome
}

/**
 * Result of evaluating a location reading, containing outcome and optional event.
 */
data class LocationTaskEvaluation(
    val outcome: LocationTaskOutcome,
    val event: OptionalTaskEvent? = null
)

/**
 * Location Task Judge implementation (pure Kotlin).
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-09 and docs/spec/contracts.md section 7.
 *
 * @property config Configuration parameters for location judgment.
 */
class LocationTaskJudge(
    private val config: LocationTaskConfig = LocationTaskConfig()
) {
    private var eventEmitted = false

    /**
     * Evaluates a geographic location reading against the configured target.
     *
     * Outcome precedence:
     * 1. InvalidInput: NaN, infinite, latitude outside [-90, 90], longitude outside [-180, 180], or negative accuracy.
     * 2. AccuracyTooLow: accuracyMeters > config.maxAccuracyMeters.
     * 3. Inside: distanceMeters <= config.radiusMeters.
     * 4. Outside: otherwise.
     *
     * @param reading Location reading containing latitude, longitude, and accuracy.
     * @return [LocationTaskEvaluation] with the outcome and an optional one-shot [OptionalTaskEvent.LocationClueCompleted].
     */
    fun evaluate(reading: LocationReading): LocationTaskEvaluation {
        val outcome = when {
            reading.latitude.isNaN() || reading.latitude.isInfinite() ||
            reading.longitude.isNaN() || reading.longitude.isInfinite() ||
            reading.accuracyMeters.isNaN() || reading.accuracyMeters.isInfinite() ||
            reading.latitude < -90.0 || reading.latitude > 90.0 ||
            reading.longitude < -180.0 || reading.longitude > 180.0 ||
            reading.accuracyMeters < 0.0f -> {
                LocationTaskOutcome.InvalidInput
            }
            reading.accuracyMeters > config.maxAccuracyMeters -> {
                LocationTaskOutcome.AccuracyTooLow(reading.accuracyMeters)
            }
            else -> {
                val distance = calculateHaversineDistanceMeters(
                    reading.latitude,
                    reading.longitude,
                    config.targetLatitude,
                    config.targetLongitude
                )
                if (distance <= config.radiusMeters) {
                    LocationTaskOutcome.Inside(distance)
                } else {
                    LocationTaskOutcome.Outside(distance)
                }
            }
        }

        var event: OptionalTaskEvent? = null
        if (outcome is LocationTaskOutcome.Inside) {
            if (!eventEmitted) {
                eventEmitted = true
                event = OptionalTaskEvent.LocationClueCompleted
            }
        }

        return LocationTaskEvaluation(outcome = outcome, event = event)
    }

    /**
     * Resets the judge, allowing a subsequent [LocationTaskOutcome.Inside] to emit [OptionalTaskEvent.LocationClueCompleted] again.
     */
    fun reset() {
        eventEmitted = false
    }

    companion object {
        private const val EARTH_RADIUS_METERS = 6371008.8

        /**
         * Calculates Great-Circle distance between two points on Earth using Haversine formula.
         *
         * @return Distance in meters as Double.
         */
        fun calculateHaversineDistanceMeters(
            lat1Deg: Double,
            lon1Deg: Double,
            lat2Deg: Double,
            lon2Deg: Double
        ): Double {
            val phi1 = Math.toRadians(lat1Deg)
            val phi2 = Math.toRadians(lat2Deg)
            val deltaPhi = Math.toRadians(lat2Deg - lat1Deg)
            val deltaLambda = Math.toRadians(lon2Deg - lon1Deg)

            // Rounding can push the haversine term slightly above 1 for near-antipodal points,
            // which would make sqrt(1.0 - a) NaN. Clamp it to keep the distance finite.
            val a = (sin(deltaPhi / 2.0) * sin(deltaPhi / 2.0) +
                    cos(phi1) * cos(phi2) *
                    sin(deltaLambda / 2.0) * sin(deltaLambda / 2.0)).coerceIn(0.0, 1.0)
            val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
            return EARTH_RADIUS_METERS * c
        }
    }
}
