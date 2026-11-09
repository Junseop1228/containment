package com.example.containment.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [PostureMath].
 * Covers TASK-C1-03.
 */
class PostureMathTest {

    /**
     * Covers: TASK-C1-03
     * Requirement: known gravity vectors give expected tilt angles.
     */
    @Test
    fun knownGravityVectors_giveExpectedTilt_TASK_C1_03() {
        // Upright portrait (gx=0, gy=-9.81, gz=0) -> 0.0° tilt
        val tiltUpright = PostureMath.calculateTiltDeg(0.0f, -9.81f, 0.0f)
        assertEquals(0.0f, tiltUpright, 0.01f)

        // Tilted 30° right: gx = 9.81 * sin(30°) = 4.905, gy = -9.81 * cos(30°) = -8.4957, gz = 0
        val tilt30Right = PostureMath.calculateTiltDeg(4.905f, -8.4957f, 0.0f)
        assertEquals(30.0f, tilt30Right, 0.1f)

        // Tilted 30° left: gx = -4.905, gy = -8.4957, gz = 0
        val tilt30Left = PostureMath.calculateTiltDeg(-4.905f, -8.4957f, 0.0f)
        assertEquals(-30.0f, tilt30Left, 0.1f)
    }

    /**
     * Covers: TASK-C1-03
     * Requirement: rotation is null when the phone is flat (lying on a table).
     */
    @Test
    fun rotationIsNull_whenPhoneIsFlat_TASK_C1_03() {
        // Phone lying flat on table face-up (gx=0, gy=0, gz=9.81) -> angle from vertical is 90° (> 40° max) -> null
        val rotFlatFaceUp = PostureMath.calculateRotationDeg(0.0f, 0.0f, 9.81f)
        assertNull(rotFlatFaceUp)

        // Phone lying flat face-down (gx=0, gy=0, gz=-9.81) -> null
        val rotFlatFaceDown = PostureMath.calculateRotationDeg(0.0f, 0.0f, -9.81f)
        assertNull(rotFlatFaceDown)
    }

    /**
     * Covers: TASK-C1-03
     * Requirement: upright portrait produces 0° rotation.
     */
    @Test
    fun uprightGivesZeroRotation_TASK_C1_03() {
        // Phone standing upright in portrait (gx=0, gy=9.81, gz=0) -> 0.0° rotation
        val rotUpright = PostureMath.calculateRotationDeg(0.0f, 9.81f, 0.0f)
        assertNotNull(rotUpright)
        assertEquals(0.0f, rotUpright!!, 0.01f)
    }

    /**
     * Covers: TASK-C1-03
     * Requirement: face-down detection when gz is strongly negative.
     */
    @Test
    fun faceDownDetection_TASK_C1_03() {
        // Face down on table (gz = -9.81) -> true
        val faceDownFlat = PostureMath.calculateFaceDown(0.0f, 0.0f, -9.81f)
        assertTrue(faceDownFlat)

        // Face up on table (gz = 9.81) -> false
        val faceUpFlat = PostureMath.calculateFaceDown(0.0f, 0.0f, 9.81f)
        assertFalse(faceUpFlat)

        // Standing upright (gz = 0.0) -> false
        val upright = PostureMath.calculateFaceDown(0.0f, -9.81f, 0.0f)
        assertFalse(upright)
    }

    /**
     * Covers: TASK-C1-03
     * Requirement: low-pass filter converges over successive samples.
     */
    @Test
    fun lowPassConvergence_TASK_C1_03() {
        // Initial sample starting from null
        val newAccel = floatArrayOf(0.0f, -9.81f, 0.0f)
        var gravity: FloatArray? = PostureMath.lowPassFilter(null, newAccel)
        assertEquals(0.0f, gravity!![0], 0.001f)
        assertEquals(-9.81f, gravity[1], 0.001f)
        assertEquals(0.0f, gravity[2], 0.001f)

        // Step with noisy acceleration (1.0, -8.0, 2.0)
        val noisyAccel = floatArrayOf(1.0f, -8.0f, 2.0f)
        gravity = PostureMath.lowPassFilter(gravity, noisyAccel, alpha = 0.8f)

        // alpha=0.8 means 80% old gravity + 20% noisy accel
        assertEquals(0.2f, gravity[0], 0.01f)
        assertEquals(-9.448f, gravity[1], 0.01f)

        // Repeat with original upright accel for 50 steps -> converges back to (0, -9.81, 0)
        for (i in 0 until 50) {
            gravity = PostureMath.lowPassFilter(gravity, newAccel, alpha = 0.8f)
        }
        assertEquals(0.0f, gravity[0], 0.01f)
        assertEquals(-9.81f, gravity[1], 0.01f)
        assertEquals(0.0f, gravity[2], 0.01f)
    }
}
