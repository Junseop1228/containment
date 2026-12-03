package com.example.containment.camera

import com.example.containment.judge.FinalGestureStatus
import com.example.containment.judge.sealGestureJudge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EyeSampleMapperTest {

    @Test
    fun `empty list gives no face and null probabilities with timestamp passed through`() {
        val sample = EyeSampleMapper.toSample(emptyList(), timestampMs = 12345L)

        assertEquals(12345L, sample.timestampMs)
        assertFalse(sample.faceDetected)
        assertNull(sample.leftEyeOpenProb)
        assertNull(sample.rightEyeOpenProb)
    }

    @Test
    fun `single face passes probabilities through`() {
        val face = DetectedFace(area = 100f, leftEyeOpenProb = 0.3f, rightEyeOpenProb = 0.4f)
        val sample = EyeSampleMapper.toSample(listOf(face), timestampMs = 1000L)

        assertEquals(1000L, sample.timestampMs)
        assertTrue(sample.faceDetected)
        assertEquals(0.3f, sample.leftEyeOpenProb!!, 0.001f)
        assertEquals(0.4f, sample.rightEyeOpenProb!!, 0.001f)
    }

    @Test
    fun `two faces uses face with larger area even when second in list`() {
        val faceSmall = DetectedFace(area = 50f, leftEyeOpenProb = 0.9f, rightEyeOpenProb = 0.9f)
        val faceLarge = DetectedFace(area = 200f, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.1f)

        val sample = EyeSampleMapper.toSample(listOf(faceSmall, faceLarge), timestampMs = 1000L)

        assertTrue(sample.faceDetected)
        assertEquals(0.1f, sample.leftEyeOpenProb!!, 0.001f)
        assertEquals(0.1f, sample.rightEyeOpenProb!!, 0.001f)
    }

    @Test
    fun `NaN becomes null, out of range probabilities are clamped`() {
        val faceNaN = DetectedFace(area = 100f, leftEyeOpenProb = Float.NaN, rightEyeOpenProb = 1.4f)
        val sampleNaN = EyeSampleMapper.toSample(listOf(faceNaN), timestampMs = 1000L)

        assertNull(sampleNaN.leftEyeOpenProb)
        assertEquals(1.0f, sampleNaN.rightEyeOpenProb!!, 0.001f)

        val faceNegative = DetectedFace(area = 100f, leftEyeOpenProb = -0.2f, rightEyeOpenProb = 0.5f)
        val sampleNegative = EyeSampleMapper.toSample(listOf(faceNegative), timestampMs = 1000L)

        assertEquals(0.0f, sampleNegative.leftEyeOpenProb!!, 0.001f)
        assertEquals(0.5f, sampleNegative.rightEyeOpenProb!!, 0.001f)
    }

    @Test
    fun `integration with real judge satisfies completion at 3000 ms`() {
        val judge = sealGestureJudge()
        judge.start(startTimeMs = 0L)

        val face = DetectedFace(area = 100f, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.1f)

        val state0 = judge.update(EyeSampleMapper.toSample(listOf(face), 0L))
        assertEquals(FinalGestureStatus.HOLDING, state0.status)
        assertFalse(state0.completedEvent)

        val state1000 = judge.update(EyeSampleMapper.toSample(listOf(face), 1000L))
        assertEquals(FinalGestureStatus.HOLDING, state1000.status)

        val state2000 = judge.update(EyeSampleMapper.toSample(listOf(face), 2000L))
        assertEquals(FinalGestureStatus.HOLDING, state2000.status)

        val state3000 = judge.update(EyeSampleMapper.toSample(listOf(face), 3000L))
        assertEquals(FinalGestureStatus.COMPLETED, state3000.status)
        assertTrue(state3000.completedEvent)
    }

    @Test
    fun `integration with real judge fails to complete when empty face list occurs at 1500 ms`() {
        val judge = sealGestureJudge()
        judge.start(startTimeMs = 0L)

        val face = DetectedFace(area = 100f, leftEyeOpenProb = 0.1f, rightEyeOpenProb = 0.1f)

        judge.update(EyeSampleMapper.toSample(listOf(face), 0L))
        judge.update(EyeSampleMapper.toSample(listOf(face), 1000L))

        val stateEmpty = judge.update(EyeSampleMapper.toSample(emptyList(), 1500L))
        assertEquals(FinalGestureStatus.WAITING, stateEmpty.status)

        val state3000 = judge.update(EyeSampleMapper.toSample(listOf(face), 3000L))
        assertFalse(state3000.completedEvent)
        assertFalse(state3000.status == FinalGestureStatus.COMPLETED)
    }
}
