package com.example.containment.story

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DialogueAccessTest {
    private class Storage : ProgressStorage {
        var disk: RunProgress? = null
        var fail = false
        var cancelAfterCommit = false
        override suspend fun loadOrMigrate(runId: String, localOwnerId: String) =
            disk ?: RunProgressMapping.fromV1(ProgressData(), runId, localOwnerId).also { disk = it }
        override suspend fun readCurrent() = checkNotNull(disk)
        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            if (fail) throw IOException("Injected write failure")
            check(disk!!.revision == expectedRevision)
            disk = data
            if (cancelAfterCommit) {
                cancelAfterCommit = false
                throw CancellationException("Uncertain write result")
            }
        }
    }

    private fun facts(tutorial: Boolean = true, intro: Boolean = true) = RunFacts(
        "run", wip = ProgressSnapshot(ProgressState(tutorialCompleted = tutorial)),
        introMessageRead = intro,
    )

    @Test fun d1RequiresBothFactsAndDoesNotChangeP1Access() {
        for (tutorial in listOf(false, true)) for (intro in listOf(false, true)) {
            val facts = facts(tutorial, intro)
            val access = DialogueAccessRules.status(facts, DialogueId.D1)
            assertEquals(tutorial && intro, access == DialogueAccess.Available)
            assertEquals(tutorial, WipAccessRules.canAccessPuzzle(facts.wip.progress, PuzzleId.P1_TILT))
        }
    }

    @Test fun d2RequiresEachOfD1P1AndRecord() {
        for (d1 in listOf(false, true)) for (p1 in listOf(false, true))
            for (record in listOf(false, true)) {
                // Pure-rule combinations also verify missing facts in defensive input.
                val facts = facts().copy(
                    wip = ProgressSnapshot(ProgressState(true, p1, record)),
                    record = ChatChoiceRecord(if (d1) mapOf(DialogueId.D1 to ChoiceId.A) else emptyMap()),
                )
                assertEquals(d1 && p1 && record,
                    DialogueAccessRules.status(facts, DialogueId.D2) == DialogueAccess.Available)
            }
    }

    @Test fun unassignedDialogueIsLockedButHistoricalChoicesStayConfirmed() {
        for (dialogue in listOf(DialogueId.D3, DialogueId.D4, DialogueId.D5)) {
            assertEquals(DialogueAccess.Locked(DialogueLockReason.CONTENT_UNASSIGNED),
                DialogueAccessRules.status(facts(), dialogue))
            val historical = facts(false, false).copy(record = ChatChoiceRecord(mapOf(dialogue to ChoiceId.C)))
            assertEquals(DialogueAccess.Confirmed(ChoiceId.C), DialogueAccessRules.status(historical, dialogue))
        }
    }

    @Test fun directChooseCannotBypassLocksAndDuplicatesRemainStable() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        try {
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED),
                repository.execute(RunCommand.ConfirmIntroMessageRead("unknown")))
            repository.loadInitialData()
            val id = repository.runProgress.value!!.currentFacts.runId
            val d1 = RunCommand.Choose(id, DialogueId.D1, ChoiceId.A)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED,
                DialogueLockReason.TUTORIAL_INCOMPLETE), repository.execute(d1))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES),
                repository.execute(RunCommand.ConfirmIntroMessageRead(id)))
            repository.dispatch(id, ProgressEvent.TutorialCompleted)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED,
                DialogueLockReason.INTRO_MESSAGE_UNCONFIRMED), repository.execute(d1))
            repository.execute(RunCommand.ConfirmIntroMessageRead(id))
            assertTrue(repository.execute(d1) is RunCommandResult.Committed)
            assertTrue((repository.execute(d1) as RunCommandResult.Committed).duplicate)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.CONFLICT),
                repository.execute(d1.copy(choice = ChoiceId.B)))
            val d2 = RunCommand.Choose(id, DialogueId.D2, ChoiceId.B)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED,
                DialogueLockReason.P1_INCOMPLETE), repository.execute(d2))
            repository.dispatch(id, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED,
                DialogueLockReason.FIRST_RECORD_UNCONFIRMED), repository.execute(d2))
            repository.dispatch(id, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
            assertTrue(repository.execute(d2) is RunCommandResult.Committed)
            for (dialogue in listOf(DialogueId.D3, DialogueId.D4, DialogueId.D5)) {
                assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED,
                    DialogueLockReason.CONTENT_UNASSIGNED),
                    repository.execute(RunCommand.Choose(id, dialogue, ChoiceId.A)))
            }
            assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
            assertTrue(repository.acknowledgeMessage(id, MessageId.FIRST_UNKNOWN_MESSAGE))
            assertTrue(repository.runProgress.value!!.currentFacts.introMessageRead)
            assertEquals(2, repository.runProgress.value!!.currentFacts.record.choices.size)
        } finally { repository.close() }
    }

    @Test fun introFailureBlocksOtherRequestsRetriesRestoresAndResets() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        var oldId = ""
        try {
            repository.loadInitialData()
            oldId = repository.runProgress.value!!.currentFacts.runId
            repository.dispatch(oldId, ProgressEvent.TutorialCompleted)
            repository.dispatch(oldId, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
            repository.dispatch(oldId, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
            val command = RunCommand.ConfirmIntroMessageRead(oldId)
            storage.fail = true
            assertTrue(repository.execute(command) is RunCommandResult.SaveFailed)
            assertFalse(repository.runProgress.value!!.currentFacts.introMessageRead)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PENDING_SAVE),
                repository.execute(RunCommand.Choose(oldId, DialogueId.D1, ChoiceId.A)))
            storage.fail = false
            assertTrue(repository.execute(command) is RunCommandResult.Committed)
            assertTrue((repository.execute(command) as RunCommandResult.Committed).duplicate)
            assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
        } finally { repository.close() }
        val restored = ProgressRepository(storage)
        try {
            restored.loadInitialData()
            assertTrue(restored.runProgress.value!!.currentFacts.introMessageRead)
            restored.execute(RunCommand.Start("new-request", oldId, "new-run"))
            assertFalse(restored.runProgress.value!!.currentFacts.introMessageRead)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN),
                restored.execute(RunCommand.ConfirmIntroMessageRead(oldId)))
        } finally { restored.close() }
    }

    @Test fun historicalMissingPredecessorsAreNotCreatedAndCompletedRunRejectsIntro() = runBlocking {
        val history = HistoricalRunFixtures.active()
        val facts = history.currentFacts.copy(
            record = ChatChoiceRecord(mapOf(DialogueId.D4 to ChoiceId.C)),
        )
        val storage = Storage().also { it.disk = RunProgress(history.owner, CurrentRun.Active(facts)) }
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            assertEquals(DialogueAccess.Confirmed(ChoiceId.C),
                DialogueAccessRules.status(repository.runProgress.value!!, DialogueId.D4))
            assertTrue((repository.execute(RunCommand.Choose(facts.runId, DialogueId.D4, ChoiceId.C))
                as RunCommandResult.Committed).duplicate)
            assertEquals(mapOf(DialogueId.D4 to ChoiceId.C), repository.runProgress.value!!.currentFacts.record.choices)
            assertFalse(repository.runProgress.value!!.currentFacts.introMessageRead)
        } finally { repository.close() }
        val terminal = history.currentFacts.copy(finalChoice = FinalChoice.RESET,
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true))
        val ending = EndingRules.evaluate(terminal.endingInput()) as EndingResult.Determined
        storage.disk = RunProgress(history.owner, CurrentRun.Completed(terminal.runId), mapOf(
            terminal.runId to CompletedRun(terminal, ending.score, ending.ending, 123),
        ))
        val completed = ProgressRepository(storage)
        try {
            completed.loadInitialData()
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.COMPLETED),
                completed.execute(RunCommand.ConfirmIntroMessageRead(terminal.runId)))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.COMPLETED),
                completed.execute(RunCommand.Choose(terminal.runId, DialogueId.D1, ChoiceId.A)))
        } finally { completed.close() }
    }

    @Test fun introCancellationPropagatesAndReconcilesCommittedResult() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            val id = repository.runProgress.value!!.currentFacts.runId
            repository.dispatch(id, ProgressEvent.TutorialCompleted)
            storage.cancelAfterCommit = true
            try { repository.execute(RunCommand.ConfirmIntroMessageRead(id)); fail("Must propagate") }
            catch (_: CancellationException) { }
            assertEquals(SaveStatus.ReconciliationRequired, repository.saveStatus.value)
            assertTrue(repository.retryLastSave())
            assertTrue(repository.runProgress.value!!.currentFacts.introMessageRead)
            assertNull(repository.pendingSave.value)
        } finally { repository.close() }
    }
}
