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
                repository.loadInitialData()
                completedId = repository.runProgress.value!!.currentFacts.runId
                repository.dispatch(completedId, ProgressEvent.TutorialCompleted)
                repository.dispatch(completedId, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
                repository.dispatch(completedId, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
                DialogueId.entries.forEach {
                    repository.execute(RunCommand.Choose(completedId, it, ChoiceId.A))
                }
                repository.execute(RunCommand.ConfirmCondition(completedId, VerifiedRunCondition.REQUIRED_PROGRESS))
                repository.execute(RunCommand.SelectFinal(completedId, FinalChoice.RESET))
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
            assertEquals(3, prefs[DataStoreProgressStorage.KEY_VERSION])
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
        val current = RunProgressCodec.encode(run)
        val v2 = current.copyOf(current.size - 9).also { it[7] = 2 }
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_VERSION] = 2
                it[DataStoreProgressStorage.KEY_PAYLOAD] = v2
            }
            val result = storage.loadOrMigrate("ignored", "ignored")
            assertEquals(0L, result.revision)
            assertNull(result.lastStart)
            assertEquals(3, store.data.first()[DataStoreProgressStorage.KEY_VERSION])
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
