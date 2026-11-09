package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [HoldJudge].
 * Covers TASK-C1-04, TASK-C1-05, AC-C1-02.
 */
class HoldJudgeTest {

    /**
     * Covers: TASK-C1-04
     * Requirement: with JudgeConfig.P1_HOLD_DURATION_MS as input: a 1499 ms hold is not complete, a 1500 ms hold is complete.
     */
    @Test
    fun holdDuration_1499ms_isNotComplete_and_1500ms_isComplete_TASK_C1_04() {
        val judge = HoldJudge(JudgeConfig.P1_HOLD_DURATION_MS)

        // Start hold at 1000ms
        val startProgress = judge.update(inTarget = true, timestampMs = 1000L)
        assertEquals(0.0f, startProgress.progress, 0.001f)
        assertFalse(startProgress.completed)

        // Hold for 1499ms (at 2499ms)
        val progress1499 = judge.update(inTarget = true, timestampMs = 2499L)
        assertFalse(progress1499.completed)
        assertTrue(progress1499.progress < 1.0f)

        // Hold for 1500ms (at 2500ms)
        val progress1500 = judge.update(inTarget = true, timestampMs = 2500L)
        assertTrue(progress1500.completed)
        assertEquals(1.0f, progress1500.progress, 0.001f)
    }

    /**
     * Covers: TASK-C1-04
     * Requirement: leaving the target mid-hold resets progress to 0.
     */
    @Test
    fun leavingTargetMidHold_resetsProgressToZero_TASK_C1_04() {
        val judge = HoldJudge(JudgeConfig.P1_HOLD_DURATION_MS)

        judge.update(inTarget = true, timestampMs = 1000L)
        val midHold = judge.update(inTarget = true, timestampMs = 2000L)
        assertTrue(midHold.progress > 0.0f)

        val leftTarget = judge.update(inTarget = false, timestampMs = 2100L)
        assertEquals(0.0f, leftTarget.progress, 0.001f)
        assertFalse(leftTarget.completed)

        // Re-entering target starts fresh
        val reEnter = judge.update(inTarget = true, timestampMs = 2200L)
        assertEquals(0.0f, reEnter.progress, 0.001f)
        assertFalse(reEnter.completed)
    }

    /**
     * Covers: TASK-C1-04
     * Requirement: reset() discards a running timer.
     */
    @Test
    fun reset_discardsRunningTimer_TASK_C1_04() {
        val judge = HoldJudge(JudgeConfig.P1_HOLD_DURATION_MS)

        judge.update(inTarget = true, timestampMs = 1000L)
        judge.update(inTarget = true, timestampMs = 2000L)

        judge.reset()

        val afterReset = judge.update(inTarget = true, timestampMs = 2100L)
        assertEquals(0.0f, afterReset.progress, 0.001f)
        assertFalse(afterReset.completed)
    }

    /**
     * Covers: TASK-C1-05, AC-C1-02
     * Requirement: the same sequence fed to two fresh instances gives identical outputs.
     */
    @Test
    fun identicalSequences_produceIdenticalOutputs_TASK_C1_05_AC_C1_02() {
        val judge1 = HoldJudge(JudgeConfig.P1_HOLD_DURATION_MS)
        val judge2 = HoldJudge(JudgeConfig.P1_HOLD_DURATION_MS)

        val sampleSequence = listOf(
            true to 1000L,
            true to 1500L,
            false to 1800L,
            true to 2000L,
            true to 3499L,
            true to 3500L
        )

        val outputs1 = sampleSequence.map { (inTarget, ts) -> judge1.update(inTarget, ts) }
        val outputs2 = sampleSequence.map { (inTarget, ts) -> judge2.update(inTarget, ts) }

        assertEquals(outputs1, outputs2)
    }
}
