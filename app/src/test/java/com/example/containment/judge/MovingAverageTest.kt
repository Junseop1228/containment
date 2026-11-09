package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for [MovingAverage].
 * Covers TASK-C1-03, TASK-C1-05, AC-C1-02.
 */
class MovingAverageTest {

    /**
     * Covers: TASK-C1-03, TASK-C1-05
     * Requirement: a sample exactly windowMs old is in the window, as the KDoc says.
     */
    @Test
    fun sampleExactlyWindowMsOld_isIncludedInWindow_TASK_C1_03_TASK_C1_05() {
        val windowMs = 500L
        val ma = MovingAverage(windowMs)

        ma.add(1000L, 10.0f)

        // At timestamp 1500ms, the 1000ms sample is exactly 500ms old (1500 - 1000 = 500 == windowMs).
        // As documented in KDoc, lower bound is inclusive, so sample at 1000ms is INCLUDED.
        val avgAt1500 = ma.add(1500L, 20.0f)
        assertEquals(15.0f, avgAt1500, 0.001f) // (10.0 + 20.0) / 2 = 15.0

        // At timestamp 1501ms, the 1000ms sample is 501ms old (> windowMs), so it is EXCLUDED.
        val avgAt1501 = ma.add(1501L, 20.0f)
        assertEquals(20.0f, avgAt1501, 0.001f) // (20.0 + 20.0) / 2 = 20.0
    }

    /**
     * Covers: TASK-C1-03, TASK-C1-05
     * Requirement: a single outlier sample near a boundary does not flip the averaged value across it.
     */
    @Test
    fun singleOutlierSampleNearBoundary_doesNotFlipAveragedValueAcrossIt_TASK_C1_03_TASK_C1_05() {
        val windowMs = 500L
        val ma = MovingAverage(windowMs)

        // Stage 1 target angle is 15.0°, tolerance ±5.0° (range [10.0°, 20.0°]).
        // Feed 4 normal samples of 15.0° spaced 100ms apart.
        ma.add(1000L, 15.0f)
        ma.add(1100L, 15.0f)
        ma.add(1200L, 15.0f)
        ma.add(1300L, 15.0f)

        // An outlier spike of 25.0° arrives (above max tolerance 20.0°).
        val avgWithOutlier = ma.add(1400L, 25.0f)

        // Average of [15, 15, 15, 15, 25] = 85 / 5 = 17.0°
        assertEquals(17.0f, avgWithOutlier, 0.001f)

        // 17.0° is still within target range [10.0°, 20.0°]. The single outlier did NOT flip the averaged value across the boundary.
        val targetAngle = JudgeConfig.P1_STAGE_TARGET_ANGLES_DEG[0] // 15.0
        val tolerance = JudgeConfig.P1_STAGE_TOLERANCES_DEG[0] // 5.0
        val inTarget = (avgWithOutlier >= targetAngle - tolerance) && (avgWithOutlier <= targetAngle + tolerance)
        assertEquals(true, inTarget)
    }

    /**
     * Covers: TASK-C1-05, AC-C1-02
     * Requirement: the same sequence fed to two fresh instances gives identical outputs.
     */
    @Test
    fun identicalSequences_produceIdenticalOutputs_TASK_C1_05_AC_C1_02() {
        val ma1 = MovingAverage(500L)
        val ma2 = MovingAverage(500L)

        val inputs = listOf(
            100L to 10.0f,
            200L to 12.0f,
            300L to 8.0f,
            600L to 15.0f,
            700L to 20.0f
        )

        val outputs1 = inputs.map { (ts, v) -> ma1.add(ts, v) }
        val outputs2 = inputs.map { (ts, v) -> ma2.add(ts, v) }

        assertEquals(outputs1, outputs2)
    }

    /**
     * Covers: TASK-C1-03
     * Requirement: clear() empties the sample buffer.
     */
    @Test
    fun clear_emptiesSampleBuffer_TASK_C1_03() {
        val ma = MovingAverage(500L)
        ma.add(1000L, 100.0f)
        ma.clear()

        val avgAfterClear = ma.add(1050L, 10.0f)
        assertEquals(10.0f, avgAfterClear, 0.001f)
    }
}
