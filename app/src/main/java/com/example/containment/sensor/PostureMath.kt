package com.example.containment.sensor

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Pure mathematical functions for calculating phone posture values from gravity vector.
 *
 * Spec reference: docs/spec/c-sensor-judge.md section 0 & DEC-03, docs/spec/contracts.md section 3.
 */
object PostureMath {

    /**
     * Sign factor for left/right tilt calculation.
     * Provisional sign convention: Tilting phone to the right produces positive tiltDeg (+).
     * Marked as provisional pending real-device measurement in TASK-C1-01.
     */
    const val TILT_SIGN_FACTOR: Float = 1.0f

    /**
     * Calculates left/right tilt angle in degrees.
     *
     * @param gx X component of gravity vector.
     * @param gy Y component of gravity vector.
     * @param gz Z component of gravity vector.
     * @return Tilt angle in degrees (-90.0° to +90.0°).
     */
    fun calculateTiltDeg(gx: Float, gy: Float, gz: Float): Float {
        val normYZ = sqrt((gy * gy) + (gz * gz))
        val rad = atan2(gx.toDouble(), normYZ.toDouble())
        return (Math.toDegrees(rad).toFloat()) * TILT_SIGN_FACTOR
    }

    /**
     * Calculates screen-plane rotation angle in degrees.
     *
     * Returns null if the phone screen is flat (more than [SensorConfig.UPRIGHT_MAX_ANGLE_FROM_VERTICAL_DEG] from vertical).
     * Upright portrait (gx=0, gy>0) produces 0° with the ±180° wrap sitting at upside-down.
     * Provisional sign convention marked as pending TASK-C1-01.
     *
     * @param gx X component of gravity vector.
     * @param gy Y component of gravity vector.
     * @param gz Z component of gravity vector.
     * @return Rotation angle in degrees (-180.0° to +180.0°), or null when flat.
     */
    fun calculateRotationDeg(gx: Float, gy: Float, gz: Float): Float? {
        val gTotal = sqrt((gx * gx) + (gy * gy) + (gz * gz))
        if (gTotal < 0.001f) return null

        val sinZ = (kotlin.math.abs(gz) / gTotal).coerceIn(0.0f, 1.0f)
        val angleFromVerticalDeg = Math.toDegrees(asin(sinZ.toDouble())).toFloat()

        if (angleFromVerticalDeg > SensorConfig.UPRIGHT_MAX_ANGLE_FROM_VERTICAL_DEG) {
            return null
        }

        val rad = atan2(gx.toDouble(), gy.toDouble())
        return Math.toDegrees(rad).toFloat()
    }

    /**
     * Determines whether the screen is facing downwards towards the floor.
     *
     * @param gx X component of gravity vector.
     * @param gy Y component of gravity vector.
     * @param gz Z component of gravity vector.
     * @return True if screen is facing downwards.
     */
    fun calculateFaceDown(gx: Float, gy: Float, gz: Float): Boolean {
        val gTotal = sqrt((gx * gx) + (gy * gy) + (gz * gz))
        if (gTotal < 0.001f) return false
        return gz <= SensorConfig.FACE_DOWN_THRESHOLD_MS2
    }

    /**
     * Applies an exponential low-pass filter to extract gravity from raw accelerometer data.
     *
     * @param currentGravity Previous filtered gravity vector (or null for first sample).
     * @param newAccel Raw accelerometer values [x, y, z].
     * @param alpha Smoothing factor between 0.0 and 1.0 (default from [SensorConfig.LOW_PASS_ALPHA]).
     * @return Updated filtered gravity vector [x, y, z].
     */
    fun lowPassFilter(
        currentGravity: FloatArray?,
        newAccel: FloatArray,
        alpha: Float = SensorConfig.LOW_PASS_ALPHA,
    ): FloatArray {
        if (currentGravity == null) {
            return newAccel.clone()
        }
        return floatArrayOf(
            alpha * currentGravity[0] + (1f - alpha) * newAccel[0],
            alpha * currentGravity[1] + (1f - alpha) * newAccel[1],
            alpha * currentGravity[2] + (1f - alpha) * newAccel[2],
        )
    }
}
