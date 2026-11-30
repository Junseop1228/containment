package com.example.containment.ui

import com.example.containment.judge.JudgeConfig
import com.example.containment.judge.LocationReading
import com.example.containment.judge.LocationTaskConfig
import com.example.containment.judge.LocationTaskJudge
import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.location.LocationFetchResult
import com.example.containment.ui.screens.tasks.LocationTaskStateHolder
import com.example.containment.ui.screens.tasks.LocationTaskUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Unit tests for [LocationTaskStateHolder].
 */
class LocationTaskStateHolderTest {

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
     * Requirement: No fetch before check(); initial state is Idle if not alreadyCompleted.
     */
    @Test
    fun noFetchBeforeCheck_initialStateIsIdle() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink()
        val holder = LocationTaskStateHolder(
            fetchLocation = {
                fetchCount++
                LocationFetchResult.Unavailable
            },
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        assertEquals(LocationTaskUiState.Idle, holder.state.value)
        assertEquals(0, fetchCount)
    }

    /**
     * Requirement: Second concurrent check() does not fetch again.
     */
    @Test
    fun concurrentCheck_doesNotFetchTwice() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink()
        val holder = LocationTaskStateHolder(
            fetchLocation = {
                fetchCount++
                delay(100L)
                LocationFetchResult.Unavailable
            },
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
     * Requirement: Four permission result cases.
     */
    @Test
    fun permissionResultCases_mapToExpectedStates() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink()
        val holder = LocationTaskStateHolder(
            fetchLocation = {
                fetchCount++
                LocationFetchResult.Unavailable
            },
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        // 1. FINE granted -> calls check()
        holder.onPermissionResult(fineGranted = true, coarseGranted = true, shouldShowRationale = false)
        delay(50L)
        assertEquals(1, fetchCount)

        // 2. COARSE only -> ApproximateOnly
        holder.onPermissionResult(fineGranted = false, coarseGranted = true, shouldShowRationale = false)
        assertEquals(LocationTaskUiState.ApproximateOnly, holder.state.value)

        // 3. Neither, rationale true -> PermissionDenied
        holder.onPermissionResult(fineGranted = false, coarseGranted = false, shouldShowRationale = true)
        assertEquals(LocationTaskUiState.PermissionDenied, holder.state.value)

        // 4. Neither, rationale false -> PermissionPermanentlyDenied
        holder.onPermissionResult(fineGranted = false, coarseGranted = false, shouldShowRationale = false)
        assertEquals(LocationTaskUiState.PermissionPermanentlyDenied, holder.state.value)
    }

    /**
     * Requirement: Each LocationFetchResult maps to its own state.
     */
    @Test
    fun locationFetchResults_mapToCorrespondingStates() = runBlocking {
        val sink = FakeSink()

        val results = listOf(
            LocationFetchResult.PlayServicesUnavailable to LocationTaskUiState.PlayServicesUnavailable,
            LocationFetchResult.PermissionDenied to LocationTaskUiState.PermissionDenied,
            LocationFetchResult.ApproximateOnly to LocationTaskUiState.ApproximateOnly,
            LocationFetchResult.LocationDisabled(null) to LocationTaskUiState.LocationDisabled(null),
            LocationFetchResult.Timeout to LocationTaskUiState.Timeout,
            LocationFetchResult.Unavailable to LocationTaskUiState.Unavailable,
            LocationFetchResult.MockLocationRejected to LocationTaskUiState.MockLocationRejected
        )

        for ((fetchRes, expectedState) in results) {
            val holder = LocationTaskStateHolder(
                fetchLocation = { fetchRes },
                sink = sink,
                alreadyCompleted = false,
                scope = this
            )
            holder.check()
            delay(50L)
            assertEquals(expectedState, holder.state.value)
        }
    }

    /**
     * Requirement: Inside delivers exactly once; Outside and AccuracyTooLow never deliver.
     */
    @Test
    fun insideDelivers_outsideAndAccuracyTooLowNeverDeliver() = runBlocking {
        val sink = FakeSink()
        val judge = LocationTaskJudge(
            LocationTaskConfig(
                targetLatitude = JudgeConfig.LOCATION_TARGET_LATITUDE,
                targetLongitude = JudgeConfig.LOCATION_TARGET_LONGITUDE,
                radiusMeters = 60.0,
                maxAccuracyMeters = 50.0f
            )
        )

        // 1. Outside
        val holderOutside = LocationTaskStateHolder(
            fetchLocation = {
                LocationFetchResult.Success(
                    LocationReading(latitude = 38.0, longitude = 128.0, accuracyMeters = 10.0f)
                )
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )
        holderOutside.check()
        delay(50L)
        assertTrue(holderOutside.state.value is LocationTaskUiState.Outside)
        assertEquals(0, sink.deliverCount)

        // 2. AccuracyTooLow
        val holderAccTooLow = LocationTaskStateHolder(
            fetchLocation = {
                LocationFetchResult.Success(
                    LocationReading(latitude = JudgeConfig.LOCATION_TARGET_LATITUDE, longitude = JudgeConfig.LOCATION_TARGET_LONGITUDE, accuracyMeters = 60.0f)
                )
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )
        holderAccTooLow.check()
        delay(50L)
        assertTrue(holderAccTooLow.state.value is LocationTaskUiState.AccuracyTooLow)
        assertEquals(0, sink.deliverCount)

        // 3. Inside -> delivers event and becomes Completed
        val holderInside = LocationTaskStateHolder(
            fetchLocation = {
                LocationFetchResult.Success(
                    LocationReading(latitude = JudgeConfig.LOCATION_TARGET_LATITUDE, longitude = JudgeConfig.LOCATION_TARGET_LONGITUDE, accuracyMeters = 10.0f)
                )
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )
        holderInside.check()
        delay(50L)
        assertEquals(LocationTaskUiState.Completed, holderInside.state.value)
        assertEquals(1, sink.deliverCount)
        assertEquals(OptionalTaskEvent.LocationClueCompleted, sink.deliveredEvent)
    }

    /**
     * Requirement: Failed delivery -> RecordFailed; retryRecord() delivers again while fetch count stays 1.
     */
    @Test
    fun failedDelivery_recordFailed_retryRecordDeliversAgainWithoutFetching() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink(deliveryResult = OptionalTaskDelivery.Failed("Save failed"))
        val judge = LocationTaskJudge()

        val holder = LocationTaskStateHolder(
            fetchLocation = {
                fetchCount++
                LocationFetchResult.Success(
                    LocationReading(latitude = JudgeConfig.LOCATION_TARGET_LATITUDE, longitude = JudgeConfig.LOCATION_TARGET_LONGITUDE, accuracyMeters = 10.0f)
                )
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)
        assertEquals(LocationTaskUiState.RecordFailed("Save failed"), holder.state.value)
        assertEquals(1, fetchCount)
        assertEquals(1, sink.deliverCount)

        // Change sink delivery to Delivered
        sink.deliveryResult = OptionalTaskDelivery.Delivered(false)

        // Retry recording
        holder.retryRecord()
        delay(50L)

        assertEquals(LocationTaskUiState.Completed, holder.state.value)
        assertEquals(1, fetchCount) // Fetch count stayed 1!
        assertEquals(2, sink.deliverCount)
    }

    /**
     * Requirement: Rejected delivery -> NotAccepted; subsequent check() ignored.
     */
    @Test
    fun rejectedDelivery_notAccepted_checkIgnored() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink(deliveryResult = OptionalTaskDelivery.Rejected("COMPLETED"))
        val judge = LocationTaskJudge()

        val holder = LocationTaskStateHolder(
            fetchLocation = {
                fetchCount++
                LocationFetchResult.Success(
                    LocationReading(latitude = JudgeConfig.LOCATION_TARGET_LATITUDE, longitude = JudgeConfig.LOCATION_TARGET_LONGITUDE, accuracyMeters = 10.0f)
                )
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)
        assertEquals(LocationTaskUiState.NotAccepted("COMPLETED"), holder.state.value)

        // Try checking again
        holder.check()
        delay(50L)
        assertEquals(1, fetchCount) // Ignored
    }

    /**
     * Requirement: After a Failed delivery, calling check() again (judge returns Inside with no new event)
     * delivers the stored pending event and does NOT jump to Completed without a Delivered result.
     */
    @Test
    fun recheckAfterFailedDelivery_redeliversPendingEvent_notCompletedUntilDelivered() = runBlocking {
        var fetchCount = 0
        val sink = FakeSink(deliveryResult = OptionalTaskDelivery.Failed("Disk error"))
        val judge = LocationTaskJudge()

        val holder = LocationTaskStateHolder(
            fetchLocation = {
                fetchCount++
                LocationFetchResult.Success(
                    LocationReading(latitude = JudgeConfig.LOCATION_TARGET_LATITUDE, longitude = JudgeConfig.LOCATION_TARGET_LONGITUDE, accuracyMeters = 10.0f)
                )
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        // First check -> judge returns Inside with event -> deliver fails -> RecordFailed
        holder.check()
        delay(50L)
        assertEquals(LocationTaskUiState.RecordFailed("Disk error"), holder.state.value)
        assertEquals(1, sink.deliverCount)

        // Second check -> judge returns Inside with NO new event (since judge emitted event on 1st time)
        // Holder must re-deliver stored pending event and NOT jump to Completed directly!
        holder.check()
        delay(50L)

        assertEquals(2, fetchCount)
        assertEquals(2, sink.deliverCount) // Delivers stored event again!
        assertEquals(LocationTaskUiState.RecordFailed("Disk error"), holder.state.value) // Still RecordFailed since delivery failed again

        // Now fix sink delivery and call check() a third time
        sink.deliveryResult = OptionalTaskDelivery.Delivered(false)
        holder.check()
        delay(50L)

        assertEquals(3, fetchCount)
        assertEquals(3, sink.deliverCount)
        assertEquals(LocationTaskUiState.Completed, holder.state.value) // Now Completed!
    }

    /**
     * Requirement: Non-cancellation exception from fetchLocation ends in Unavailable.
     */
    @Test
    fun fetchException_endsInUnavailable() = runBlocking {
        val sink = FakeSink()
        val holder = LocationTaskStateHolder(
            fetchLocation = {
                throw RuntimeException("Location hardware crash")
            },
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        assertEquals(LocationTaskUiState.Unavailable, holder.state.value)
    }

    /**
     * Requirement: Non-cancellation exception from sink.deliver ends in RecordFailed.
     */
    @Test
    fun deliverException_endsInRecordFailed() = runBlocking {
        val sink = FakeSink(shouldThrow = true)
        val judge = LocationTaskJudge()

        val holder = LocationTaskStateHolder(
            fetchLocation = {
                LocationFetchResult.Success(
                    LocationReading(latitude = JudgeConfig.LOCATION_TARGET_LATITUDE, longitude = JudgeConfig.LOCATION_TARGET_LONGITUDE, accuracyMeters = 10.0f)
                )
            },
            judge = judge,
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)

        assertTrue(holder.state.value is LocationTaskUiState.RecordFailed)
        val failedState = holder.state.value as LocationTaskUiState.RecordFailed
        assertEquals("Sink delivery network exception", failedState.message)
    }

    /**
     * Requirement: Returning from Settings when in PermissionPermanentlyDenied:
     * - fineGranted = true -> Idle
     * - fineGranted = false, coarseGranted = true -> ApproximateOnly
     * - both false -> state unchanged (PermissionPermanentlyDenied)
     */
    @Test
    fun onReturnedFromSettings_permissionPermanentlyDenied_transitionsAsExpected() = runBlocking {
        val sink = FakeSink()
        val holder = LocationTaskStateHolder(
            fetchLocation = { LocationFetchResult.Unavailable },
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        // Set state to PermissionPermanentlyDenied
        holder.onPermissionResult(fineGranted = false, coarseGranted = false, shouldShowRationale = false)
        assertEquals(LocationTaskUiState.PermissionPermanentlyDenied, holder.state.value)

        // 1. Both false -> state remains PermissionPermanentlyDenied
        holder.onReturnedFromSettings(fineGranted = false, coarseGranted = false, locationEnabled = true)
        assertEquals(LocationTaskUiState.PermissionPermanentlyDenied, holder.state.value)

        // 2. Coarse only -> state transitions to ApproximateOnly
        holder.onReturnedFromSettings(fineGranted = false, coarseGranted = true, locationEnabled = true)
        assertEquals(LocationTaskUiState.ApproximateOnly, holder.state.value)

        // Reset state back to PermissionPermanentlyDenied
        holder.onPermissionResult(fineGranted = false, coarseGranted = false, shouldShowRationale = false)
        assertEquals(LocationTaskUiState.PermissionPermanentlyDenied, holder.state.value)

        // 3. Fine granted -> state transitions to Idle
        holder.onReturnedFromSettings(fineGranted = true, coarseGranted = true, locationEnabled = true)
        assertEquals(LocationTaskUiState.Idle, holder.state.value)
    }

    /**
     * Requirement: Returning from Settings when in LocationDisabled:
     * - locationEnabled = true -> Idle
     * - locationEnabled = false -> state unchanged (LocationDisabled)
     */
    @Test
    fun onReturnedFromSettings_locationDisabled_transitionsAsExpected() = runBlocking {
        val sink = FakeSink()
        val holder = LocationTaskStateHolder(
            fetchLocation = { LocationFetchResult.LocationDisabled(null) },
            sink = sink,
            alreadyCompleted = false,
            scope = this
        )

        holder.check()
        delay(50L)
        assertTrue(holder.state.value is LocationTaskUiState.LocationDisabled)

        // 1. locationEnabled = false -> state unchanged
        holder.onReturnedFromSettings(fineGranted = true, coarseGranted = true, locationEnabled = false)
        assertTrue(holder.state.value is LocationTaskUiState.LocationDisabled)

        // 2. locationEnabled = true -> state transitions to Idle
        holder.onReturnedFromSettings(fineGranted = true, coarseGranted = true, locationEnabled = true)
        assertEquals(LocationTaskUiState.Idle, holder.state.value)
    }

    /**
     * Requirement: Returning from Settings when in Completed or other states -> state unchanged.
     */
    @Test
    fun onReturnedFromSettings_completedState_remainsUnchanged() = runBlocking {
        val sink = FakeSink()
        val holder = LocationTaskStateHolder(
            fetchLocation = { LocationFetchResult.Unavailable },
            sink = sink,
            alreadyCompleted = true,
            scope = this
        )

        assertEquals(LocationTaskUiState.Completed, holder.state.value)

        holder.onReturnedFromSettings(fineGranted = true, coarseGranted = true, locationEnabled = true)
        assertEquals(LocationTaskUiState.Completed, holder.state.value)
    }
}
