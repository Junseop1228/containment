package com.example.containment.judge

/**
 * Sensor sample representation passed from sensor layer (C1) to judge layer (C2/C3).
 * Spec: docs/spec/contracts.md section 3.
 */
data class SensorSample(
    /** Monotonic timestamp in milliseconds. Spec: docs/spec/contracts.md section 3 */
    val timestampMs: Long,
    /** Left/right tilt angle in degrees. Spec: docs/spec/contracts.md section 3 */
    val tiltDeg: Float,
    /** Screen plane rotation angle in degrees (nullable, valid only when upright). Spec: docs/spec/contracts.md section 3 */
    val rotationDeg: Float?,
    /** Whether the screen is facing downwards. Spec: docs/spec/contracts.md section 3 */
    val faceDown: Boolean,
    /** Magnitude of linear acceleration in m/s². Spec: docs/spec/contracts.md section 3 */
    val linearAccel: Float,
    /** Validity status of the sensor sample. Spec: docs/spec/contracts.md section 3 */
    val validity: Validity,
    /** Ambient light level in lux (TYPE_LIGHT). Spec: P3 darkroom */
    val lux: Float = 0.0f
) {
    /**
     * Validity status enum of a sensor sample.
     * Spec: docs/spec/contracts.md section 3
     */
    enum class Validity {
        OK,
        UNSUPPORTED,
        OFF_POSTURE,
        RESTARTED
    }
}
