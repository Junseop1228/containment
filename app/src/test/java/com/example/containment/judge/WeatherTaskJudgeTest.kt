package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Unit tests for [WeatherTaskJudge] and [DailyTargetCalculator].
 * Covers TASK-C5-01, AC-C5-01, AC-C5-02, AC-C5-03.
 */
class WeatherTaskJudgeTest {

    /**
     * Covers: TASK-C5-01, AC-C5-01
     * Requirement: same date always gives the same target across separate instances.
     */
    @Test
    fun determinism_sameDateGivesSameTarget_TASK_C5_01_AC_C5_01() {
        val date = LocalDate.of(2026, 11, 21)
        val target1 = DailyTargetCalculator.targetFor(date, "SEOUL")
        val target2 = DailyTargetCalculator.targetFor(date, "SEOUL")

        val clock1 = Clock.fixed(Instant.parse("2026-11-21T10:00:00Z"), ZoneId.of("Asia/Seoul"))
        val clock2 = Clock.fixed(Instant.parse("2026-11-21T12:00:00Z"), ZoneId.of("Asia/Seoul"))

        val judge1 = WeatherTaskJudge(clock = clock1)
        val judge2 = WeatherTaskJudge(clock = clock2)

        assertEquals(target1, target2)
        assertEquals(judge1.todayTarget(), judge2.todayTarget())
        assertEquals(target1, judge1.todayTarget())
    }

    /**
     * Covers: TASK-C5-01
     * Requirement: pinned regression test with literal expected values for fixed dates.
     * Note: These values are tied to the formula in DEC-10 and must change ONLY together with DEC-10.
     */
    @Test
    fun regressionTest_pinnedTargetValues_TASK_C5_01() {
        val targetNov21 = DailyTargetCalculator.targetFor(LocalDate.of(2026, 11, 21), "SEOUL")
        val targetDec08 = DailyTargetCalculator.targetFor(LocalDate.of(2026, 12, 8), "SEOUL")
        val targetJan01 = DailyTargetCalculator.targetFor(LocalDate.of(2027, 1, 1), "SEOUL")

        assertEquals(1, targetNov21)
        assertEquals(3, targetDec08)
        assertEquals(6, targetJan01)
    }

    /**
     * Covers: TASK-C5-01, AC-C5-01
     * Requirement: every target for 3650 days stays within [min, max], and every value in range appears in 365 days.
     */
    @Test
    fun targetRangeAndDistribution_TASK_C5_01_AC_C5_01() {
        val startDate = LocalDate.of(2026, 1, 1)
        val minC = -2
        val maxC = 8
        val expectedValues = (minC..maxC).toSet()

        // 1. Every value in 3650 days stays in [minC, maxC]
        for (i in 0L until 3650L) {
            val date = startDate.plusDays(i)
            val target = DailyTargetCalculator.targetFor(date, "SEOUL", minC, maxC)
            assertTrue("Target $target out of range [$minC, $maxC]", target in minC..maxC)
        }

        // 2. Every value in range appears at least once in 365 days
        val observedValuesIn365Days = (0L until 365L).map { i ->
            DailyTargetCalculator.targetFor(startDate.plusDays(i), "SEOUL", minC, maxC)
        }.toSet()

        assertEquals(expectedValues, observedValuesIn365Days)
    }

    /**
     * Covers: TASK-C5-01, AC-C5-01
     * Requirement: time zone handling - 2026-11-21T15:30:00Z is 2026-11-22 in Asia/Seoul.
     * Clock in UTC must yield the same result as targetFor(2026-11-22).
     */
    @Test
    fun timeZoneHandling_UTCClockConvertsToAsiaSeoulDate_TASK_C5_01_AC_C5_01() {
        // 2026-11-21T15:30:00Z = 2026-11-22 00:30:00 KST
        val instant = Instant.parse("2026-11-21T15:30:00Z")
        val utcClock = Clock.fixed(instant, ZoneOffset.UTC)

        val judge = WeatherTaskJudge(clock = utcClock)
        val expectedTarget = DailyTargetCalculator.targetFor(LocalDate.of(2026, 11, 22), "SEOUL")

        assertEquals(expectedTarget, judge.todayTarget())
    }

    /**
     * Covers: TASK-C5-01, AC-C5-01
     * Requirement: midnight boundary - 23:59:59 KST vs 00:00:00 KST use different dates.
     */
    @Test
    fun midnightBoundary_235959_vs_000000_KST_TASK_C5_01_AC_C5_01() {
        val instantBeforeMidnight = Instant.parse("2026-11-21T14:59:59Z") // 23:59:59 KST on Nov 21
        val instantAtMidnight = Instant.parse("2026-11-21T15:00:00Z")     // 00:00:00 KST on Nov 22

        val judge1 = WeatherTaskJudge(clock = Clock.fixed(instantBeforeMidnight, ZoneOffset.UTC))
        val judge2 = WeatherTaskJudge(clock = Clock.fixed(instantAtMidnight, ZoneOffset.UTC))

        val targetNov21 = DailyTargetCalculator.targetFor(LocalDate.of(2026, 11, 21), "SEOUL")
        val targetNov22 = DailyTargetCalculator.targetFor(LocalDate.of(2026, 11, 22), "SEOUL")

        assertEquals(targetNov21, judge1.todayTarget())
        assertEquals(targetNov22, judge2.todayTarget())
    }

