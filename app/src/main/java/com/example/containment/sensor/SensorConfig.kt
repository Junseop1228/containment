package com.example.containment.sensor

/**
 * Configuration constants and default thresholds for sensor reading and posture calculation.
 * All non-spec thresholds are documented with explicit assumptions.
 */
object SensorConfig {
    /** Maximum angle from vertical (degrees) for screen to be considered upright. Spec: docs/spec/c-sensor-judge.md DEC-03 */
    const val UPRIGHT_MAX_ANGLE_FROM_VERTICAL_DEG: Float = 40.0f

    /** Z-axis gravity threshold (m/s²) below which device is considered face-down. Assumption: gz <= -5.0 m/s² indicates face-down. */
    const val FACE_DOWN_THRESHOLD_MS2: Float = -5.0f

    /** Alpha factor for low-pass filter when deriving gravity from accelerometer. Assumption: 0.8f. */
    const val LOW_PASS_ALPHA: Float = 0.8f

    /** Throttle interval in milliseconds for debug Logcat sensor logging (~10 lines/sec). Assumption: 100 ms. */
    const val LOG_THROTTLE_INTERVAL_MS: Long = 100L
}
