package com.example.containment.story

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RunStorageIntegrationTest {
    @get:Rule val folder = TemporaryFolder()

    private suspend fun withStore(
        file: File,
        block: suspend (androidx.datastore.core.DataStore<Preferences>, DataStoreProgressStorage) -> Unit,
    ) {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file },
        )
        try { block(store, DataStoreProgressStorage(store)) }
        finally { job.cancelAndJoin() }
    }

    @Test fun selectionsCompletionAndStartReceiptRestoreFromTheSameFile() = runBlocking {
        val file = folder.newFile("full-run.preferences_pb")
        var completedId = ""
        val next = RunCommand.Start("stable-request", "placeholder", "next-run")
        var start = next
        var expected: ByteArray? = null
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                assertTrue(repository.loadInitialData() is InitializationState.Ready)
                completedId = repository.runProgress.value!!.currentFacts.runId
                repository.playThroughRequiredRecordsAndChoices(completedId)
                assertTrue(repository.execute(RunCommand.ConfirmCondition(completedId, VerifiedRunCondition.REQUIRED_PROGRESS))
                    is RunCommandResult.Committed)
                assertTrue(repository.execute(RunCommand.SelectFinal(completedId, FinalChoice.RESET))
                    is RunCommandResult.Committed)
                assertTrue(repository.execute(RunCommand.Complete(completedId, FinalChoice.RESET, 42))
                    is RunCommandResult.Committed)
                start = next.copy(expectedRunId = completedId)
                assertTrue(repository.execute(start) is RunCommandResult.Committed)
                expected = RunProgressCodec.encode(repository.runProgress.value!!)
            } finally { repository.close() }
        }
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                assertArrayEquals(expected, RunProgressCodec.encode(repository.runProgress.value!!))
                val archived = repository.runProgress.value!!.completedRuns.getValue(completedId)
                assertEquals(DialogueId.entries.size, archived.facts.record.choices.size)
                assertEquals(42L, archived.completedAtMillis)
                assertTrue(repository.snapshot.value.pendingMessages.isEmpty())
                assertTrue((repository.execute(start) as RunCommandResult.Committed).duplicate)
            } finally { repository.close() }
        }
    }

    @Test fun introReadAndChoiceRestoreWithoutConsumingPostP1Queue() = runBlocking {
        val file = folder.newFile("intro.preferences_pb")
        var runId = ""
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                runId = repository.runProgress.value!!.currentFacts.runId
                repository.dispatch(runId, ProgressEvent.TutorialCompleted)
                repository.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
                repository.dispatch(runId, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
                assertTrue(repository.execute(RunCommand.ConfirmIntroMessageRead(runId)) is RunCommandResult.Committed)
                assertTrue(repository.execute(RunCommand.Choose(runId, DialogueId.D1, ChoiceId.B))
                    is RunCommandResult.Committed)
            } finally { repository.close() }
        }
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                val run = repository.runProgress.value!!
                assertEquals(runId, run.currentFacts.runId)
                assertTrue(run.currentFacts.introMessageRead)
                assertEquals(DialogueAccess.Confirmed(ChoiceId.B), DialogueAccessRules.status(run, DialogueId.D1))
                assertEquals(DialogueAccess.Available, DialogueAccessRules.status(run, DialogueId.D2))
                assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
                assertTrue(repository.execute(RunCommand.Choose(runId, DialogueId.D2, ChoiceId.C))
                    is RunCommandResult.Committed)
                val events = listOf(
                    ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE),
                    ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD),
                    ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM),
                    ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD),
                )
                for (event in events) {
                    assertEquals(ProgressEventResult.Applied, repository.dispatch(runId, event))
                    assertTrue(repository.isWipEventSaved(runId, event))
                }
            } finally { repository.close() }
        }
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                assertTrue(repository.loadInitialData() is InitializationState.Ready)
                val run = repository.runProgress.value!!
                assertEquals(runId, run.currentFacts.runId)
                assertEquals(DialogueAccess.Confirmed(ChoiceId.C), DialogueAccessRules.status(run, DialogueId.D2))
                assertTrue(run.currentFacts.wip.progress.thirdRecordViewed)
                assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE, MessageId.SECOND_UNKNOWN_MESSAGE, MessageId.THIRD_UNKNOWN_MESSAGE), run.currentFacts.wip.pendingMessages)
                assertEquals(DialogueAccess.Available, DialogueAccessRules.status(run, DialogueId.D3))
                assertTrue(repository.execute(RunCommand.Choose(runId, DialogueId.D3, ChoiceId.A))
                    is RunCommandResult.Committed)
            } finally { repository.close() }
        }
    }

    @Test fun v2AndV3MigrationPreserveIncompleteChoiceHistoryAndCompletedOutcome() = runBlocking {
        val history = HistoricalRunFixtures.active()
        val terminal = history.currentFacts.copy(finalChoice = FinalChoice.RESET,
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true))
        val result = EndingRules.evaluate(terminal.endingInput()) as EndingResult.Determined
        val source = RunProgress(history.owner, CurrentRun.Active(
            history.currentFacts.copy(
                runId = "active",
                record = ChatChoiceRecord(mapOf(DialogueId.D4 to ChoiceId.C)),
                wip = ProgressSnapshot(ProgressState(true, true, true), listOf(MessageId.FIRST_UNKNOWN_MESSAGE)),
            ),
        ), mapOf(terminal.runId to CompletedRun(terminal, result.score, result.ending, 99)))
        for (version in listOf(2, 3)) {
            val file = folder.newFile("old-v$version.preferences_pb")
            val v3 = HistoricalRunFixtures.v3(source)
            val bytes = if (version == 2) v3.copyOf(v3.size - 9).also { it[7] = 2 } else v3
            withStore(file) { store, storage ->
                store.edit {
                    it[DataStoreProgressStorage.KEY_VERSION] = version
                    it[DataStoreProgressStorage.KEY_PAYLOAD] = bytes
                }
                val restored = storage.loadOrMigrate("unused", "unused")
                assertEquals(RunProgressMapping.store(source), RunProgressMapping.store(restored))
                assertFalse(restored.currentFacts.introMessageRead)
                assertFalse(restored.completedRuns.getValue(terminal.runId).facts.introMessageRead)
                assertEquals(mapOf(DialogueId.D4 to ChoiceId.C), restored.currentFacts.record.choices)
                assertEquals(result.ending, restored.completedRuns.getValue(terminal.runId).ending)
                assertEquals(RunProgressData.SCHEMA_VERSION, store.data.first()[DataStoreProgressStorage.KEY_VERSION])
            }
            withStore(file) { _, storage ->
                assertEquals(RunProgressMapping.store(source),
                    RunProgressMapping.store(storage.loadOrMigrate("unused", "unused")))
            }
        }
    }

    @Test fun migrationTransactionFailureKeepsV1KeysAndDoesNotPublishReady() = runBlocking {
        val file = folder.newFile("failure.preferences_pb")
        withStore(file) { store, storage ->
            store.edit { it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true }
            val before = store.data.first()
            val failing = object : androidx.datastore.core.DataStore<Preferences> {
                override val data = store.data
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                    store.updateData {
                        transform(it)
                        throw java.io.IOException("Injected before transaction commit")
                    }
            }
            val repository = ProgressRepository(DataStoreProgressStorage(failing))
            try {
                assertTrue(repository.loadInitialData() is InitializationState.Error)
                assertNull(repository.runProgress.value)
                assertEquals(before, store.data.first())
                val migrated = storage.loadOrMigrate("retry-run", "owner")
                assertTrue(migrated.currentFacts.wip.progress.tutorialCompleted)
            } finally { repository.close() }
        }
    }

    @Test fun implicitV1MigrationPreservesFactsQueueAndUnrelatedKeysAcrossInstances() = runBlocking {
        val file = folder.newFile("v1.preferences_pb")
        val unrelated = stringPreferencesKey("unrelated")
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
                it[DataStoreProgressStorage.KEY_PENDING_MESSAGES] = "FIRST_UNKNOWN_MESSAGE"
                it[unrelated] = "keep"
            }
            val run = storage.loadOrMigrate("run", "owner")
            assertEquals(ProgressState(true, true, true), run.currentFacts.wip.progress)
            assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), run.currentFacts.wip.pendingMessages)
            assertTrue(run.currentFacts.record.choices.isEmpty())
            assertFalse(run.currentFacts.evidence.requiredProgressCompleted)
            val prefs = store.data.first()
            assertEquals(RunProgressData.SCHEMA_VERSION, prefs[DataStoreProgressStorage.KEY_VERSION])
            assertNull(prefs[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED])
            assertEquals("keep", prefs[unrelated])
        }
        // withStore cancels AND joins before opening the same file again.
        withStore(file) { _, storage ->
            val restored = storage.loadOrMigrate("ignored", "ignored")
            assertEquals("run", restored.currentFacts.runId)
            assertEquals("owner", restored.owner.id)
            assertEquals(1, restored.currentFacts.wip.pendingMessages.size)
        }
    }

    @Test fun preparationV2IsUpgradedWithoutInventingRevisionOrReceipt() = runBlocking {
        val file = folder.newFile("v2.preferences_pb")
        val run = RunProgressMapping.fromV1(ProgressData(), "run", "owner")
        // v2 ends before the v3 revision (8 bytes) and absent-receipt flag (1 byte).
        val current = HistoricalRunFixtures.v3(run)
        val v2 = current.copyOf(current.size - 9).also { it[7] = 2 }
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_VERSION] = 2
                it[DataStoreProgressStorage.KEY_PAYLOAD] = v2
            }
            val result = storage.loadOrMigrate("ignored", "ignored")
            assertEquals(0L, result.revision)
            assertNull(result.lastStart)
            assertEquals(RunProgressData.SCHEMA_VERSION, store.data.first()[DataStoreProgressStorage.KEY_VERSION])
            assertArrayEquals(RunProgressCodec.encode(result),
                store.data.first()[DataStoreProgressStorage.KEY_PAYLOAD])
        }
    }

    @Test fun unsupportedMixedMismatchedAndWrongTypedDataArePreserved() = runBlocking {
        val file = folder.newFile("invalid.preferences_pb")
        val payload = RunProgressCodec.encode(
            RunProgressMapping.fromV1(ProgressData(), "run", "owner"),
        )
        withStore(file) { store, storage ->
            val seeds: List<suspend () -> Unit> = listOf(
                { store.edit { it.clear(); it[DataStoreProgressStorage.KEY_VERSION] = 999 } },
                { store.edit {
                    it.clear()
                    it[DataStoreProgressStorage.KEY_VERSION] = 3
                    it[DataStoreProgressStorage.KEY_PAYLOAD] = payload
                    it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                } },
                { store.edit {
                    it.clear()
                    it[DataStoreProgressStorage.KEY_VERSION] = 2
                    it[DataStoreProgressStorage.KEY_PAYLOAD] = payload
                } },
                { store.edit {
                    it.clear()
                    it[stringPreferencesKey("tutorial_completed")] = "true"
                } },
                { store.edit {
                    it.clear()
                    it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                } },
            )
            for (seed in seeds) {
                seed()
                val before = store.data.first()
                try { storage.loadOrMigrate("run", "owner"); fail("Must reject invalid storage") }
                catch (_: InvalidRunDataException) { }
                assertEquals(before, store.data.first())
            }
        }
    }

    @Test fun staleRevisionCannotOverwriteNewRun() = runBlocking {
        val file = folder.newFile("revision.preferences_pb")
        withStore(file) { _, storage ->
            val initial = storage.loadOrMigrate("first", "owner")
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                repository.execute(RunCommand.Start("request", "first", "second"))
                val stale = RunProgress(initial.owner, CurrentRun.Active(
                    initial.currentFacts.copy(evidence = RunEvidence(weatherClue = true))),
                    revision = 1)
                try { storage.writeData(stale, 0); fail("Stale write must fail") }
                catch (_: ProgressStorageConflictException) { }
                assertEquals("second", storage.readCurrent().currentFacts.runId)
            } finally { repository.close() }
        }
    }
}