    /**
     * Covers: TASK-C5-01, AC-C5-03
     * Requirement: rounding cases: 12.5 -> 13, -2.5 -> -2, -2.51 -> -3.
     */
    @Test
    fun roundingSemantics_12_5_neg2_5_neg2_51_TASK_C5_01_AC_C5_03() {
        val clock = Clock.fixed(Instant.parse("2026-11-21T12:00:00Z"), ZoneId.of("Asia/Seoul"))

        // Set config minC = maxC = 13
        val judge13 = WeatherTaskJudge(
            config = WeatherTaskConfig(minC = 13, maxC = 13),
            clock = clock
        )
        val res12_5 = judge13.evaluate(12.5)
        assertTrue(res12_5.outcome is WeatherTaskOutcome.Match)
        assertEquals(13, (res12_5.outcome as WeatherTaskOutcome.Match).roundedCurrentC)

        // Set config minC = maxC = -2
        val judgeNeg2 = WeatherTaskJudge(
            config = WeatherTaskConfig(minC = -2, maxC = -2),
            clock = clock
        )
        val resNeg2_5 = judgeNeg2.evaluate(-2.5)
        assertTrue(resNeg2_5.outcome is WeatherTaskOutcome.Match)
        assertEquals(-2, (resNeg2_5.outcome as WeatherTaskOutcome.Match).roundedCurrentC)

        // Set config minC = maxC = -3
        val judgeNeg3 = WeatherTaskJudge(
            config = WeatherTaskConfig(minC = -3, maxC = -3),
            clock = clock
        )
        val resNeg2_51 = judgeNeg3.evaluate(-2.51)
        assertTrue(resNeg2_51.outcome is WeatherTaskOutcome.Match)
        assertEquals(-3, (resNeg2_51.outcome as WeatherTaskOutcome.Match).roundedCurrentC)
    }

    /**
     * Covers: TASK-C5-01, AC-C5-03
     * Requirement: match and mismatch at target.
     */
    @Test
    fun matchAndMismatchAtTarget_TASK_C5_01_AC_C5_03() {
        val clock = Clock.fixed(Instant.parse("2026-11-21T12:00:00Z"), ZoneId.of("Asia/Seoul"))
        val judge = WeatherTaskJudge(clock = clock)
        val target = judge.todayTarget()

        // Exact match
        val resMatch = judge.evaluate(target.toDouble())
        assertTrue(resMatch.outcome is WeatherTaskOutcome.Match)
        assertEquals(OptionalTaskEvent.WeatherClueUnlocked, resMatch.event)

        // Mismatch
        val resMismatch = judge.evaluate((target + 5).toDouble())
        assertTrue(resMismatch.outcome is WeatherTaskOutcome.Mismatch)
        assertNull(resMismatch.event)
    }

    /**
     * Covers: TASK-C5-01, AC-C5-03
     * Requirement: NaN and infinity give InvalidInput with no event.
     */
    @Test
    fun invalidInputs_NaNAndInfinity_TASK_C5_01_AC_C5_03() {
        val judge = WeatherTaskJudge()

        val resNaN = judge.evaluate(Double.NaN)
        assertEquals(WeatherTaskOutcome.InvalidInput, resNaN.outcome)
        assertNull(resNaN.event)

        val resPosInf = judge.evaluate(Double.POSITIVE_INFINITY)
        assertEquals(WeatherTaskOutcome.InvalidInput, resPosInf.outcome)
        assertNull(resPosInf.event)

        val resNegInf = judge.evaluate(Double.NEGATIVE_INFINITY)
        assertEquals(WeatherTaskOutcome.InvalidInput, resNegInf.outcome)
        assertNull(resNegInf.event)
    }

    /**
     * Covers: TASK-C5-01, AC-C5-03
     * Requirement: event emitted once, second match gives no event, emits again after reset().
     */
    @Test
    fun eventEmission_firstMatchEmits_subsequentDoNot_resetsAndEmitsAgain_TASK_C5_01_AC_C5_03() {
        val clock = Clock.fixed(Instant.parse("2026-11-21T12:00:00Z"), ZoneId.of("Asia/Seoul"))
        val judge = WeatherTaskJudge(clock = clock)
        val target = judge.todayTarget().toDouble()

        // First match -> emits WeatherClueUnlocked
        val res1 = judge.evaluate(target)
        assertTrue(res1.outcome is WeatherTaskOutcome.Match)
        assertEquals(OptionalTaskEvent.WeatherClueUnlocked, res1.event)

        // Second match -> no event
        val res2 = judge.evaluate(target)
        assertTrue(res2.outcome is WeatherTaskOutcome.Match)
        assertNull(res2.event)

        // Reset
        judge.reset()

        // Third match after reset -> emits WeatherClueUnlocked again
        val res3 = judge.evaluate(target)
        assertTrue(res3.outcome is WeatherTaskOutcome.Match)
        assertEquals(OptionalTaskEvent.WeatherClueUnlocked, res3.event)
    }
}
