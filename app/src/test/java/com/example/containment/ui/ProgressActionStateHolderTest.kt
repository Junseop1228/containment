package com.example.containment.ui

import com.example.containment.story.InitializationState
import com.example.containment.story.MessageId
import com.example.containment.story.ProgressData
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressStorage
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.SaveStatus
import com.example.containment.ui.screens.ProgressActionStateHolder
import com.example.containment.ui.screens.MessageDisplayStateHolder
import com.example.containment.ui.screens.ProgressActionStatus
import com.example.containment.ui.screens.savedProgressSnapshot
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class ProgressActionStateHolderTest {
    private val p3 = ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM)
    private val record = ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD)
    private val repositories = mutableListOf<ProgressRepository>()

    private class Storage : ProgressStorage {
        lateinit var disk: RunProgress
        var fail = false
        var gate: CompletableDeferred<Unit>? = null
        val entered = CompletableDeferred<Unit>()
        var writes = 0
        override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress {
            if (!::disk.isInitialized) disk = RunProgressMapping.fromV1(
                ProgressData(
                    tutorialCompleted = true, p1Completed = true, firstRecordViewed = true,
                    p2Completed = true, secondRecordViewed = true,
                ), runId, localOwnerId,
            )
            return disk
        }
        override suspend fun readCurrent() = disk
        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            writes++
            entered.complete(Unit)
            gate?.await()
            if (fail) throw IOException("Disk full")
            check(disk.revision == expectedRevision)
            disk = data
        }
    }

    private suspend fun ready(storage: Storage = Storage()): ProgressRepository =
        ProgressRepository(storage, dispatcher = Dispatchers.Unconfined).also {
            repositories += it
            assertTrue(it.loadInitialData() is InitializationState.Ready)
        }

    @After fun closeRepositories() = runBlocking { repositories.forEach { it.close() } }

    @Test fun introductionReadAndQueuedMessageAcknowledgementAreIndependentDurableEvents() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val id = repository.runProgress.value!!.currentFacts.runId
        repository.dispatch(id, p3)
        repository.dispatch(id, record)
        val display = MessageDisplayStateHolder(repository, id)
        display.confirm(null)
        assertEquals(ProgressActionStatus.Saved, display.status.value)
        assertTrue(storage.disk.currentFacts.introMessageRead)
        assertEquals(listOf(MessageId.THIRD_UNKNOWN_MESSAGE), storage.disk.currentFacts.wip.pendingMessages)
        display.confirm(MessageId.THIRD_UNKNOWN_MESSAGE)
        assertEquals(ProgressActionStatus.Saved, display.status.value)
        assertTrue(storage.disk.currentFacts.wip.pendingMessages.isEmpty())
        assertTrue(storage.disk.currentFacts.wip.progress.thirdRecordViewed)
    }

    @Test fun failedMessageReceiptKeepsDiskQueueAndSameReceiptRetryPersistsRemoval() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val id = repository.runProgress.value!!.currentFacts.runId
        repository.dispatch(id, p3)
        repository.dispatch(id, record)
        val display = MessageDisplayStateHolder(repository, id)
        storage.fail = true
        display.confirm(MessageId.THIRD_UNKNOWN_MESSAGE)
        assertTrue(display.status.value is ProgressActionStatus.Failed)
        assertEquals(listOf(MessageId.THIRD_UNKNOWN_MESSAGE), storage.disk.currentFacts.wip.pendingMessages)
        assertNull(savedProgressSnapshot(repository))
        storage.fail = false
        display.retry()
        assertEquals(ProgressActionStatus.Saved, display.status.value)
        assertTrue(storage.disk.currentFacts.wip.pendingMessages.isEmpty())
    }

    @Test fun differentMessageAndStaleScreenCannotConsumeCurrentQueue() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val id = repository.runProgress.value!!.currentFacts.runId
        repository.dispatch(id, p3)
        repository.dispatch(id, record)
        val display = MessageDisplayStateHolder(repository, id)
        display.confirm(MessageId.FIRST_UNKNOWN_MESSAGE)
        assertEquals(ProgressActionStatus.Idle, display.status.value)
        assertEquals(listOf(MessageId.THIRD_UNKNOWN_MESSAGE), storage.disk.currentFacts.wip.pendingMessages)
        repository.execute(RunCommand.Start("request", id, "new-run"))
        display.confirm(null)
        assertTrue(display.status.value is ProgressActionStatus.Failed)
        assertFalse(storage.disk.currentFacts.introMessageRead)
    }

    @Test fun puzzleAndRecordHaveSeparateDurableFactsAndOnlyRecordQueuesMessage() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val id = repository.runProgress.value!!.currentFacts.runId
        val puzzleAction = ProgressActionStateHolder(repository, id, p3)
        assertFalse(puzzleAction.isSaved())
        puzzleAction.submit()
        assertEquals(ProgressActionStatus.Saved, puzzleAction.status.value)
        assertTrue(storage.disk.currentFacts.wip.progress.p3Completed)
        assertFalse(storage.disk.currentFacts.wip.progress.thirdRecordViewed)
        assertTrue(storage.disk.currentFacts.wip.pendingMessages.isEmpty())

        val recordAction = ProgressActionStateHolder(repository, id, record)
        recordAction.submit()
        assertEquals(ProgressActionStatus.Saved, recordAction.status.value)
        assertTrue(storage.disk.currentFacts.wip.progress.thirdRecordViewed)
        assertEquals(listOf(MessageId.THIRD_UNKNOWN_MESSAGE), storage.disk.currentFacts.wip.pendingMessages)
        repository.acknowledgeMessage(id, MessageId.THIRD_UNKNOWN_MESSAGE)
        recordAction.submit()
        assertTrue(storage.disk.currentFacts.wip.pendingMessages.isEmpty())
    }

    @Test fun failedOptimisticWriteCannotUnlockContentAndSameEventRetryCommitsCandidate() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val id = repository.runProgress.value!!.currentFacts.runId
        val action = ProgressActionStateHolder(repository, id, p3)
        storage.fail = true
        action.submit()
        val candidate = repository.runProgress.value!!
        assertTrue(action.status.value is ProgressActionStatus.Failed)
        assertTrue(repository.snapshot.value.progress.p3Completed)
        assertFalse(storage.disk.currentFacts.wip.progress.p3Completed)
        assertFalse(action.isSaved())
        assertNull(savedProgressSnapshot(repository))
        storage.fail = false
        action.submit()
        assertEquals(ProgressActionStatus.Saved, action.status.value)
        assertSame(candidate, storage.disk)
        assertTrue(savedProgressSnapshot(repository)!!.progress.p3Completed)
    }

    @Test fun savedUnrelatedEventDoesNotConfirmRecordAndEarlyRecordIsRejected() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val action = ProgressActionStateHolder(repository, repository.runProgress.value!!.currentFacts.runId, record)
        assertEquals(SaveStatus.Saved, repository.saveStatus.value)
        assertFalse(action.isSaved())
        action.submit()
        assertTrue(action.status.value is ProgressActionStatus.Failed)
        assertEquals(0, storage.writes)
        assertFalse(storage.disk.currentFacts.wip.progress.thirdRecordViewed)
    }

    @Test fun oldScreenCannotSubmitOrDeliverSuccessAfterNewRunStarts() = runBlocking {
        val repository = ready()
        val id = repository.runProgress.value!!.currentFacts.runId
        val action = ProgressActionStateHolder(repository, id, p3)
        action.submit()
        assertTrue(action.isSaved())
        repository.execute(RunCommand.Start("request", id, "next-run"))
        assertFalse(action.isCurrentRun())
        assertFalse(action.isSaved())
        action.submit()
        assertTrue(action.status.value is ProgressActionStatus.Failed)
        assertFalse(repository.snapshot.value.progress.p3Completed)
    }

    @Test fun suspendedWriteBlocksDuplicateSubmitAndDurableSnapshotUntilCommit() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val id = repository.runProgress.value!!.currentFacts.runId
        val action = ProgressActionStateHolder(repository, id, p3)
        storage.gate = CompletableDeferred()
        val submit = async { action.submit() }
        storage.entered.await()
        assertEquals(ProgressActionStatus.Saving, action.status.value)
        action.submit()
        assertEquals(1, storage.writes)
        assertFalse(storage.disk.currentFacts.wip.progress.p3Completed)
        storage.gate!!.complete(Unit)
        submit.await()
        assertTrue(action.isSaved())
        assertTrue(savedProgressSnapshot(repository)!!.progress.p3Completed)
    }
}
