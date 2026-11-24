package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/**
 * Unit tests for [LocationTaskJudge].
 * Covers TASK-C4-01, AC-C4-01.
 */
class LocationTaskJudgeTest {

    /**
     * Covers: TASK-C4-01, AC-C4-01
     * Requirement: distance between points 0.001° latitude apart gives ~111.19 m (tolerance 0.5 m); same point gives 0 m and Inside.
     */
    @Test
    fun distanceCalculation_pointsAndSamePoint_TASK_C4_01_AC_C4_01() {
        val lat1 = 37.6316
        val lon1 = 127.0773
        val lat2 = 37.6326 // 0.001° north

        val dist = LocationTaskJudge.calculateHaversineDistanceMeters(lat1, lon1, lat2, lon1)
        assertEquals(111.19, dist, 0.5)

        val judge = LocationTaskJudge(LocationTaskConfig(targetLatitude = lat1, targetLongitude = lon1))
        val res = judge.evaluate(LocationReading(latitude = lat1, longitude = lon1, accuracyMeters = 10.0f))

        assertTrue(res.outcome is LocationTaskOutcome.Inside)
        val inside = res.outcome as LocationTaskOutcome.Inside
        assertEquals(0.0, inside.distanceMeters, 0.001)
        assertEquals(OptionalTaskEvent.LocationClueCompleted, res.event)
    }

    /**
     * Covers: TASK-C4-01, AC-C4-01
     * Requirement: radius boundary: with radius set to exactly the computed distance, result is Inside; 0.01 m less gives Outside.
     */
    @Test
    fun radiusBoundary_exactIsInside_slightlyLessIsOutside_TASK_C4_01_AC_C4_01() {
        val lat1 = 37.6316
        val lon1 = 127.0773
        val lat2 = 37.6320
        val lon2 = 127.0773

        val computedDist = LocationTaskJudge.calculateHaversineDistanceMeters(lat1, lon1, lat2, lon2)

        // Config with radius set to exactly computedDist
        val judgeInside = LocationTaskJudge(
            LocationTaskConfig(targetLatitude = lat1, targetLongitude = lon1, radiusMeters = computedDist)
        )
        val resInside = judgeInside.evaluate(LocationReading(lat2, lon2, 10.0f))
        assertTrue(resInside.outcome is LocationTaskOutcome.Inside)
        assertEquals(computedDist, (resInside.outcome as LocationTaskOutcome.Inside).distanceMeters, 0.0001)

        // Config with radius set to computedDist - 0.01
        val judgeOutside = LocationTaskJudge(
            LocationTaskConfig(targetLatitude = lat1, targetLongitude = lon1, radiusMeters = computedDist - 0.01)
        )
        val resOutside = judgeOutside.evaluate(LocationReading(lat2, lon2, 10.0f))
        assertTrue(resOutside.outcome is LocationTaskOutcome.Outside)
        assertEquals(computedDist, (resOutside.outcome as LocationTaskOutcome.Outside).distanceMeters, 0.0001)
    }

    /**
     * Covers: TASK-C4-01, AC-C4-01
     * Requirement: accuracy boundary: accuracy == max is evaluated normally; max + 0.1 gives AccuracyTooLow even at target point.
     */
    @Test
    fun accuracyBoundary_exactIsAccepted_slightlyMoreIsAccuracyTooLow_TASK_C4_01_AC_C4_01() {
        val targetLat = 37.6316
        val targetLon = 127.0773
        val maxAcc = 50.0f

        val judge = LocationTaskJudge(
            LocationTaskConfig(
                targetLatitude = targetLat,
                targetLongitude = targetLon,
                maxAccuracyMeters = maxAcc
            )
        )

        // Exact max accuracy (50.0f) at target point -> Inside
        val resMaxAcc = judge.evaluate(LocationReading(targetLat, targetLon, 50.0f))
        assertTrue(resMaxAcc.outcome is LocationTaskOutcome.Inside)

        judge.reset()

        // Slightly higher accuracy (50.1f) at target point -> AccuracyTooLow
        val resTooLow = judge.evaluate(LocationReading(targetLat, targetLon, 50.1f))
        assertTrue(resTooLow.outcome is LocationTaskOutcome.AccuracyTooLow)
        assertEquals(50.1f, (resTooLow.outcome as LocationTaskOutcome.AccuracyTooLow).accuracyMeters, 0.001f)
        assertNull(resTooLow.event)
    }

