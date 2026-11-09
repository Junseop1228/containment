package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [P1TiltJudge].
 * Covers TASK-C2-01, TASK-C2-05, TASK-C1-03, TASK-C1-05, AC-C2-01, AC-C2-03, AC-C1-03, AC-C1-02.
 */
class P1TiltJudgeTest {

    private fun createSample(
        timestampMs: Long,
        tiltDeg: Float = 0.0f,
        validity: SensorSample.Validity = SensorSample.Validity.OK
    ) = SensorSample(
        timestampMs = timestampMs,
        tiltDeg = tiltDeg,
        rotationDeg = null,
        faceDown = false,
        linearAccel = 0.0f,
        validity = validity
    )

    /**
     * Covers: AC-C2-01, TASK-C2-01
     * Requirement: a hold 1 ms short does not advance, an exact hold does; leaving the target in stage 2 keeps stage 1 completed.
     */
    @Test
    fun acC201_hold1msShortDoesNotAdvance_exactHoldAdvances_leavingStage2KeepsStage1Completed() {
        val judge = P1TiltJudge()

        // Stage 1 target = +15.0°
        // Hold starts at 1000ms
        judge.onSample(createSample(timestampMs = 1000L, tiltDeg = 15.0f))

        // Hold 1499ms (at 2499ms) -> stage 1 not finished
        val res1499 = judge.onSample(createSample(timestampMs = 2499L, tiltDeg = 15.0f))
        assertEquals(1, res1499.state.currentStage)
        assertEquals(JudgeState.Status.HOLDING, res1499.state.status)
        assertTrue(res1499.state.progress < 1.0f)

        // Exact hold 1500ms (at 2500ms) -> advances to stage 2
        val res1500 = judge.onSample(createSample(timestampMs = 2500L, tiltDeg = 15.0f))
        assertEquals(2, res1500.state.currentStage)
        assertEquals(JudgeState.Status.OUT_OF_TARGET, res1500.state.status)

        // Leaving target in stage 2 (stage 2 target is -20.0°, feed 0.0°) -> stage 1 remains completed (currentStage stays 2)
        val resOut = judge.onSample(createSample(timestampMs = 3100L, tiltDeg = 0.0f))
        assertEquals(2, resOut.state.currentStage)
        assertEquals(JudgeState.Status.OUT_OF_TARGET, resOut.state.status)
    }

    /**
     * Covers: AC-C2-03, TASK-C2-05
     * Requirement: the success condition fed again after success gives no second event.
     */
    @Test
    fun acC203_successConditionFedAgain_givesNoSecondEvent_TASK_C2_05() {
        val judge = P1TiltJudge()

        // Stage 1 (+15.0°, 1500ms): 1000L to 2500L
        judge.onSample(createSample(1000L, 15.0f))
        judge.onSample(createSample(2500L, 15.0f))

        // Stage 2 (-20.0°, 1500ms): 3100L to 4600L (3100L purges 2500L sample from 500ms moving average)
        judge.onSample(createSample(3100L, -20.0f))
        judge.onSample(createSample(4600L, -20.0f))

        // Stage 3 (+8.0°, 1500ms): 5200L to 6700L
        judge.onSample(createSample(5200L, 8.0f))
        val resSuccess = judge.onSample(createSample(6700L, 8.0f))

        assertEquals(JudgeState.Status.SUCCESS, resSuccess.state.status)
        assertEquals(JudgeEvent.PuzzleSolved("P1"), resSuccess.event)

        // Feed sample again after success: returns last emitted state unchanged with event = null
        val resAfter = judge.onSample(createSample(7000L, 8.0f))
        assertEquals(resSuccess.state, resAfter.state)
        assertNull(resAfter.event)
    }

    /**
     * Covers: AC-C2-03, TASK-C2-05
     * Requirement: after a RESTARTED sample, older-timestamp samples never produce success.
     */
    @Test
    fun acC203_afterRestartedSample_olderTimestampSamplesNeverSucceed_TASK_C2_05() {
        val judge = P1TiltJudge()

        // Send a RESTARTED sample at timestamp 5000ms
        val resRestart = judge.onSample(createSample(timestampMs = 5000L, validity = SensorSample.Validity.RESTARTED))
        assertEquals(JudgeState.Status.OUT_OF_TARGET, resRestart.state.status)

        // Send a sample with an older timestamp 4000ms matching stage 1 target
        val resStale = judge.onSample(createSample(timestampMs = 4000L, tiltDeg = 15.0f))

        // Older timestamp sample is ignored: returns last emitted state unchanged with event = null
        assertEquals(resRestart.state, resStale.state)
        assertNull(resStale.event)
    }

