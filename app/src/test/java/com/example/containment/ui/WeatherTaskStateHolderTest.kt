package com.example.containment.ui

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.judge.WeatherTaskConfig
import com.example.containment.judge.WeatherTaskJudge
import com.example.containment.ui.screens.tasks.WeatherTaskStateHolder
import com.example.containment.ui.screens.tasks.WeatherTaskUiState
import com.example.containment.weather.WeatherFetchResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Unit tests for [WeatherTaskStateHolder].
 */
class WeatherTaskStateHolderTest {

    private val fixedClock = Clock.fixed(
        Instant.parse("2026-11-21T12:00:00Z"),
        ZoneId.of("Asia/Seoul")
    )

    private class FakeSink(
        var deliveryResult: OptionalTaskDelivery = OptionalTaskDelivery.Delivered(false),
        var shouldThrow: Boolean = false
    ) : OptionalTaskEventSink {
        var deliverCount = 0
        var deliveredEvent: OptionalTaskEvent? = null

        override suspend fun deliver(event: OptionalTaskEvent): OptionalTaskDelivery {
            deliverCount++
            deliveredEvent = event
            if (shouldThrow) {
                throw IOException("Sink delivery network exception")
            }
            return deliveryResult
        }
    }

    /**
     * Requirement: No fetch before check(); initial state is Idle with today's target if not alreadyCompleted.
     */
    @Test
    fun noFetchBeforeCheck_initialStateIsIdleWithTarget() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                fetchCount++
                WeatherFetchResult.NoNetwork
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        assertEquals(WeatherTaskUiState.Idle(targetC), holder.state.value)
        assertEquals(0, fetchCount)
    }

    /**
     * Requirement: Second concurrent check() does not fetch twice.
     */
    @Test
    fun concurrentCheck_doesNotFetchTwice() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                fetchCount++
                delay(100L)
                WeatherFetchResult.NoNetwork
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        holder.check() // Second concurrent check
        delay(150L)

        assertEquals(1, fetchCount)
    }

    /**
     * Requirement: Each fetch failure maps to its own state and never delivers.
     */
    @Test
    fun fetchFailures_mapToCorrespondingStatesAndNeverDeliver() = runBlocking {
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)

        val failures = listOf(
            WeatherFetchResult.NoNetwork to WeatherTaskUiState.NoNetwork,
            WeatherFetchResult.Timeout to WeatherTaskUiState.Timeout,
            WeatherFetchResult.HttpError(404) to WeatherTaskUiState.HttpError(404),
            WeatherFetchResult.ParseError to WeatherTaskUiState.ParseError
        )

        for ((fetchRes, expectedState) in failures) {
            val holder = WeatherTaskStateHolder(
                fetchTemperature = { fetchRes },
                judge = judge,
                sink = sink,
                alreadyCompleted = false,
                scope = this
            )
            holder.check()
            delay(50L)
            assertEquals(expectedState, holder.state.value)
            assertEquals(0, sink.deliverCount)
        }
    }

    /**
     * Requirement: Mismatch state when temperature does not match target; never delivers.
     */
    @Test
    fun mismatch_neverDelivers() = runBlocking {
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()
        val wrongTemp = (targetC + 5).toDouble()

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                WeatherFetchResult.Success(temperatureC = wrongTemp, observedAt = "2026-11-21T12:00")
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        val state = holder.state.value
        assertTrue(state is WeatherTaskUiState.Mismatch)
        val mismatch = state as WeatherTaskUiState.Mismatch
        assertEquals(targetC, mismatch.targetC)
        assertEquals(targetC + 5, mismatch.roundedCurrentC)
        assertEquals(0, sink.deliverCount)
    }

    /**
     * Requirement: Match delivers exactly once and ends in Completed.
     */
    @Test
    fun match_deliversExactlyOnce_endsInCompleted() = runBlocking {
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                WeatherFetchResult.Success(temperatureC = targetC.toDouble(), observedAt = "2026-11-21T12:00")
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        assertEquals(WeatherTaskUiState.Completed, holder.state.value)
        assertEquals(1, sink.deliverCount)
        assertEquals(OptionalTaskEvent.WeatherClueUnlocked, sink.deliveredEvent)
    }

    /**
     * Requirement: Failed delivery ends in RecordFailed; retryRecord() re-delivers while fetch count stays 1.
     */
    @Test
    fun failedDelivery_recordFailed_retryRecordDeliversAgainWithoutFetching() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink(deliveryResult = OptionalTaskDelivery.Failed("Save failed"))
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                fetchCount++
                WeatherFetchResult.Success(temperatureC = targetC.toDouble(), observedAt = "2026-11-21T12:00")
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        assertEquals(WeatherTaskUiState.RecordFailed("Save failed"), holder.state.value)
        assertEquals(1, fetchCount)
        assertEquals(1, sink.deliverCount)

        // Change sink delivery to Delivered
        sink.deliveryResult = OptionalTaskDelivery.Delivered(false)

        // Retry recording
        holder.retryRecord()
        delay(50L)

        assertEquals(WeatherTaskUiState.Completed, holder.state.value)
        assertEquals(1, fetchCount) // Fetch count stayed 1!
        assertEquals(2, sink.deliverCount)
    }

    /**
     * Requirement: Rejected delivery ends in NotAccepted; subsequent check() is ignored.
     */
    @Test
    fun rejectedDelivery_notAccepted_checkIgnored() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink(deliveryResult = OptionalTaskDelivery.Rejected("COMPLETED"))
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                fetchCount++
                WeatherFetchResult.Success(temperatureC = targetC.toDouble(), observedAt = "2026-11-21T12:00")
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        assertEquals(WeatherTaskUiState.NotAccepted("COMPLETED"), holder.state.value)

        // Try checking again
        holder.check()
        delay(50L)

        assertEquals(1, fetchCount) // Ignored
    }

    /**
     * Requirement: alreadyCompleted = true starts in Completed state without fetching.
     */
    @Test
    fun alreadyCompleted_startsInCompletedState() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                fetchCount++
                WeatherFetchResult.NoNetwork
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = true,
            scope = this
        )

        assertEquals(WeatherTaskUiState.Completed, holder.state.value)
        assertEquals(0, fetchCount)

        // check() ignored
        holder.check()
        delay(50L)
        assertEquals(0, fetchCount)
    }

    /**
     * Requirement: A thrown exception from fetchTemperature ends in Unavailable.
     */
    @Test
    fun fetchException_endsInUnavailable() = runBlocking {
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                throw RuntimeException("Network crash")
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        assertEquals(WeatherTaskUiState.Unavailable, holder.state.value)
    }

    /**
     * Requirement: Mismatch.targetC equals outcome's targetC.
     */
    @Test
    fun mismatchTargetC_equalsOutcomeTargetC() = runBlocking {
        val sink = FakeSink()
        val judge = WeatherTaskJudge(clock = fixedClock)
        val targetC = judge.todayTarget()

        val holder = WeatherTaskStateHolder(
            fetchTemperature = {
                WeatherFetchResult.Success(temperatureC = (targetC + 2).toDouble(), observedAt = "2026-11-21T12:00")
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        assertTrue(holder.state.value is WeatherTaskUiState.Mismatch)
        val mismatch = holder.state.value as WeatherTaskUiState.Mismatch
        assertEquals(targetC, mismatch.targetC)
        assertEquals(targetC + 2, mismatch.roundedCurrentC)
    }
}
