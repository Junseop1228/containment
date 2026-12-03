package com.example.containment.story

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

internal suspend fun ProgressRepository.playThroughRequiredRecordsAndChoices(
    runId: String,
    choices: List<ChoiceId> = List(DialogueId.entries.size) { ChoiceId.A },
    stopBeforeP4: Boolean = false,
) {
    require(choices.size == DialogueId.entries.size)
    suspend fun choose(dialogue: DialogueId) {
        assertTrue(execute(RunCommand.Choose(runId, dialogue, choices[dialogue.ordinal]))
            is RunCommandResult.Committed)
    }

    assertEquals(ProgressEventResult.Applied, dispatch(runId, ProgressEvent.TutorialCompleted))
    assertTrue(execute(RunCommand.ConfirmIntroMessageRead(runId)) is RunCommandResult.Committed)
    choose(DialogueId.D1)

    val phases = listOf(
        Triple(PuzzleId.P1_TILT, RecordId.FIRST_WORKSHOP_RECORD, DialogueId.D2),
        Triple(PuzzleId.P2_MORSE, RecordId.SECOND_WORKSHOP_RECORD, DialogueId.D3),
        Triple(PuzzleId.P3_DARKROOM, RecordId.THIRD_WORKSHOP_RECORD, DialogueId.D4),
    )
    for ((puzzle, record, dialogue) in phases) {
        assertEquals(ProgressEventResult.Applied, dispatch(runId, ProgressEvent.PuzzleSucceeded(puzzle)))
        assertEquals(ProgressEventResult.Applied, dispatch(runId, ProgressEvent.RecordViewed(record)))
        choose(dialogue)
    }
    if (!stopBeforeP4) {
        assertTrue(execute(ConfirmP4Completion(runId)) is RunCommandResult.Committed)
        assertEquals(ProgressEventResult.Applied, dispatch(runId, ProgressEvent.P4ResultViewed))
        choose(DialogueId.D5)
    }
}