    /**
     * Covers: AC-C1-03, TASK-C1-03
     * Requirement: UNSUPPORTED, OFF_POSTURE and stale samples never succeed.
     */
    @Test
    fun acC103_unsupportedOffPostureAndStaleSamples_neverSucceed() {
        val judge = P1TiltJudge()

        // 1. UNSUPPORTED sample
        val resUnsupported = judge.onSample(createSample(1000L, validity = SensorSample.Validity.UNSUPPORTED))
        assertEquals(JudgeState.Status.UNSUPPORTED, resUnsupported.state.status)
        assertNull(resUnsupported.event)

        // 2. Start holding stage 1
        judge.onSample(createSample(2000L, 15.0f))

        // 3. OFF_POSTURE sample while holding
        val resOffPosture = judge.onSample(createSample(2500L, 15.0f, validity = SensorSample.Validity.OFF_POSTURE))
        assertEquals(JudgeState.Status.OUT_OF_TARGET, resOffPosture.state.status)
        assertEquals(0.0f, resOffPosture.state.progress, 0.001f)
        assertNull(resOffPosture.event)

        // 4. Stale sample with earlier timestamp (1500ms < 2500ms) returns last emitted state unchanged
        val resStale = judge.onSample(createSample(1500L, 15.0f))
        assertEquals(resOffPosture.state, resStale.state)
        assertNull(resStale.event)
    }

    /**
     * Covers: AC-C1-03, TASK-C1-03
     * Requirement: Stale timestamp samples return last emitted state unchanged.
     */
    @Test
    fun staleTimestampSample_returnsLastEmittedStateUnchanged_TASK_C1_03() {
        val judge = P1TiltJudge()

        judge.onSample(createSample(1000L, 15.0f))
        val midHoldingState = judge.onSample(createSample(2000L, 15.0f)).state
        assertEquals(JudgeState.Status.HOLDING, midHoldingState.status)
        assertTrue(midHoldingState.progress > 0.0f)

        // Stale timestamp sample
        val resStale = judge.onSample(createSample(1500L, 0.0f))
        assertEquals(midHoldingState, resStale.state)
        assertNull(resStale.event)
    }

    /**
     * Covers: AC-C1-03, TASK-C1-03
     * Requirement: UNSUPPORTED sample resets hold timer.
     */
    @Test
    fun unsupportedSample_resetsHoldTimer_TASK_C1_03() {
        val judge = P1TiltJudge()

        judge.onSample(createSample(1000L, 15.0f))
        val resMid = judge.onSample(createSample(2000L, 15.0f))
        assertTrue(resMid.state.progress > 0.0f)

        // UNSUPPORTED sample resets hold timer
        val resUnsupported = judge.onSample(createSample(2100L, validity = SensorSample.Validity.UNSUPPORTED))
        assertEquals(JudgeState.Status.UNSUPPORTED, resUnsupported.state.status)
        assertEquals(0.0f, resUnsupported.state.progress, 0.001f)

        // Resume holding at 2200L -> starts fresh hold timer
        val resResume = judge.onSample(createSample(2200L, 15.0f))
        assertEquals(JudgeState.Status.HOLDING, resResume.state.status)
        assertEquals(0.0f, resResume.state.progress, 0.001f)
    }

    /**
     * Covers: AC-C1-03, TASK-C1-03, TASK-C2-05
     * Requirement: RESTARTED sample never lowers timestamp floor.
     */
    @Test
    fun restartedSample_neverLowersTimestampFloor_TASK_C1_03_TASK_C2_05() {
        val judge = P1TiltJudge()

        // Feed sample at timestamp 2000ms
        judge.onSample(createSample(2000L, 15.0f))

        // Feed RESTARTED sample with timestamp 5000ms
        val resRestart = judge.onSample(createSample(5000L, validity = SensorSample.Validity.RESTARTED))
        assertEquals(JudgeState.Status.OUT_OF_TARGET, resRestart.state.status)

        // Sample at 4000ms is older than timestamp floor 5000ms -> ignored
        val resStale = judge.onSample(createSample(4000L, 15.0f))
        assertEquals(resRestart.state, resStale.state)

        // Sample at 5100ms is newer -> processed normally
        val resValid = judge.onSample(createSample(5100L, 15.0f))
        assertEquals(JudgeState.Status.HOLDING, resValid.state.status)
    }

    /**
     * Covers: AC-C1-02, TASK-C1-05
     * Requirement: the same sequence fed to two fresh judges gives identical results.
     */
    @Test
    fun acC102_identicalSequences_onTwoFreshJudges_giveIdenticalResults() {
        val judge1 = P1TiltJudge()
        val judge2 = P1TiltJudge()

        val sampleSequence = listOf(
            createSample(1000L, 15.0f),
            createSample(1500L, 15.0f),
            createSample(2000L, 0.0f, SensorSample.Validity.OFF_POSTURE),
            createSample(2500L, 15.0f),
            createSample(4000L, 15.0f),
            createSample(4100L, -20.0f)
        )

        val outputs1 = sampleSequence.map { judge1.onSample(it) }
        val outputs2 = sampleSequence.map { judge2.onSample(it) }

        assertEquals(outputs1, outputs2)
    }