    /**
     * Covers: TASK-C4-01, AC-C4-01
     * Requirement: invalid inputs (NaN, lat > 90, lon < -180, negative accuracy) yield InvalidInput with no event.
     */
    @Test
    fun invalidInputs_yieldInvalidInputWithNoEvent_TASK_C4_01_AC_C4_01() {
        val judge = LocationTaskJudge()

        val readings = listOf(
            LocationReading(Double.NaN, 127.0773, 10.0f),
            LocationReading(37.6316, Double.POSITIVE_INFINITY, 10.0f),
            LocationReading(91.0, 127.0773, 10.0f),
            LocationReading(-91.0, 127.0773, 10.0f),
            LocationReading(37.6316, -181.0, 10.0f),
            LocationReading(37.6316, 181.0, 10.0f),
            LocationReading(37.6316, 127.0773, -1.0f),
            LocationReading(37.6316, 127.0773, Float.NaN)
        )

        for (reading in readings) {
            val res = judge.evaluate(reading)
            assertEquals(LocationTaskOutcome.InvalidInput, res.outcome)
            assertNull(res.event)
        }
    }

    /**
     * Covers: TASK-C4-01, AC-C4-01
     * Requirement: first Inside emits event, second Inside does not emit, after reset() next Inside emits again. Outside and AccuracyTooLow never emit.
     */
    @Test
    fun eventEmission_firstInsideEmits_subsequentDoNot_resetsAndEmitsAgain_TASK_C4_01_AC_C4_01() {
        val judge = LocationTaskJudge(
            LocationTaskConfig(targetLatitude = 37.6316, targetLongitude = 127.0773, radiusMeters = 60.0, maxAccuracyMeters = 50.0f)
        )

        // 1. Outside point -> no event
        val resOutside = judge.evaluate(LocationReading(38.0, 128.0, 10.0f))
        assertTrue(resOutside.outcome is LocationTaskOutcome.Outside)
        assertNull(resOutside.event)

        // 2. Accuracy too low -> no event
        val resAccTooLow = judge.evaluate(LocationReading(37.6316, 127.0773, 60.0f))
        assertTrue(resAccTooLow.outcome is LocationTaskOutcome.AccuracyTooLow)
        assertNull(resAccTooLow.event)

        // 3. First Inside -> emits LocationClueCompleted
        val resInside1 = judge.evaluate(LocationReading(37.6316, 127.0773, 10.0f))
        assertTrue(resInside1.outcome is LocationTaskOutcome.Inside)
        assertEquals(OptionalTaskEvent.LocationClueCompleted, resInside1.event)

        // 4. Second Inside -> no event
        val resInside2 = judge.evaluate(LocationReading(37.6316, 127.0773, 10.0f))
        assertTrue(resInside2.outcome is LocationTaskOutcome.Inside)
        assertNull(resInside2.event)

        // 5. Reset judge
        judge.reset()

        // 6. Third Inside (after reset) -> emits LocationClueCompleted again
        val resInside3 = judge.evaluate(LocationReading(37.6316, 127.0773, 10.0f))
        assertTrue(resInside3.outcome is LocationTaskOutcome.Inside)
        assertEquals(OptionalTaskEvent.LocationClueCompleted, resInside3.event)
    }

    /**
     * Covers: TASK-C4-01, AC-C4-01
     * Requirement: near-antipodal points clamp haversine term to prevent NaN distance and return Outside with null event.
     */
    @Test
    fun nearAntipodalPoints_preventsNaNDistance_TASK_C4_01_AC_C4_01() {
        val lat1 = 87.5
        val lon1 = 180.0
        val lat2 = -87.5
        val lon2 = 0.0

        val dist = LocationTaskJudge.calculateHaversineDistanceMeters(lat1, lon1, lat2, lon2)
        assertFalse(dist.isNaN())
        assertEquals(PI * 6371008.8, dist, 1.0)

        val judge = LocationTaskJudge(LocationTaskConfig(targetLatitude = lat2, targetLongitude = lon2))
        val res = judge.evaluate(LocationReading(latitude = lat1, longitude = lon1, accuracyMeters = 10.0f))

        assertTrue(res.outcome is LocationTaskOutcome.Outside)
        assertNull(res.event)
    }
}
