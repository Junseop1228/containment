package com.example.containment.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class P1PuzzleStateTest {

    @Test
    fun testP1StageProgression() {
        val maxStages = 3
        var currentStage = 1

        val progressStage1 = currentStage / maxStages.toFloat()
        assertEquals(0.33333334f, progressStage1, 0.001f)

        currentStage = 3
        val progressStage3 = currentStage / maxStages.toFloat()
        assertEquals(1.0f, progressStage3, 0.001f)
    }

    @Test
    fun testTiltAngleNormalization() {
        val tiltDegrees = 42f
        val maxTilt = 45f
        val normalizedTilt = (tiltDegrees / maxTilt).coerceIn(-1f, 1f)

        assertTrue(normalizedTilt > 0f)
        assertTrue(normalizedTilt <= 1f)
    }
}
