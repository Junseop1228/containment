package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [P3DarkroomJudge].
 * Covers P3 Darkroom 2-state (DARK / LIGHT) light sensor puzzle judgment rules for REMEMBER / OUR / DAYS,
 * including hysteresis boundary checking and clue preservation.
 */
class P3DarkroomJudgeTest {

    @Test
    fun collectCluesAndSolveStages_twoLightStates() {
        val judge = P3DarkroomJudge()

        // First valid sample required before any collection
        judge.onSample(SensorSample(900L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))

        // State 0: DARK (lux <= 30f) -> lux = 20f
        var result = judge.onSample(SensorSample(1000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        assertEquals(0, result.state.currentStage)
        assertFalse(result.state.isStageCompleted)
        assertEquals(0, result.state.activePhotoIndex)

        // Hold 1000ms in DARK state -> collects Dark Clue (index 0)
        result = judge.onSample(SensorSample(2000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        assertTrue(0 in result.state.collectedClues)
        assertFalse(result.state.isStageCompleted)

        // Hysteresis gap check: lux = 40f (between 30f and 50f) -> stays in current active state (0: DARK)
        result = judge.onSample(SensorSample(2100L, 0f, null, false, 0f, SensorSample.Validity.OK, 40f))
        assertEquals(0, result.state.activePhotoIndex)

        // State 1: LIGHT (lux >= 50f) -> lux = 80f at 2500L (moving average window 300ms clears previous samples)
        judge.onSample(SensorSample(2500L, 0f, null, false, 0f, SensorSample.Validity.OK, 80f))
        assertEquals(1, judge.tick(2500L).state.activePhotoIndex)

        // Hold 1000ms in LIGHT state -> collects Light Clue (index 1)
        result = judge.onSample(SensorSample(3600L, 0f, null, false, 0f, SensorSample.Validity.OK, 80f))
        assertTrue(1 in result.state.collectedClues)
        assertTrue(result.state.isStageCompleted)

        // Incorrect keyword submission retains clues
        val incorrectSubmit = judge.submitAnswer("WRONG")
        assertFalse(incorrectSubmit)
        assertEquals(2, result.state.collectedClues.size)

        // Correct keyword submission advances stage
        val correctSubmit = judge.submitAnswer("remember")
        assertTrue(correctSubmit)
        val nextStageResult = judge.onSample(SensorSample(4000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        assertEquals(1, nextStageResult.state.currentStage)
        assertTrue(nextStageResult.state.collectedClues.isEmpty())
    }

    @Test
    fun tickAdvancesHoldProgressWithoutNewSamples() {
        val judge = P3DarkroomJudge()
        judge.onSample(SensorSample(900L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        judge.onSample(SensorSample(1000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))

        val tickResult = judge.tick(2000L)
        assertTrue(0 in tickResult.state.collectedClues)
    }

    @Test
    fun unsupportedSensor_returnsUnsupportedState() {
        val judge = P3DarkroomJudge()
        val result = judge.onSample(SensorSample(1000L, 0f, null, false, 0f, SensorSample.Validity.UNSUPPORTED, 0f))
        assertEquals(SensorSample.Validity.UNSUPPORTED, result.state.validity)
    }
}
