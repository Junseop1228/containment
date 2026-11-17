package com.example.containment.story

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class P2ProgressTest {
    private val puzzle = ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE)
    private val record = ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD)
    private val message = MessageId.SECOND_UNKNOWN_MESSAGE

    private class Storage : ProgressStorage {
        var disk: RunProgress? = null
        var fail = false
        override suspend fun loadOrMigrate(runId: String, localOwnerId: String) =
            disk ?: RunProgressMapping.fromV1(ProgressData(), runId, localOwnerId).also { disk = it }
        override suspend fun readCurrent() = checkNotNull(disk)
        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            if (fail) throw IOException("Injected P2 failure")
            check(disk!!.revision == expectedRevision)
            disk = data
        }
    }

    private suspend fun ready(repository: ProgressRepository): String {
        repository.loadInitialData()
        val id = repository.runProgress.value!!.currentFacts.runId
        repository.dispatch(id, ProgressEvent.TutorialCompleted)
        repository.dispatch(id, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
        repository.dispatch(id, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
        repository.acknowledgeMessage(id, MessageId.FIRST_UNKNOWN_MESSAGE)
        return id
    }

    @Test fun accessAndStoreRequireEveryPrerequisite() {
        for (tutorial in listOf(false, true)) for (p1 in listOf(false, true))
            for (first in listOf(false, true)) {
                val state = ProgressState(tutorial, p1, first)
                assertEquals(tutorial && p1 && first, WipAccessRules.canAccessPuzzle(state, PuzzleId.P2_MORSE))
                val store = ProgressStore(ProgressSnapshot(state))
                val result = store.dispatch(puzzle)
                assertEquals(tutorial && p1 && first, result is ProgressEventResult.Applied)
            }
        val store = ProgressStore(ProgressSnapshot(ProgressState(true, true, true)))
        assertEquals(ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.P2_COMPLETED),
            store.dispatch(record))
        assertFalse(WipAccessRules.canAccessRecord(store.state.value.progress, RecordId.SECOND_WORKSHOP_RECORD))
        assertEquals(ProgressEventResult.Applied, store.dispatch(puzzle))
        assertTrue(WipAccessRules.canAccessRecord(store.state.value.progress, RecordId.SECOND_WORKSHOP_RECORD))
        assertFalse(store.state.value.progress.secondRecordViewed)
        assertTrue(store.state.value.pendingMessages.isEmpty())
        assertFalse(WipAccessRules.canAccessMessage(store.state.value.progress, message))
        assertEquals(ProgressEventResult.Applied, store.dispatch(record))
        assertEquals(listOf(message), store.state.value.pendingMessages)
        assertTrue(WipAccessRules.canAccessMessage(store.state.value.progress, message))
        assertEquals(ProgressEventResult.IgnoredDuplicate, store.dispatch(record))
        assertEquals(ProgressEventResult.IgnoredDuplicate, store.dispatch(puzzle))
        assertTrue(store.acknowledgeMessage(message))
        assertEquals(ProgressEventResult.IgnoredDuplicate, store.dispatch(record))
        assertTrue(store.state.value.pendingMessages.isEmpty())
    }

    @Test fun failedP2AndRecordWritesRetainWipCandidateAndRetryOnlyOnce() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)
        try {
            val id = ready(repository)
            for (event in listOf(puzzle, record)) {
                val diskBefore = storage.disk!!
                storage.fail = true
                assertEquals(ProgressEventResult.Applied, repository.dispatch(id, event))
                assertTrue(repository.saveStatus.value is SaveStatus.SaveFailed)
                assertSame(diskBefore, storage.disk)
                assertNotNull(repository.pendingSave.value)
                assertEquals(ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.PENDING_SAVE),
                    repository.dispatch(id, ProgressEvent.TutorialCompleted))
                storage.fail = false
                assertEquals(ProgressEventResult.IgnoredDuplicate, repository.dispatch(id, event))
                assertNull(repository.pendingSave.value)
                assertEquals(SaveStatus.Saved, repository.saveStatus.value)
                assertEquals(diskBefore.revision + 1, storage.disk!!.revision)
            }
            assertEquals(listOf(message), repository.snapshot.value.pendingMessages)
            assertTrue(repository.runProgress.value!!.currentFacts.record.choices.isEmpty())
            assertFalse(repository.runProgress.value!!.currentFacts.introMessageRead)
            assertEquals(ProgressResetResult.Success, repository.resetNewGame())
            assertFalse(repository.snapshot.value.progress.p2Completed)
            assertFalse(repository.snapshot.value.progress.secondRecordViewed)
            assertTrue(repository.snapshot.value.pendingMessages.isEmpty())
            assertEquals(ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.WRONG_RUN),
                repository.dispatch(id, record))
        } finally { repository.close() }
    }

    @Test fun completedHistoryRemainsImmutableAndNewRunResetsOnlyCurrentP2Facts() = runBlocking {
        val historical = HistoricalRunFixtures.active()
        val facts = historical.currentFacts.copy(
            wip = ProgressSnapshot(ProgressState(true, true, true, true, true)),
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
            finalChoice = FinalChoice.RESET,
        )
        val result = EndingRules.evaluate(facts.endingInput()) as EndingResult.Determined
        val archived = CompletedRun(facts, result.score, result.ending, 99)
        val storage = Storage().also {
            it.disk = RunProgress(historical.owner, CurrentRun.Completed(facts.runId), mapOf(facts.runId to archived))
        }
        val repository = ProgressRepository(storage)
        try {
            repository.loadInitialData()
            for (event in listOf(puzzle, record)) {
                assertEquals(ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.RUN_COMPLETED),
                    repository.dispatch(facts.runId, event))
            }
            assertTrue(repository.execute(RunCommand.Start("new", facts.runId, "next")) is RunCommandResult.Committed)
            assertEquals(ProgressState(), repository.snapshot.value.progress)
            assertSame(archived, repository.runProgress.value!!.completedRuns.getValue(facts.runId))
        } finally { repository.close() }
    }

    @Test fun mappingAndCodecPreserveP2QueueAndRejectContradictions() {
        val data = RunProgressData(localOwnerId = "owner", activeRun = StoredRunFacts(
            "run", tutorialCompleted = true, p1Completed = true, firstRecordViewed = true,
            p2Completed = true, secondRecordViewed = true,
            pendingMessages = listOf(message.name), introMessageRead = true,
            choices = listOf(StoredChatChoice("D1", "B")),
        ), revision = 7, lastStart = RunStartReceipt("request", "previous", "run"))
        val restored = RunProgressCodec.decode(RunProgressCodec.encode(RunProgressMapping.restore(data)))
        assertEquals(data, RunProgressMapping.store(restored))
        val active = data.activeRun!!
        for (bad in listOf(
            active.copy(firstRecordViewed = false),
            active.copy(p2Completed = false),
            active.copy(secondRecordViewed = false),
        )) assertThrows(InvalidRunDataException::class.java) {
            RunProgressMapping.restore(data.copy(activeRun = bad))
        }
        for (version in 2..4) assertThrows(InvalidRunDataException::class.java) {
            RunProgressMapping.restore(data.copy(schemaVersion = version))
        }
    }
}
