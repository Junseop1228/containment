package com.example.containment.weather

import com.example.containment.judge.WeatherTaskJudge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Unit tests for [DailyWeatherCheckPolicy].
 */
class DailyWeatherCheckPolicyTest {

    private val fixedClock = Clock.fixed(
        Instant.parse("2026-11-21T12:00:00Z"),
        ZoneId.of("Asia/Seoul")
    )

    @Test
    fun match_returnsNotifyWithCorrectTargetAndCurrent_TASK_C5_04() {
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()

        val result = WeatherFetchResult.Success(temperatureC = targetC.toDouble(), observedAt = "2026-11-21T12:00")
        val decision = DailyWeatherCheckPolicy.decide(result, judge)

        assertTrue(decision is DailyCheckDecision.Notify)
        val notify = decision as DailyCheckDecision.Notify
        assertEquals(targetC, notify.targetC)
        assertEquals(targetC, notify.currentC)
    }

    @Test
    fun mismatch_returnsSilent_TASK_C5_04() {
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()

        val result = WeatherFetchResult.Success(temperatureC = (targetC + 5).toDouble(), observedAt = "2026-11-21T12:00")
        val decision = DailyWeatherCheckPolicy.decide(result, judge)

        assertEquals(DailyCheckDecision.Silent, decision)
    }

    @Test
    fun nanTemperature_returnsSilent_TASK_C5_04() {
        val judge = WeatherTaskJudge(clock = fixedClock)

        val result = WeatherFetchResult.Success(temperatureC = Double.NaN, observedAt = "2026-11-21T12:00")
        val decision = DailyWeatherCheckPolicy.decide(result, judge)

        assertEquals(DailyCheckDecision.Silent, decision)
    }

    @Test
    fun httpErrorAndParseError_returnSilent_TASK_C5_04() {
        val judge = WeatherTaskJudge(clock = fixedClock)

        assertEquals(DailyCheckDecision.Silent, DailyWeatherCheckPolicy.decide(WeatherFetchResult.HttpError(500), judge))
        assertEquals(DailyCheckDecision.Silent, DailyWeatherCheckPolicy.decide(WeatherFetchResult.ParseError, judge))
    }

    @Test
    fun noNetworkAndTimeout_returnRetry_TASK_C5_04() {
        val judge = WeatherTaskJudge(clock = fixedClock)

        assertEquals(DailyCheckDecision.Retry, DailyWeatherCheckPolicy.decide(WeatherFetchResult.NoNetwork, judge))
        assertEquals(DailyCheckDecision.Retry, DailyWeatherCheckPolicy.decide(WeatherFetchResult.Timeout, judge))
    }

    @Test
    fun repeatedDecideCalls_returnNotifyBothTimes_independentOfEventState_TASK_C5_04() {
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()
        val result = WeatherFetchResult.Success(temperatureC = targetC.toDouble(), observedAt = "2026-11-21T12:00")

        val decision1 = DailyWeatherCheckPolicy.decide(result, judge)
        val decision2 = DailyWeatherCheckPolicy.decide(result, judge)

        assertTrue(decision1 is DailyCheckDecision.Notify)
        assertTrue(decision2 is DailyCheckDecision.Notify)
    }
}
