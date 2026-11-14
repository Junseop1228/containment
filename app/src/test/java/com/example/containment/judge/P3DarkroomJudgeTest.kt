package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [P3DarkroomJudge].
 * Covers P3 Darkroom light sensor puzzle judgment rules for REMEMBER / OUR / DAYS,
 * including ambient-light driven automatic photo zone selection and strict sample validation.
 */
class P3DarkroomJudgeTest {

    @Test
    fun collectCluesAndSolveStages() {
        val judge = P3DarkroomJudge()

        // First valid sample required before any collection
        judge.onSample(SensorSample(900L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))

        // Photo 0 (Low lux <= 30) -> lux = 20f
        var result = judge.onSample(SensorSample(1000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        assertEquals(0, result.state.currentStage)
        assertFalse(result.state.isStageCompleted)
        assertEquals(0, result.state.activePhotoIndex)

        result = judge.onSample(SensorSample(2000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        assertTrue(0 in result.state.collectedClues)

        // Photo 1 (Mid-low lux 30..120) -> lux = 60f
        judge.onSample(SensorSample(2050L, 0f, null, false, 0f, SensorSample.Validity.OK, 60f))
        result = judge.onSample(SensorSample(3100L, 0f, null, false, 0f, SensorSample.Validity.OK, 60f))
        assertTrue(1 in result.state.collectedClues)
        assertEquals(1, result.state.activePhotoIndex)

        // Photo 2 (Mid-high lux 120..350) -> lux = 200f
        judge.onSample(SensorSample(3150L, 0f, null, false, 0f, SensorSample.Validity.OK, 200f))
        result = judge.onSample(SensorSample(4200L, 0f, null, false, 0f, SensorSample.Validity.OK, 200f))
        assertTrue(2 in result.state.collectedClues)
        assertEquals(2, result.state.activePhotoIndex)

        // Photo 3 (High lux >= 350) -> lux = 500f
        judge.onSample(SensorSample(4300L, 0f, null, false, 0f, SensorSample.Validity.OK, 500f))
        judge.onSample(SensorSample(4400L, 0f, null, false, 0f, SensorSample.Validity.OK, 500f))
        result = judge.onSample(SensorSample(5500L, 0f, null, false, 0f, SensorSample.Validity.OK, 500f))
        assertTrue(3 in result.state.collectedClues)
        assertTrue(result.state.isStageCompleted)
        assertEquals(3, result.state.activePhotoIndex)

        // Incorrect keyword submission retains clues
        val incorrectSubmit = judge.submitAnswer("WRONG")
        assertFalse(incorrectSubmit)
        assertEquals(4, result.state.collectedClues.size)

        // Correct keyword submission advances stage
        val correctSubmit = judge.submitAnswer("remember")
        assertTrue(correctSubmit)
        assertEquals(1, judge.onSample(SensorSample(6000L, 0f, null, false, 0f, SensorSample.Validity.OK, 50f)).state.currentStage)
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