    /**
     * Covers: TASK-C1-03, TASK-C1-05, TASK-C2-05
     * Requirement: Values alternate 18° and 21° (samples every 20ms in stage 1):
     * raw values cross 20° edge but moving average stays inside. Status stays HOLDING without reset and stage 1 completes at 1500 ms.
     */
    @Test
    fun realisticEdgeTest_alternating18And21_staysHolding_andCompletesStage1At1500ms_TASK_C1_03_TASK_C1_05_TASK_C2_05() {
        val judge = P1TiltJudge()

        // Stage 1 target = 15.0°, tol = 5.0° (max 20.0°).
        // Feed samples every 20ms from 1000ms to 2500ms alternating 18.0° and 21.0°.
        var lastRes: JudgeResult? = null
        var stepIndex = 0
        for (ts in 1000L..2500L step 20L) {
            val tilt = if (stepIndex % 2 == 0) 18.0f else 21.0f
            stepIndex++
            val res = judge.onSample(createSample(ts, tilt))
            if (ts < 2500L) {
                assertEquals(1, res.state.currentStage)
                assertEquals(JudgeState.Status.HOLDING, res.state.status)
            }
            lastRes = res
        }

        // At 2500ms (1500 ms hold elapsed), stage 1 completes and advances to stage 2
        assertEquals(2, lastRes?.state?.currentStage)
        assertEquals(JudgeState.Status.OUT_OF_TARGET, lastRes?.state?.status)
    }

    /**
     * Covers: TASK-C1-03, TASK-C1-05, TASK-C2-05
     * Requirement: Values alternate 20° and 23° (samples every 20ms in stage 1):
     * moving average sits outside edge. Assert no hold progress.
     */
    @Test
    fun realisticEdgeTest_alternating20And23_sitsOutsideEdge_noHoldProgress_TASK_C1_03_TASK_C1_05_TASK_C2_05() {
        val judge = P1TiltJudge()

        // Stage 1 target = 15.0°, tol = 5.0° (max 20.0°).
        // Feed samples every 20ms from 1000ms to 2500ms alternating 20.0° and 23.0°.
        var stepIndex = 0
        for (ts in 1000L..2500L step 20L) {
            val tilt = if (stepIndex % 2 == 0) 20.0f else 23.0f
            stepIndex++
            val res = judge.onSample(createSample(ts, tilt))
            assertEquals(1, res.state.currentStage)
            if (ts > 1000L) {
                assertEquals(JudgeState.Status.OUT_OF_TARGET, res.state.status)
            }
            assertEquals(0.0f, res.state.progress, 0.001f)
        }
    }

    /**
     * Covers: TASK-C2-01
     * Requirement: no-progress hint: absent before 15000 ms without improvement, present after.
     */
    @Test
    fun noProgressHint_absentBefore15000ms_presentAfter_TASK_C2_01() {
        val judge = P1TiltJudge()

        // Stage 1 target is +15.0°. Feed tilt = 0.0° at 1000ms
        val res1 = judge.onSample(createSample(1000L, 0.0f))
        assertEquals(JudgeState.Hint.NONE, res1.state.hint)

        // 14999ms without improvement (at 15999ms) -> hint still NONE
        val resBefore = judge.onSample(createSample(15999L, 0.0f))
        assertEquals(JudgeState.Hint.NONE, resBefore.state.hint)

        // 15000ms without improvement (at 16000ms) -> hint is RIGHT (0.0 < 15.0)
        val resAfter = judge.onSample(createSample(16000L, 0.0f))
        assertEquals(JudgeState.Hint.RIGHT, resAfter.state.hint)

        // Error improves (tilt moves to 5.0°, closer to target 15.0°) -> hint clears to NONE
        val resImproved = judge.onSample(createSample(16100L, 5.0f))
        assertEquals(JudgeState.Hint.NONE, resImproved.state.hint)
    }

    /**
     * Covers: TASK-C2-01, AC-C2-03
     * Requirement: a full run through three stages emits exactly one PuzzleSolved("P1").
     */
    @Test
    fun fullRunThroughThreeStages_emitsExactlyOnePuzzleSolvedEvent_TASK_C2_01_AC_C2_03() {
        val judge = P1TiltJudge()
        val events = mutableListOf<JudgeEvent>()

        // Stage 1 (+15.0°, 1500ms): 1000L to 2500L
        judge.onSample(createSample(1000L, 15.0f)).event?.let { events.add(it) }
        judge.onSample(createSample(2500L, 15.0f)).event?.let { events.add(it) }

        // Stage 2 (-20.0°, 1500ms): 3100L to 4600L
        judge.onSample(createSample(3100L, -20.0f)).event?.let { events.add(it) }
        judge.onSample(createSample(4600L, -20.0f)).event?.let { events.add(it) }

        // Stage 3 (+8.0°, 1500ms): 5200L to 6700L
        judge.onSample(createSample(5200L, 8.0f)).event?.let { events.add(it) }
        judge.onSample(createSample(6700L, 8.0f)).event?.let { events.add(it) }

        // Feed extra sample after completion
        judge.onSample(createSample(7000L, 8.0f)).event?.let { events.add(it) }

        assertEquals(1, events.size)
        assertEquals(JudgeEvent.PuzzleSolved("P1"), events[0])
    }
}
