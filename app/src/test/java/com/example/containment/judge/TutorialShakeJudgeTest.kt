package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [TutorialShakeJudge].
 * Covers TASK-C2-03, TASK-C2-04, AC-C2-02, AC-C2-03, AC-C1-03.
 */
class TutorialShakeJudgeTest {

    private fun createSample(
        timestampMs: Long,
        linearAccel: Float = 0.0f,
        validity: SensorSample.Validity = SensorSample.Validity.OK
    ) = SensorSample(
        timestampMs = timestampMs,
        tiltDeg = 0.0f,
        rotationDeg = null,
        faceDown = false,
        linearAccel = linearAccel,
        validity = validity
    )

    /**
     * Covers: TASK-C2-04, AC-C2-02
     * Requirement: shakes before start() give count 0 and status IDLE.
     */
    @Test
    fun shakesBeforeStart_giveCount0AndStatusIDLE_TASK_C2_04_AC_C2_02() {
        val judge = TutorialShakeJudge()

        // Feed shake samples before start()
        val res1 = judge.onSample(createSample(1000L, 15.0f))
        val res2 = judge.onSample(createSample(1400L, 0.5f))

        assertEquals(JudgeState.Status.IDLE, res1.state.status)
        assertEquals(JudgeState.Status.IDLE, res2.state.status)
        assertEquals(1, res2.state.currentStage)
        assertEquals(0.0f, res2.state.progress, 0.001f)
    }

    /**
     * Covers: TASK-C2-04, AC-C1-03
     * Requirement: a RESTARTED sample before start() keeps the status IDLE.
     */
    @Test
    fun restartedSample_beforeStart_keepsStatusIDLE_TASK_C2_04_AC_C1_03() {
        val judge = TutorialShakeJudge()

        val resRestart = judge.onSample(createSample(1000L, validity = SensorSample.Validity.RESTARTED))

        assertEquals(JudgeState.Status.IDLE, resRestart.state.status)
        assertEquals(0.0f, resRestart.state.progress, 0.001f)
    }

    /**
     * Covers: TASK-C2-04, AC-C1-03
     * Requirement: an UNSUPPORTED sample before start gives UNSUPPORTED status.
     */
    @Test
    fun unsupportedSample_beforeStart_givesUnsupportedStatus_TASK_C2_04_AC_C1_03() {
        val judge = TutorialShakeJudge()

        val resUnsup = judge.onSample(createSample(1000L, validity = SensorSample.Validity.UNSUPPORTED))

        assertEquals(JudgeState.Status.UNSUPPORTED, resUnsup.state.status)
        assertNull(resUnsup.event)
    }

    /**
     * Covers: TASK-C2-04, AC-C2-03
     * Requirement: after start(), normal counting reaches SUCCESS exactly once.
     */
    @Test
    fun normalCounting_reachesSuccess_afterStart_TASK_C2_04_AC_C2_03() {
        val judge = TutorialShakeJudge()
        judge.start()

        val events = mutableListOf<JudgeEvent>()

        // 8 valid shakes
        for (i in 0 until 8) {
            val ts = 1000L + (i * 500L)
            judge.onSample(createSample(ts, 15.0f)).event?.let { events.add(it) }
            judge.onSample(createSample(ts + 400L, 0.5f)).event?.let { events.add(it) }
        }

        // Stillness hold for 2000ms (starts at 4900L, completes at 6900L)
        val resSuccess = judge.onSample(createSample(6900L, 0.5f))
        resSuccess.event?.let { events.add(it) }

        assertEquals(JudgeState.Status.SUCCESS, resSuccess.state.status)
        assertEquals(1, events.size)
        assertEquals(JudgeEvent.TutorialShakeDone, events[0])
    }

    /**
     * Covers: TASK-C2-04, AC-C2-02
     * Requirement: a second start() call does not reset the count.
     */
    @Test
    fun secondStartCall_doesNotResetCount_TASK_C2_04_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // 2 valid shakes
        for (i in 0 until 2) {
            val ts = 1000L + (i * 500L)
            judge.onSample(createSample(ts, 15.0f))
            judge.onSample(createSample(ts + 400L, 0.5f))
        }

        // Call start() again while running
        judge.start()