class RunIntegrationTest {
    private class Storage : ProgressStorage {
        var disk: RunProgress? = null
        var fail = false
        var cancelAfterWrite = false
        var gate: CompletableDeferred<Unit>? = null
        var entered = CompletableDeferred<Unit>()
        override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress {
            if (fail) throw IOException("migration")
            return disk ?: RunProgressMapping.fromV1(ProgressData(), runId, localOwnerId).also { disk = it }
        }
        override suspend fun readCurrent() = checkNotNull(disk)
        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            entered.complete(Unit)
            gate?.await()
            if (fail) throw IOException("disk")
            check(disk!!.revision == expectedRevision)
            disk = data
            if (cancelAfterWrite) {
                cancelAfterWrite = false
                throw CancellationException("unknown outcome")
            }
        }
    }

    private suspend fun ready(storage: Storage, allowD1: Boolean = true): ProgressRepository {
        val repository = ProgressRepository(storage)
        assertTrue(repository.loadInitialData() is InitializationState.Ready)
        if (allowD1) {
            repository.dispatch(repository.id(), ProgressEvent.TutorialCompleted)
            repository.execute(RunCommand.ConfirmIntroMessageRead(repository.id()))
        }
        return repository
    }

    private fun ProgressRepository.id() = runProgress.value!!.currentFacts.runId
    private fun choose(id: String) = RunCommand.Choose(id, DialogueId.entries.first(), ChoiceId.A)

    @Test fun migrationFailureDoesNotPublishReadyAndCanRetry() = runBlocking {
        val storage = Storage().also { it.fail = true }
        val repository = ProgressRepository(storage)
        try {
            assertTrue(repository.loadInitialData() is InitializationState.Error)
            assertNull(repository.runProgress.value)
            assertEquals(ProgressResetResult.NotInitialized, repository.resetNewGame())
            storage.fail = false
            assertTrue(repository.loadInitialData() is InitializationState.Ready)
        } finally { repository.close() }
    }

    @Test fun conditionAndSpecialFailuresPreserveConfirmedFacts() = runBlocking {
        // Special prerequisites are exercised from a valid historical full choice record.
        val storage = Storage().also { it.disk = HistoricalRunFixtures.active() }
        val repository = ready(storage)
        try {
            val id = repository.id()
            val condition = RunCommand.ConfirmCondition(id, VerifiedRunCondition.LOCATION_TASK)
            storage.fail = true
            assertTrue(repository.execute(condition) is RunCommandResult.SaveFailed)
            assertFalse(repository.runProgress.value!!.currentFacts.evidence.locationTaskCompleted)
            storage.fail = false
            assertTrue(repository.execute(condition) is RunCommandResult.Committed)
            assertTrue((repository.execute(condition) as RunCommandResult.Committed).duplicate)
            DialogueId.entries.forEach { repository.execute(RunCommand.Choose(id, it, ChoiceId.A)) }
            val special = RunCommand.Special(id, SpecialChoice.AGREE_MUTUAL_TERMS)
            storage.fail = true
            assertTrue(repository.execute(special) is RunCommandResult.SaveFailed)
            assertTrue(repository.runProgress.value!!.currentFacts.record.specialChoices.isEmpty())
            storage.fail = false
            assertTrue(repository.execute(special) is RunCommandResult.Committed)
            assertTrue((repository.execute(special) as RunCommandResult.Committed).duplicate)
        } finally { repository.close() }
    }

    @Test fun failedChoiceBlocksOtherCommandsAndRetriesSameCandidate() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        try {
            val command = choose(repository.id())
            storage.fail = true
            assertTrue(repository.execute(command) is RunCommandResult.SaveFailed)
            assertTrue(repository.runProgress.value!!.currentFacts.record.choices.isEmpty())
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PENDING_SAVE),
                repository.execute(RunCommand.SelectFinal(repository.id(), FinalChoice.RESET)))
            val revision = repository.pendingSave.value!!.targetRevision
            storage.fail = false
            assertTrue(repository.execute(command) is RunCommandResult.Committed)
            assertEquals(revision, repository.runProgress.value!!.revision)
            assertTrue((repository.execute(command) as RunCommandResult.Committed).duplicate)
        } finally { repository.close() }
    }

    @Test fun duplicateWipRetriesAndNewCommandFlushesUnsavedWip() = runBlocking {
        val storage = Storage()
        val repository = ready(storage, allowD1 = false)
        try {
            val id = repository.id()
            storage.fail = true
            assertEquals(ProgressEventResult.Applied, repository.dispatch(id, ProgressEvent.TutorialCompleted))
            assertTrue(repository.snapshot.value.progress.tutorialCompleted)
            assertTrue(repository.execute(choose(id)) is RunCommandResult.SaveFailed)
            assertTrue(repository.runProgress.value!!.currentFacts.record.choices.isEmpty())
            storage.fail = false
            assertEquals(ProgressEventResult.IgnoredDuplicate, repository.dispatch(id, ProgressEvent.TutorialCompleted))
            assertNull(repository.pendingSave.value)
            assertTrue(storage.disk!!.currentFacts.wip.progress.tutorialCompleted)
        } finally { repository.close() }
    }

    @Test fun completionIsAtomicRetryStableAndTerminal() = runBlocking {
        val storage = Storage()
        val repository = ready(storage, allowD1 = false)
        try {
            val id = repository.id()
            repository.playThroughRequiredRecordsAndChoices(id)
            assertFalse(repository.runProgress.value!!.currentFacts.evidence.requiredProgressCompleted)
            assertTrue(repository.execute(RunCommand.SelectFinal(id, FinalChoice.RESET)) is RunCommandResult.Committed)
            val complete = RunCommand.Complete(id, FinalChoice.RESET, 1234)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES), repository.execute(complete))
            assertTrue(repository.execute(RunCommand.ConfirmCondition(id, VerifiedRunCondition.REQUIRED_PROGRESS))
                is RunCommandResult.Committed)
            storage.fail = true
            assertTrue(repository.execute(complete) is RunCommandResult.SaveFailed)
            assertTrue(repository.runProgress.value!!.current is CurrentRun.Active)
            assertTrue(repository.runProgress.value!!.completedRuns.isEmpty())
            storage.fail = false
            assertTrue(repository.execute(complete) is RunCommandResult.Committed)
            assertEquals(1234L, repository.runProgress.value!!.completedRuns.getValue(id).completedAtMillis)
            assertTrue((repository.execute(complete) as RunCommandResult.Committed).duplicate)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.CONFLICT),
                repository.execute(complete.copy(completedAtMillis = 9999)))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.COMPLETED), repository.execute(choose(id)))
            val ending = repository.runProgress.value!!.completedRuns.getValue(id).ending
            assertTrue(repository.execute(RunCommand.Start("next", id, "next-run")) is RunCommandResult.Committed)
            assertTrue(ending in repository.runProgress.value!!.currentFacts.runStartHistory.discoveredEndings)
            assertFalse(repository.runProgress.value!!.currentFacts.evidence.weatherClue)
            assertEquals(1, repository.runProgress.value!!.completedRuns.size)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN),
                repository.execute(complete))
        } finally { repository.close() }
    }

    @Test fun newRunFailureReceiptRestorationAndOldRequestAreSafe() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        val id = repository.id()
        val start = RunCommand.Start("request", id, "new-run")
        try {
            repository.dispatch(id, ProgressEvent.TutorialCompleted)
            storage.fail = true
            assertTrue(repository.execute(start) is RunCommandResult.SaveFailed)
            assertEquals(id, repository.id())
            storage.fail = false
            assertTrue(repository.execute(start) is RunCommandResult.Committed)
            assertEquals(ProgressSnapshot().progress, repository.snapshot.value.progress)
            assertTrue(repository.runProgress.value!!.completedRuns.isEmpty())
        } finally { repository.close() }
        val restored = ready(storage)
        try {
            assertTrue((restored.execute(start) as RunCommandResult.Committed).duplicate)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN), restored.execute(choose(id)))
            restored.execute(RunCommand.Start("request2", "new-run", "third"))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN), restored.execute(start))
            assertEquals("third", restored.id())
        } finally { restored.close() }
    }

    @Test fun cancellationWithUnknownOutcomeReconcilesBeforeNextMutation() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        try {
            storage.cancelAfterWrite = true
            try {
                repository.execute(choose(repository.id()))
                fail("Cancellation must propagate")
            } catch (_: CancellationException) { }
            assertEquals(SaveStatus.ReconciliationRequired, repository.saveStatus.value)
            assertTrue(repository.retryLastSave())
            assertNull(repository.pendingSave.value)
            assertEquals(storage.disk!!.revision, repository.runProgress.value!!.revision)
            assertTrue(repository.runProgress.value!!.currentFacts.record.choices.isNotEmpty())
        } finally { repository.close() }
    }

    @Test fun callerCancellationDoesNotCancelWorkerAndConcurrentRequestsStayOrdered() = runBlocking {
        val storage = Storage()
        val repository = ready(storage)
        try {
            storage.entered = CompletableDeferred()
            storage.gate = CompletableDeferred()
            val id = repository.id()
            val caller = async { repository.execute(choose(id)) }
            storage.entered.await()
            caller.cancelAndJoin()
            val next = async { repository.execute(RunCommand.ConfirmCondition(id, VerifiedRunCondition.LOCATION_TASK)) }
            storage.gate!!.complete(Unit)
            assertTrue(next.await() is RunCommandResult.Committed)
            assertEquals(4L, repository.runProgress.value!!.revision)
            assertTrue(repository.runProgress.value!!.currentFacts.record.choices.isNotEmpty())
            assertTrue(repository.runProgress.value!!.currentFacts.evidence.locationTaskCompleted)
        } finally { repository.close() }
    }
}
