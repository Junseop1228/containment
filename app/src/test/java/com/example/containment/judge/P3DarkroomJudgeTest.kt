package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [P3DarkroomJudge].
 * Covers P3 Darkroom light sensor puzzle judgment rules.
 */
class P3DarkroomJudgeTest {

    @Test
    fun collectCluesAndSolveStages() {
        val judge = P3DarkroomJudge()

        // Stage 0: VERITAS
        // Photo 0 (Low lux <= 40)
        judge.setActivePhoto(0)
        var result = judge.onSample(SensorSample(1000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        assertEquals(0, result.state.currentStage)
        assertFalse(result.state.isStageCompleted)

        // Hold for 1000ms (at 2000ms)
        result = judge.onSample(SensorSample(2000L, 0f, null, false, 0f, SensorSample.Validity.OK, 20f))
        assertTrue(0 in result.state.collectedClues)

        // Photo 1 (Mid lux 40..300)
        judge.setActivePhoto(1)
        judge.onSample(SensorSample(2100L, 0f, null, false, 0f, SensorSample.Validity.OK, 150f))
        result = judge.onSample(SensorSample(3100L, 0f, null, false, 0f, SensorSample.Validity.OK, 150f))
        assertTrue(1 in result.state.collectedClues)

        // Photo 2 (High lux >= 300)
        judge.setActivePhoto(2)
        judge.onSample(SensorSample(3200L, 0f, null, false, 0f, SensorSample.Validity.OK, 500f))
        result = judge.onSample(SensorSample(4200L, 0f, null, false, 0f, SensorSample.Validity.OK, 500f))
        assertTrue(2 in result.state.collectedClues)
        assertTrue(result.state.isStageCompleted)

        // Incorrect keyword submission retains clues
        val incorrectSubmit = judge.submitAnswer("WRONG")
        assertFalse(incorrectSubmit)
        assertEquals(3, result.state.collectedClues.size)

        // Correct keyword submission advances stage
        val correctSubmit = judge.submitAnswer("veritas")
        assertTrue(correctSubmit)
        assertEquals(1, judge.onSample(SensorSample(5000L, 0f, null, false, 0f, SensorSample.Validity.OK, 50f)).state.currentStage)
    }

    @Test
    fun tickAdvancesHoldProgressWithoutNewSamples() {
        val judge = P3DarkroomJudge()
        judge.setActivePhoto(0)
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
