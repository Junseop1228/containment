package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinalGestureJudgeTest {

    private fun createSample(
        timestampMs: Long,
        faceDown: Boolean = true,
        rotationDeg: Float? = null,
        validity: SensorSample.Validity = SensorSample.Validity.OK
    ): SensorSample = SensorSample(
        timestampMs = timestampMs,
        tiltDeg = 0.0f,
        rotationDeg = rotationDeg,
        faceDown = faceDown,
        linearAccel = 0.0f,
        validity = validity
    )

    private fun createEyeSample(
        timestampMs: Long,
        faceDetected: Boolean = true,
        leftEyeOpenProb: Float? = 0.1f,
        rightEyeOpenProb: Float? = 0.1f
    ): EyeSample = EyeSample(
        timestampMs = timestampMs,
        faceDetected = faceDetected,
        leftEyeOpenProb = leftEyeOpenProb,
        rightEyeOpenProb = rightEyeOpenProb
    )

    @Test
    fun `inputs before start never progress or complete`() {
        val judge = resetGestureJudge()
        val sample = createSample(timestampMs = 1000L, faceDown = true)

        val stateBeforeStart = judge.update(sample)
        assertEquals(FinalGestureStatus.NOT_STARTED, stateBeforeStart.status)
        assertEquals(0.0f, stateBeforeStart.progress, 0.0f)
        assertEquals(0, stateBeforeStart.heldTicks)
        assertFalse(stateBeforeStart.completedEvent)
    }

    @Test
    fun `holding 2999 ms does not complete and 3000 ms completes`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)

        val stateAt0 = judge.update(createSample(timestampMs = 1000L, faceDown = true))
        assertEquals(FinalGestureStatus.HOLDING, stateAt0.status)
        assertFalse(stateAt0.completedEvent)

        val stateAt2999 = judge.update(createSample(timestampMs = 3999L, faceDown = true))
        assertEquals(FinalGestureStatus.HOLDING, stateAt2999.status)
        assertFalse(stateAt2999.completedEvent)

        val stateAt3000 = judge.update(createSample(timestampMs = 4000L, faceDown = true))
        assertEquals(FinalGestureStatus.COMPLETED, stateAt3000.status)
        assertEquals(1.0f, stateAt3000.progress, 0.0f)
        assertTrue(stateAt3000.completedEvent)
    }

    @Test
    fun `leaving target at 2500 ms resets timer and requires fresh 3000 ms hold`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)

        judge.update(createSample(timestampMs = 1000L, faceDown = true))
        judge.update(createSample(timestampMs = 3500L, faceDown = true)) // 2500 ms held

        val stateLeftTarget = judge.update(createSample(timestampMs = 3600L, faceDown = false))
        assertEquals(FinalGestureStatus.WAITING, stateLeftTarget.status)
        assertEquals(0.0f, stateLeftTarget.progress, 0.0f)
        assertEquals(0, stateLeftTarget.heldTicks)

        // Re-enter target at 4000 ms -> needs until 7000 ms to complete
        judge.update(createSample(timestampMs = 4000L, faceDown = true))
        val stateAt6999 = judge.update(createSample(timestampMs = 6999L, faceDown = true))
        assertEquals(FinalGestureStatus.HOLDING, stateAt6999.status)
        assertFalse(stateAt6999.completedEvent)

        val stateAt7000 = judge.update(createSample(timestampMs = 7000L, faceDown = true))
        assertEquals(FinalGestureStatus.COMPLETED, stateAt7000.status)
        assertTrue(stateAt7000.completedEvent)
    }

    @Test
    fun `heldTicks advances 0 to 1 to 2 at 0, 1000, and 2000 ms`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)

        val state0 = judge.update(createSample(timestampMs = 1000L, faceDown = true))
        assertEquals(0, state0.heldTicks)

        val state1000 = judge.update(createSample(timestampMs = 2000L, faceDown = true))
        assertEquals(1, state1000.heldTicks)

        val state2000 = judge.update(createSample(timestampMs = 3000L, faceDown = true))
        assertEquals(2, state2000.heldTicks)
    }

    @Test
    fun `completedEvent is true exactly once`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)

        judge.update(createSample(timestampMs = 1000L, faceDown = true))
        val completedState = judge.update(createSample(timestampMs = 4000L, faceDown = true))
        assertTrue(completedState.completedEvent)

        val subsequentState = judge.update(createSample(timestampMs = 5000L, faceDown = true))
        assertEquals(FinalGestureStatus.COMPLETED, subsequentState.status)
        assertFalse(subsequentState.completedEvent)
    }

    @Test
    fun `out of order sample after completion never repeats completedEvent`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)
        judge.update(createSample(timestampMs = 1000L))
        assertTrue(judge.update(createSample(timestampMs = 4000L)).completedEvent)

        val staleState = judge.update(createSample(timestampMs = 3500L, faceDown = false))
        assertEquals(FinalGestureStatus.COMPLETED, staleState.status)
        assertEquals(1.0f, staleState.progress, 0.0f)
        assertFalse(staleState.completedEvent)
    }

    @Test
    fun `sample before operation start after completion never repeats completedEvent`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)
        judge.update(createSample(timestampMs = 1000L))
        assertTrue(judge.update(createSample(timestampMs = 4000L)).completedEvent)

        val staleState = judge.update(createSample(timestampMs = 500L))
        assertEquals(FinalGestureStatus.COMPLETED, staleState.status)
        assertFalse(staleState.completedEvent)
    }

    @Test
    fun `normal subsequent update clears stored completion before stale samples arrive`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)
        judge.update(createSample(timestampMs = 1000L))
        assertTrue(judge.update(createSample(timestampMs = 4000L)).completedEvent)
        assertFalse(judge.update(createSample(timestampMs = 5000L)).completedEvent)

        for (timestampMs in listOf(3500L, 500L, 4000L, 6000L)) {
            val state = judge.update(createSample(timestampMs = timestampMs))
            assertEquals(FinalGestureStatus.COMPLETED, state.status)
            assertFalse("Unexpected completion event at $timestampMs", state.completedEvent)
        }
    }

    @Test
    fun `inputs earlier than start timestamp or last processed timestamp are ignored`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 2000L)

        // Before start operation time
        val stateBeforeStart = judge.update(createSample(timestampMs = 1500L, faceDown = true))
        assertEquals(FinalGestureStatus.WAITING, stateBeforeStart.status)

        // First valid input at 2000 ms
        val state1 = judge.update(createSample(timestampMs = 2000L, faceDown = true))
        assertEquals(FinalGestureStatus.HOLDING, state1.status)

        // Input out of timestamp order (1800 ms < last processed 2000 ms)
        val stateIgnored = judge.update(createSample(timestampMs = 1800L, faceDown = false))
        assertEquals(FinalGestureStatus.HOLDING, stateIgnored.status)
    }

    @Test
    fun `reset sets status back to NOT_STARTED and requires start again`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)

        judge.update(createSample(timestampMs = 1000L, faceDown = true))
        judge.reset()

        val stateAfterReset = judge.update(createSample(timestampMs = 2000L, faceDown = true))
        assertEquals(FinalGestureStatus.NOT_STARTED, stateAfterReset.status)

        judge.start(startTimeMs = 3000L)
        val stateAfterStart = judge.update(createSample(timestampMs = 3000L, faceDown = true))
        assertEquals(FinalGestureStatus.HOLDING, stateAfterStart.status)
    }

    @Test
    fun `RESET gesture target conditions`() {
        val judge = resetGestureJudge()
        judge.start(startTimeMs = 1000L)

        // validity != OK is out of target
        val invalidSample = createSample(timestampMs = 1000L, faceDown = true, validity = SensorSample.Validity.UNSUPPORTED)
        val state1 = judge.update(invalidSample)
        assertEquals(FinalGestureStatus.WAITING, state1.status)

        // faceDown = false is out of target
        val faceUpSample = createSample(timestampMs = 1100L, faceDown = false, validity = SensorSample.Validity.OK)
        val state2 = judge.update(faceUpSample)
        assertEquals(FinalGestureStatus.WAITING, state2.status)

        // OK and faceDown = true is in target
        val validSample = createSample(timestampMs = 1200L, faceDown = true, validity = SensorSample.Validity.OK)
        val state3 = judge.update(validSample)
        assertEquals(FinalGestureStatus.HOLDING, state3.status)
    }

    @Test
    fun `invalid sensor input discards an active hold`() {
        for (validity in listOf(
            SensorSample.Validity.RESTARTED,
            SensorSample.Validity.OFF_POSTURE,
            SensorSample.Validity.UNSUPPORTED
        )) {
            val judge = resetGestureJudge()
            judge.start(startTimeMs = 1000L)
            judge.update(createSample(timestampMs = 1000L))
            judge.update(createSample(timestampMs = 3500L))

            val invalidState = judge.update(createSample(timestampMs = 3600L, validity = validity))
            assertEquals(FinalGestureStatus.WAITING, invalidState.status)
            assertEquals(0.0f, invalidState.progress, 0.0f)
            assertEquals(0, invalidState.heldTicks)

            judge.update(createSample(timestampMs = 4000L))
            assertFalse(judge.update(createSample(timestampMs = 6999L)).completedEvent)
            assertTrue(judge.update(createSample(timestampMs = 7000L)).completedEvent)
        }
    }

    @Test
    fun `RELEASE gesture target conditions`() {
        val judge = releaseGestureJudge()
        judge.start(startTimeMs = 1000L)

        // 80.0 deg, 90.0 deg, and 100.0 deg are in target
        assertTrue(judge.update(createSample(1000L, faceDown = false, rotationDeg = 80.0f)).status == FinalGestureStatus.HOLDING)
        judge.start(1000L)
        assertTrue(judge.update(createSample(1000L, faceDown = false, rotationDeg = 90.0f)).status == FinalGestureStatus.HOLDING)
        judge.start(1000L)
        assertTrue(judge.update(createSample(1000L, faceDown = false, rotationDeg = 100.0f)).status == FinalGestureStatus.HOLDING)

        // 79.9 deg and 100.1 deg are out of target
        judge.start(1000L)
        assertTrue(judge.update(createSample(1000L, faceDown = false, rotationDeg = 79.9f)).status == FinalGestureStatus.WAITING)
        judge.start(1000L)
        assertTrue(judge.update(createSample(1000L, faceDown = false, rotationDeg = 100.1f)).status == FinalGestureStatus.WAITING)

        // null rotation is out of target
        judge.start(1000L)
        assertTrue(judge.update(createSample(1000L, faceDown = false, rotationDeg = null)).status == FinalGestureStatus.WAITING)

        // faceDown = true is out of target even with valid 90 deg rotation
        judge.start(1000L)
        assertTrue(judge.update(createSample(1000L, faceDown = true, rotationDeg = 90.0f)).status == FinalGestureStatus.WAITING)
    }

    @Test
    fun `SEAL gesture target conditions`() {
        val judge = sealGestureJudge()
        judge.start(startTimeMs = 1000L)

        // Both eyes at 0.1 are in target
        val bothClosed = createEyeSample(1000L, faceDetected = true, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.1f)
        assertEquals(FinalGestureStatus.HOLDING, judge.update(bothClosed).status)

        // One eye at 0.3 is out of target
        judge.start(1000L)
        val oneOpen = createEyeSample(1000L, faceDetected = true, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.3f)
        assertEquals(FinalGestureStatus.WAITING, judge.update(oneOpen).status)

        // Null probability is out of target
        judge.start(1000L)
        val nullProb = createEyeSample(1000L, faceDetected = true, leftEyeOpenProb = null, rightEyeOpenProb = 0.1f)
        assertEquals(FinalGestureStatus.WAITING, judge.update(nullProb).status)

        // faceDetected = false is out of target
        judge.start(1000L)
        val noFace = createEyeSample(1000L, faceDetected = false, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.1f)
        assertEquals(FinalGestureStatus.WAITING, judge.update(noFace).status)
    }

    @Test
    fun `SEAL accepts closed eye threshold and missing probability discards hold`() {
        val judge = sealGestureJudge()
        judge.start(startTimeMs = 1000L)
        val atThreshold = createEyeSample(1000L, leftEyeOpenProb = 0.2f, rightEyeOpenProb = 0.2f)
        assertEquals(FinalGestureStatus.HOLDING, judge.update(atThreshold).status)
        judge.update(atThreshold.copy(timestampMs = 3500L))

        val missing = judge.update(atThreshold.copy(timestampMs = 3600L, rightEyeOpenProb = null))
        assertEquals(FinalGestureStatus.WAITING, missing.status)
        assertEquals(0.0f, missing.progress, 0.0f)

        judge.update(atThreshold.copy(timestampMs = 4000L))
        assertFalse(judge.update(atThreshold.copy(timestampMs = 6999L)).completedEvent)
        assertTrue(judge.update(atThreshold.copy(timestampMs = 7000L)).completedEvent)
    }
}
