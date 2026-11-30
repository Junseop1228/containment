package com.example.containment.ui

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.story.CurrentRun
import com.example.containment.story.ProgressSnapshot
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunFacts
import com.example.containment.story.RunProgress
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.ui.screens.tasks.RunProgressOptionalTaskSink
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Unit tests for [RunProgressOptionalTaskSink].
 */
class RunProgressOptionalTaskSinkTest {

    private fun createDummyRunProgress(runId: String): RunProgress {
        val facts = RunFacts(runId = runId)
        return RunProgress(
            owner = com.example.containment.story.LocalRunOwner("local_owner"),
            current = CurrentRun.Active(facts),
            completedRuns = emptyMap()
        )
    }

    /**
     * Requirement: LocationClueCompleted maps Committed to Delivered(duplicate).
     */
    @Test
    fun locationClueCompleted_committedMapsToDelivered() = runBlocking {
        var executedCommand: RunCommand? = null
        val dummyProgress = createDummyRunProgress("test_run")

        val sink = RunProgressOptionalTaskSink(
            execute = { cmd ->
                executedCommand = cmd
                RunCommandResult.Committed(dummyProgress, duplicate = false)
            },
            runId = "test_run"
        )

        val result = sink.deliver(OptionalTaskEvent.LocationClueCompleted)

        assertTrue(result is OptionalTaskDelivery.Delivered)
        assertFalse((result as OptionalTaskDelivery.Delivered).duplicate)
        assertTrue(executedCommand is RunCommand.ConfirmCondition)
        val confirmCmd = executedCommand as RunCommand.ConfirmCondition
        assertEquals("test_run", confirmCmd.expectedRunId)
        assertEquals(VerifiedRunCondition.LOCATION_TASK, confirmCmd.condition)
    }

    /**
     * Requirement: PENDING_SAVE and NOT_INITIALIZED rejections map to Failed.
     */
    @Test
    fun rejectionPendingSaveAndNotInitialized_mapToFailed() = runBlocking {
        val sinkPending = RunProgressOptionalTaskSink(
            execute = { RunCommandResult.Rejected(RunCommandRejection.PENDING_SAVE) },
            runId = "test_run"
        )
        val resPending = sinkPending.deliver(OptionalTaskEvent.LocationClueCompleted)
        assertTrue(resPending is OptionalTaskDelivery.Failed)
        assertEquals("PENDING_SAVE", (resPending as OptionalTaskDelivery.Failed).cause)

        val sinkNotInit = RunProgressOptionalTaskSink(
            execute = { RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED) },
            runId = "test_run"
        )
        val resNotInit = sinkNotInit.deliver(OptionalTaskEvent.LocationClueCompleted)
        assertTrue(resNotInit is OptionalTaskDelivery.Failed)
        assertEquals("NOT_INITIALIZED", (resNotInit as OptionalTaskDelivery.Failed).cause)
    }

    /**
     * Requirement: Other rejection reasons map to Rejected.
     */
    @Test
    fun otherRejectionReasons_mapToRejected() = runBlocking {
        val sinkCompleted = RunProgressOptionalTaskSink(
            execute = { RunCommandResult.Rejected(RunCommandRejection.COMPLETED) },
            runId = "test_run"
        )
        val resCompleted = sinkCompleted.deliver(OptionalTaskEvent.LocationClueCompleted)
        assertTrue(resCompleted is OptionalTaskDelivery.Rejected)
        assertEquals("COMPLETED", (resCompleted as OptionalTaskDelivery.Rejected).reason)
    }

    /**
     * Requirement: SaveFailed and ValidationFailed map to Failed.
     */
    @Test
    fun saveFailedAndValidationFailed_mapToFailed() = runBlocking {
        val sinkSaveFailed = RunProgressOptionalTaskSink(
            execute = { RunCommandResult.SaveFailed(IOException("Disk full")) },
            runId = "test_run"
        )
        val resSaveFailed = sinkSaveFailed.deliver(OptionalTaskEvent.LocationClueCompleted)
        assertTrue(resSaveFailed is OptionalTaskDelivery.Failed)
        assertEquals("Disk full", (resSaveFailed as OptionalTaskDelivery.Failed).cause)

        val sinkValFailed = RunProgressOptionalTaskSink(
            execute = { RunCommandResult.ValidationFailed(IllegalArgumentException("Bad state")) },
            runId = "test_run"
        )
        val resValFailed = sinkValFailed.deliver(OptionalTaskEvent.LocationClueCompleted)
        assertTrue(resValFailed is OptionalTaskDelivery.Failed)
        assertEquals("Bad state", (resValFailed as OptionalTaskDelivery.Failed).cause)
    }

    /**
     * Requirement: WeatherClueUnlocked maps Committed to Delivered(duplicate).
     */
    @Test
    fun weatherClueUnlocked_committedMapsToDelivered() = runBlocking {
        var executedCommand: RunCommand? = null
        val dummyProgress = createDummyRunProgress("test_run")

        val sink = RunProgressOptionalTaskSink(
            execute = { cmd ->
                executedCommand = cmd
                RunCommandResult.Committed(dummyProgress, duplicate = false)
            },
            runId = "test_run"
        )

        val result = sink.deliver(OptionalTaskEvent.WeatherClueUnlocked)

        assertTrue(result is OptionalTaskDelivery.Delivered)
        assertFalse((result as OptionalTaskDelivery.Delivered).duplicate)
        assertTrue(executedCommand is RunCommand.ConfirmCondition)
        val confirmCmd = executedCommand as RunCommand.ConfirmCondition
        assertEquals("test_run", confirmCmd.expectedRunId)
        assertEquals(VerifiedRunCondition.WEATHER_CLUE, confirmCmd.condition)
    }

    /**
     * Requirement: Unconnected QR event returns NotConnected without calling execute.
     */
    @Test
    fun unconnectedEvents_returnNotConnectedWithoutExecuting() = runBlocking {
        var called = false
        val sink = RunProgressOptionalTaskSink(
            execute = {
                called = true
                RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST)
            },
            runId = "test_run"
        )

        val resQR = sink.deliver(OptionalTaskEvent.ExternalRecordLinked("other_uid"))
        assertEquals(OptionalTaskDelivery.NotConnected, resQR)
        assertFalse(called)
    }
}