        // Process next sample -> shake count should remain at 2 (currentStage = 3)
        val res = judge.onSample(createSample(2500L, 0.5f))
        assertEquals(3, res.state.currentStage)
        assertEquals(2.0f / 8.0f, res.state.progress, 0.001f)
    }

    /**
     * Covers: TASK-C2-04, AC-C2-02
     * Requirement: after reset(), samples are ignored until start() is called again.
     */
    @Test
    fun afterReset_samplesAreIgnoredUntilStart_TASK_C2_04_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // Perform 2 shakes
        judge.onSample(createSample(1000L, 15.0f))
        judge.onSample(createSample(1400L, 0.5f))

        // Call reset()
        judge.reset()

        // Feed shake without start() -> ignored
        judge.onSample(createSample(2000L, 15.0f))
        val resIgnored = judge.onSample(createSample(2400L, 0.5f))

        assertEquals(JudgeState.Status.IDLE, resIgnored.state.status)
        assertEquals(1, resIgnored.state.currentStage)
        assertEquals(0.0f, resIgnored.state.progress, 0.001f)

        // Call start() again -> new shakes are processed
        judge.start()
        judge.onSample(createSample(3000L, 15.0f))
        val resStarted = judge.onSample(createSample(3400L, 0.5f))

        assertEquals(2, resStarted.state.currentStage)
        assertEquals(1.0f / 8.0f, resStarted.state.progress, 0.001f)
    }

    /**
     * Covers: TASK-C2-03, AC-C2-02
     * Requirement: peaks within 400 ms count once.
     */
    @Test
    fun peaksWithin400ms_countOnce_TASK_C2_03_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // Sample 1 at 1000ms with accel 15.0 m/s² (starts 400ms window [1000, 1400))
        judge.onSample(createSample(1000L, 15.0f))

        // Sample 2 at 1200ms with accel 20.0 m/s² (inside window)
        judge.onSample(createSample(1200L, 20.0f))

        // Sample 3 at 1400ms with stillness 0.5 m/s² -> window [1000, 1400) closes, peak evaluated
        val res = judge.onSample(createSample(1400L, 0.5f))

        // Shake count should increment by 1 only (currentStage becomes 2, progress = 1/8)
        assertEquals(2, res.state.currentStage)
        assertEquals(1.0f / 8.0f, res.state.progress, 0.001f)
    }

    /**
     * Covers: TASK-C2-03, AC-C2-02
     * Requirement: peaks at 9.9 / 10 / 25 / 25.1 m/s².
     */
    @Test
    fun peakBoundaries_9_9_10_25_25_1_TASK_C2_03_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // 9.9 m/s²: ignored, below threshold
        judge.onSample(createSample(1000L, 9.9f))
        val res99 = judge.onSample(createSample(1500L, 0.5f))
        assertEquals(1, res99.state.currentStage)
        assertEquals(0.0f, res99.state.progress, 0.001f)

        // 10.0 m/s²: valid peak
        judge.onSample(createSample(2000L, 10.0f))
        val res10 = judge.onSample(createSample(2400L, 0.5f))
        assertEquals(2, res10.state.currentStage)
        assertEquals(1.0f / 8.0f, res10.state.progress, 0.001f)

        // 25.0 m/s²: valid peak
        judge.onSample(createSample(3000L, 25.0f))
        val res25 = judge.onSample(createSample(3400L, 0.5f))
        assertEquals(3, res25.state.currentStage)
        assertEquals(2.0f / 8.0f, res25.state.progress, 0.001f)

        // 25.1 m/s²: excessive peak -> warning OVERSHAKE, no count increment
        judge.onSample(createSample(4000L, 25.1f))
        val res251 = judge.onSample(createSample(4400L, 0.5f))
        assertEquals(3, res251.state.currentStage)
        assertEquals(2.0f / 8.0f, res251.state.progress, 0.001f)
        assertEquals(JudgeState.Warning.OVERSHAKE, res251.state.warning)
    }

    /**
     * Covers: TASK-C2-03, AC-C2-02
     * Requirement: peak-detection assumption: a window that opens at 15 m/s² and reaches 30 m/s² within 400 ms gives OVERSHAKE and no count.
     */
    @Test
    fun windowOpeningAt15AndReaching30Within400ms_givesOvershakeAndNoCount_TASK_C2_03_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // Opens window at 1000ms with accel 15.0 m/s²
        judge.onSample(createSample(1000L, 15.0f))

        // Reaches 30.0 m/s² at 1200ms inside the 400ms window [1000, 1400)
        judge.onSample(createSample(1200L, 30.0f))

        // Evaluates at 1400ms when window closes
        val res = judge.onSample(createSample(1400L, 0.5f))

        // OVERSHAKE warning set, count remains 0 (currentStage = 1, progress = 0.0f)
        assertEquals(JudgeState.Warning.OVERSHAKE, res.state.warning)
        assertEquals(1, res.state.currentStage)
        assertEquals(0.0f, res.state.progress, 0.001f)
    }

    /**
     * Covers: TASK-C2-03, AC-C2-02
     * Requirement: overshake warning without losing the count.
     */
    @Test
    fun overshakeWarning_withoutLosingCount_TASK_C2_03_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // Build 3 valid shakes
        for (i in 0 until 3) {
            val ts = 1000L + (i * 500L)
            judge.onSample(createSample(ts, 15.0f))
            judge.onSample(createSample(ts + 400L, 0.5f))
        }

        // Count is 3 (currentStage = 4)
        val res3 = judge.onSample(createSample(3000L, 0.5f))
        assertEquals(4, res3.state.currentStage)
        assertEquals(3.0f / 8.0f, res3.state.progress, 0.001f)

        // Overshake peak (30.0 m/s²)
        judge.onSample(createSample(3500L, 30.0f))
        val resOver = judge.onSample(createSample(3900L, 0.5f))

        // Warning set to OVERSHAKE, count preserved at 3
        assertEquals(JudgeState.Warning.OVERSHAKE, resOver.state.warning)
        assertEquals(4, resOver.state.currentStage)
        assertEquals(3.0f / 8.0f, resOver.state.progress, 0.001f)
    }

    /**
     * Covers: TASK-C2-03, AC-C2-02
     * Requirement: stillness before the count does not complete.
     */
    @Test
    fun stillnessBeforeCount_doesNotComplete_TASK_C2_03_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // Build 5 valid shakes
        for (i in 0 until 5) {
            val ts = 1000L + (i * 500L)
            judge.onSample(createSample(ts, 15.0f))
            judge.onSample(createSample(ts + 400L, 0.5f))
        }

        // Hold stillness for 3000ms (from 4000ms to 7000ms)
        judge.onSample(createSample(4000L, 0.5f))
        val resStill = judge.onSample(createSample(7000L, 0.5f))

        // Status remains IN_PROGRESS (not SUCCESS), progress is 5/8, event is null
        assertEquals(JudgeState.Status.IN_PROGRESS, resStill.state.status)
        assertEquals(5.0f / 8.0f, resStill.state.progress, 0.001f)
        assertNull(resStill.event)
    }

    /**
     * Covers: TASK-C2-03, AC-C2-02
     * Requirement: 1999 ms vs 2000 ms stillness after shake count reached.
     */
    @Test
    fun stillness1999ms_vs_2000ms_TASK_C2_03_AC_C2_02() {
        val judge = TutorialShakeJudge()
        judge.start()

        // Build 8 valid shakes (window for 8th shake closes at 4900L with accel 0.5 m/s², starting stillness hold timer at 4900L)
        for (i in 0 until 8) {
            val ts = 1000L + (i * 500L)
            judge.onSample(createSample(ts, 15.0f))
            judge.onSample(createSample(ts + 400L, 0.5f))
        }

        // 1999 ms of stillness (at 6899L = 4900 + 1999) -> HOLDING, progress < 1.0, not completed
        val res1999 = judge.onSample(createSample(6899L, 0.5f))
        assertEquals(JudgeState.Status.HOLDING, res1999.state.status)
        assertTrue(res1999.state.progress < 1.0f)
        assertNull(res1999.event)

        // 2000 ms of stillness (at 6900L = 4900 + 2000) -> SUCCESS, completed
        val res2000 = judge.onSample(createSample(6900L, 0.5f))
        assertEquals(JudgeState.Status.SUCCESS, res2000.state.status)
        assertEquals(1.0f, res2000.state.progress, 0.001f)
        assertEquals(JudgeEvent.TutorialShakeDone, res2000.event)
    }

    /**
     * Covers: TASK-C2-03, AC-C2-03
     * Requirement: exactly one TutorialShakeDone event emitted.
     */
    @Test
    fun exactlyOneTutorialShakeDoneEvent_TASK_C2_03_AC_C2_03() {
        val judge = TutorialShakeJudge()
        judge.start()

        val events = mutableListOf<JudgeEvent>()

        // Build 8 valid shakes
        for (i in 0 until 8) {
            val ts = 1000L + (i * 500L)
            judge.onSample(createSample(ts, 15.0f)).event?.let { events.add(it) }
            judge.onSample(createSample(ts + 400L, 0.5f)).event?.let { events.add(it) }
        }

        // Stillness hold to completion (starts at 4900L, completes at 6900L)
        judge.onSample(createSample(6900L, 0.5f)).event?.let { events.add(it) }

        // Extra samples after completion
        judge.onSample(createSample(8000L, 0.5f)).event?.let { events.add(it) }
        judge.onSample(createSample(10000L, 15.0f)).event?.let { events.add(it) }

        assertEquals(1, events.size)
        assertEquals(JudgeEvent.TutorialShakeDone, events[0])
    }

    /**
     * Covers: TASK-C2-03, AC-C2-03
     * Requirement: stale samples after RESTARTED are ignored.
     */
    @Test
    fun staleSamplesAfterRestarted_areIgnored_TASK_C2_03_AC_C2_03() {
        val judge = TutorialShakeJudge()
        judge.start()

        // RESTARTED sample at 5000ms
        val resRestart = judge.onSample(createSample(5000L, validity = SensorSample.Validity.RESTARTED))
        assertEquals(JudgeState.Status.IN_PROGRESS, resRestart.state.status)

        // Stale sample at 4000ms (< 5000ms floor) is ignored, returns last emitted state
        val resStale = judge.onSample(createSample(4000L, 15.0f))
        assertEquals(resRestart.state, resStale.state)
        assertNull(resStale.event)

        // Valid sample at 5100ms (>= 5000ms floor) processed normally
        val resValid = judge.onSample(createSample(5100L, 15.0f))
        assertEquals(JudgeState.Status.IN_PROGRESS, resValid.state.status)
    }
}
