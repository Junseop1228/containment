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

    @Test fun laterDialoguesRequireTheirOwnPredecessorAndMilestones() {
        for (prior in listOf(false, true)) for (puzzle in listOf(false, true))
            for (record in listOf(false, true)) {
                val d3 = facts().copy(
                    wip = ProgressSnapshot(ProgressState(p2Completed = puzzle, secondRecordViewed = record)),
                    record = ChatChoiceRecord(if (prior) mapOf(DialogueId.D2 to ChoiceId.A) else emptyMap()),
                )
                val d4 = facts().copy(
                    wip = ProgressSnapshot(ProgressState(p3Completed = puzzle, thirdRecordViewed = record)),
                    record = ChatChoiceRecord(if (prior) mapOf(DialogueId.D3 to ChoiceId.B) else emptyMap()),
                )
                val expectedD3 = when {
                    !prior -> DialogueAccess.Locked(DialogueLockReason.D2_UNCONFIRMED)
                    !puzzle -> DialogueAccess.Locked(DialogueLockReason.P2_INCOMPLETE)
                    !record -> DialogueAccess.Locked(DialogueLockReason.SECOND_RECORD_UNCONFIRMED)
                    else -> DialogueAccess.Available
                }
                val expectedD4 = when {
                    !prior -> DialogueAccess.Locked(DialogueLockReason.D3_UNCONFIRMED)
                    !puzzle -> DialogueAccess.Locked(DialogueLockReason.P3_INCOMPLETE)
                    !record -> DialogueAccess.Locked(DialogueLockReason.THIRD_RECORD_UNCONFIRMED)
                    else -> DialogueAccess.Available
                }
                assertEquals(expectedD3, DialogueAccessRules.status(d3, DialogueId.D3))
                assertEquals(expectedD4, DialogueAccessRules.status(d4, DialogueId.D4))
            }
        assertEquals(DialogueAccess.Locked(DialogueLockReason.D4_UNCONFIRMED),
            DialogueAccessRules.status(facts(), DialogueId.D5))
        val d4Confirmed = facts().copy(record = ChatChoiceRecord(mapOf(DialogueId.D4 to ChoiceId.B)))
        assertEquals(DialogueAccess.Locked(DialogueLockReason.P4_INCOMPLETE), DialogueAccessRules.status(d4Confirmed, DialogueId.D5))
        val restoredVoice = d4Confirmed.copy(wip = ProgressSnapshot(ProgressState(p4Completed = true)))
        assertEquals(DialogueAccess.Locked(DialogueLockReason.P4_RESULT_UNCONFIRMED), DialogueAccessRules.status(restoredVoice, DialogueId.D5))
        assertEquals(DialogueAccess.Available, DialogueAccessRules.status(restoredVoice.copy(
            wip = ProgressSnapshot(ProgressState(p4Completed = true, p4ResultViewed = true))), DialogueId.D5))
    }

    @Test fun historicalChoicesStayConfirmedWithoutReapplyingNewLocks() {
        for (dialogue in listOf(DialogueId.D3, DialogueId.D4, DialogueId.D5)) {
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
            val laterLocks = mapOf(
                DialogueId.D3 to DialogueLockReason.P2_INCOMPLETE,
                DialogueId.D4 to DialogueLockReason.D3_UNCONFIRMED,
                DialogueId.D5 to DialogueLockReason.D4_UNCONFIRMED,
            )
            for ((dialogue, reason) in laterLocks) {
                assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED, reason),
                    repository.execute(RunCommand.Choose(id, dialogue, ChoiceId.A)))
            }
            assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
            assertTrue(repository.acknowledgeMessage(id, MessageId.FIRST_UNKNOWN_MESSAGE))
            assertTrue(repository.runProgress.value!!.currentFacts.introMessageRead)
            assertEquals(2, repository.runProgress.value!!.currentFacts.record.choices.size)
        } finally { repository.close() }
    }

    @Test fun finalEntryRequiresSavedRecordsAndAllChoicesInANewRun() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            val id = repository.runProgress.value!!.currentFacts.runId
            val confirmProgress = RunCommand.ConfirmCondition(id, VerifiedRunCondition.REQUIRED_PROGRESS)
            val selectFinal = RunCommand.SelectFinal(id, FinalChoice.RESET)
            val prerequisites = RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES)

            suspend fun apply(event: ProgressEvent) {
                assertEquals(ProgressEventResult.Applied, repository.dispatch(id, event))
                assertTrue(repository.isWipEventSaved(id, event))
            }

            suspend fun choose(dialogue: DialogueId) {
                assertTrue(repository.execute(RunCommand.Choose(id, dialogue, ChoiceId.C))
                    is RunCommandResult.Committed)
            }

            apply(ProgressEvent.TutorialCompleted)
            assertTrue(repository.execute(RunCommand.ConfirmIntroMessageRead(id)) is RunCommandResult.Committed)
            choose(DialogueId.D1)
            apply(ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
            apply(ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
            choose(DialogueId.D2)
            assertEquals(prerequisites, repository.execute(confirmProgress))
            assertEquals(prerequisites, repository.execute(selectFinal))

            apply(ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE))
            val d3 = RunCommand.Choose(id, DialogueId.D3, ChoiceId.C)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED,
                DialogueLockReason.SECOND_RECORD_UNCONFIRMED), repository.execute(d3))
            apply(ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD))
            choose(DialogueId.D3)
            apply(ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))
            val d4 = RunCommand.Choose(id, DialogueId.D4, ChoiceId.C)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED,
                DialogueLockReason.THIRD_RECORD_UNCONFIRMED), repository.execute(d4))
            assertEquals(prerequisites, repository.execute(confirmProgress))

            apply(ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD))
            choose(DialogueId.D4)
            assertEquals(FinalProgressAccess.Locked(emptyList(), listOf(DialogueId.D5)),
                FinalProgressRules.status(repository.runProgress.value!!))
            assertEquals(prerequisites, repository.execute(confirmProgress))
            assertEquals(prerequisites, repository.execute(selectFinal))

            assertTrue(repository.execute(ConfirmP4Completion(id)) is RunCommandResult.Committed)
            apply(ProgressEvent.P4ResultViewed)
            choose(DialogueId.D5)
            assertEquals(FinalProgressAccess.Available, FinalProgressRules.status(repository.runProgress.value!!))
            storage.fail = true
            assertTrue(repository.execute(confirmProgress) is RunCommandResult.SaveFailed)
            assertFalse(repository.runProgress.value!!.currentFacts.evidence.requiredProgressCompleted)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PENDING_SAVE),
                repository.execute(selectFinal))

            storage.fail = false
            assertTrue(repository.execute(confirmProgress) is RunCommandResult.Committed)
            assertTrue((repository.execute(confirmProgress) as RunCommandResult.Committed).duplicate)
            assertTrue(repository.execute(selectFinal) is RunCommandResult.Committed)
            assertFalse(repository.runProgress.value!!.currentFacts.evidence.finalOperationCompleted)
            assertTrue(repository.runProgress.value!!.completedRuns.isEmpty())
        } finally { repository.close() }
    }

    @Test fun historicalActiveRunCannotUseOldMarkerAndChoiceToSkipAMissingRecord() = runBlocking {
        val history = HistoricalRunFixtures.active()
        val facts = history.currentFacts.copy(
            wip = ProgressSnapshot(ProgressState(
                tutorialCompleted = true, p1Completed = true, firstRecordViewed = true,
                p2Completed = true, secondRecordViewed = true, p3Completed = true,
            )),
            evidence = RunEvidence(requiredProgressCompleted = true),
            finalChoice = FinalChoice.RESET,
        )
        val original = RunProgress(history.owner, CurrentRun.Active(facts))
        val storage = Storage().also { it.disk = original }
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            assertEquals(FinalProgressAccess.Locked(listOf(FinalProgressMilestone.THIRD_RECORD), emptyList()),
                FinalProgressRules.status(repository.runProgress.value!!))
            val prerequisites = RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES)
            assertEquals(prerequisites, repository.execute(
                RunCommand.ConfirmCondition(facts.runId, VerifiedRunCondition.REQUIRED_PROGRESS)))
            assertTrue((repository.execute(RunCommand.SelectFinal(facts.runId, FinalChoice.RESET))
                as RunCommandResult.Committed).duplicate)
            assertEquals(prerequisites, repository.execute(RunCommand.Complete(facts.runId, FinalChoice.RESET, 123)))
            assertSame(original, storage.disk)
            assertEquals(history.currentFacts.record.choices, repository.runProgress.value!!.currentFacts.record.choices)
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
            assertEquals(FinalProgressAccess.Completed, FinalProgressRules.status(completed.runProgress.value!!))
            val replay = completed.execute(RunCommand.Complete(terminal.runId, FinalChoice.RESET, 123))
                as RunCommandResult.Committed
            assertTrue(replay.duplicate)
            assertEquals(ending.ending, replay.progress.completedRuns.getValue(terminal.runId).ending)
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
