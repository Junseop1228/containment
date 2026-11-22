package com.example.containment.story

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class P2SaveConfirmationTest {
    private val puzzle = ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE)
    private val record = ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD)

    private class Storage : ProgressStorage {
        var disk: RunProgress? = null
        var fail = false
        var failRead = false
        var writeAttempts = 0
        var cancelBefore = false
        var cancelAfter = false
        var gate: CompletableDeferred<Unit>? = null
        var entered = CompletableDeferred<Unit>()
        override suspend fun loadOrMigrate(runId: String, localOwnerId: String) =
            disk ?: RunProgressMapping.fromV1(ProgressData(
                tutorialCompleted = true, p1Completed = true, firstRecordViewed = true,
            ), runId, localOwnerId).also { disk = it }
        override suspend fun readCurrent(): RunProgress {
            if (failRead) throw IOException("Read failed")
            return checkNotNull(disk)
        }

        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            writeAttempts++
            entered.complete(Unit)
            gate?.await()
            if (cancelBefore) {
                cancelBefore = false
                throw CancellationException("Before commit")
            }
            if (fail) throw IOException("Write failed")
            check(disk!!.revision == expectedRevision)
            disk = data
            if (cancelAfter) {
                cancelAfter = false
                throw CancellationException("After commit")
            }
        }
    }

    @Test fun previousSavedIsNotProofOfThisEventAndFailedWipNeedsRetry() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        try {
            assertFalse(repository.isWipEventSaved("unknown", puzzle))
            repository.loadInitialData()
            val id = repository.runProgress.value!!.currentFacts.runId
            assertEquals(SaveStatus.Saved, repository.saveStatus.value)
            assertFalse(repository.isWipEventSaved(id, puzzle))
            storage.fail = true
            assertEquals(ProgressEventResult.Applied, repository.dispatch(id, puzzle))
            assertTrue(repository.snapshot.value.progress.p2Completed)
            assertFalse(repository.isWipEventSaved(id, puzzle))
            storage.fail = false
            assertTrue(repository.retryLastSave())
            assertTrue(repository.isWipEventSaved(id, puzzle))
            assertFalse(repository.isWipEventSaved(id, record))
            repository.dispatch(id, record)
            assertTrue(repository.isWipEventSaved(id, record))
            assertEquals(listOf(MessageId.SECOND_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
            val revision = repository.runProgress.value!!.revision
            repository.dispatch(id, record)
            assertTrue(repository.isWipEventSaved(id, record))
            assertEquals(revision, repository.runProgress.value!!.revision)
            repository.execute(RunCommand.Start("next", id, "new"))
            assertFalse(repository.isWipEventSaved(id, record))
            assertFalse(repository.isWipEventSaved("new", record))
        } finally { repository.close() }
    }

    @Test fun checkWaitsForOwnSerializedWriteRatherThanCombiningOldFlows() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            val id = repository.runProgress.value!!.currentFacts.runId
            storage.gate = CompletableDeferred()
            val dispatch = async { repository.dispatch(id, puzzle) }
            storage.entered.await()
            val check = async(start = CoroutineStart.UNDISPATCHED) {
                repository.isWipEventSaved(id, puzzle)
            }
            assertFalse(check.isCompleted)
            storage.gate!!.complete(Unit)
            assertEquals(ProgressEventResult.Applied, dispatch.await())
            assertTrue(check.await())
        } finally {
            storage.gate?.complete(Unit)
            repository.close()
        }
    }

    @Test fun uncertainWriteIsReconciledAndReentryChecksRestoredFacts() = runBlocking {
        for (committed in listOf(false, true)) {
            val storage = Storage()
            val repository = ProgressRepository(storage)
            var id = ""
            try {
                repository.loadInitialData()
                id = repository.runProgress.value!!.currentFacts.runId
                storage.cancelBefore = !committed
                storage.cancelAfter = committed
                try { repository.dispatch(id, puzzle); fail("Cancellation must propagate") }
                catch (_: CancellationException) { }
                assertEquals(committed, repository.isWipEventSaved(id, puzzle))
                if (!committed) {
                    assertTrue(repository.retryLastSave())
                    assertTrue(repository.isWipEventSaved(id, puzzle))
                }
            } finally { repository.close() }
            val reentered = ProgressRepository(storage)
            try {
                reentered.loadInitialData()
                assertTrue(reentered.isWipEventSaved(id, puzzle))
                assertFalse(reentered.isWipEventSaved(id, record))
            } finally { reentered.close() }
        }
    }

    @Test fun failedReconciliationReadDoesNotConfirmOrRetryTheRecordWrite() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            val id = repository.runProgress.value!!.currentFacts.runId
            assertEquals(ProgressEventResult.Applied, repository.dispatch(id, puzzle))
            storage.cancelAfter = true
            try {
                repository.dispatch(id, record)
                fail("Cancellation must propagate")
            } catch (_: CancellationException) {
                // Storage committed the record candidate before reporting cancellation.
            }
            val pending = checkNotNull(repository.pendingSave.value)
            val disk = checkNotNull(storage.disk)
            val writes = storage.writeAttempts
            val messages = listOf(MessageId.SECOND_UNKNOWN_MESSAGE)
            assertTrue(disk.currentFacts.wip.progress.secondRecordViewed)
            assertEquals(messages, disk.currentFacts.wip.pendingMessages)

            storage.failRead = true
            assertFalse(repository.isWipEventSaved(id, record))
            assertTrue(repository.saveStatus.value is SaveStatus.SaveFailed)
            assertEquals(pending, repository.pendingSave.value)
            assertEquals(messages, repository.snapshot.value.pendingMessages)
            assertEquals(writes, storage.writeAttempts)

            storage.failRead = false
            assertTrue(repository.isWipEventSaved(id, record))
            assertNull(repository.pendingSave.value)
            assertEquals(SaveStatus.Saved, repository.saveStatus.value)
            assertEquals(messages, repository.snapshot.value.pendingMessages)
            assertEquals(disk.revision, repository.runProgress.value!!.revision)
            assertEquals(writes, storage.writeAttempts)
        } finally {
            repository.close()
        }
    }

    @Test fun completedRunCannotBeUsedToAdvanceAnOldPuzzleScreen() = runBlocking {
        val original = HistoricalRunFixtures.active()
        val facts = original.currentFacts.copy(
            wip = ProgressSnapshot(ProgressState(true, true, true, true, true)),
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
            finalChoice = FinalChoice.RESET,
        )
        val ending = EndingRules.evaluate(facts.endingInput()) as EndingResult.Determined
        val storage = Storage().also { it.disk = RunProgress(original.owner,
            CurrentRun.Completed(facts.runId), mapOf(facts.runId to
                CompletedRun(facts, ending.score, ending.ending, 1))) }
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            assertFalse(repository.isWipEventSaved(facts.runId, puzzle))
            assertFalse(repository.isWipEventSaved(facts.runId, record))
        } finally { repository.close() }
    }
}
