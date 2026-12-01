package com.example.containment.story

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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

class P2StorageTest {
    @get:Rule val folder = TemporaryFolder()

    private suspend fun withStore(file: File, block: suspend (DataStore<Preferences>, DataStoreProgressStorage) -> Unit) {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file },
        )
        try { block(store, DataStoreProgressStorage(store)) }
        finally { job.cancelAndJoin() }
    }

    private suspend fun seedFirstRecord(store: DataStore<Preferences>) {
        store.edit {
            it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
            it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
            it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
        }
    }

    @Test fun puzzleAndExplicitRecordEachRestoreInANewDataStore() = runBlocking {
        val file = folder.newFile("p2.preferences_pb")
        var id = ""
        withStore(file) { store, storage ->
            seedFirstRecord(store)
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                id = repository.runProgress.value!!.currentFacts.runId
                assertEquals(ProgressEventResult.Applied,
                    repository.dispatch(id, ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE)))
                assertEquals(SaveStatus.Saved, repository.saveStatus.value)
                assertFalse(repository.snapshot.value.progress.secondRecordViewed)
                assertTrue(repository.snapshot.value.pendingMessages.isEmpty())
            } finally { repository.close() }
        }
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                assertTrue(repository.snapshot.value.progress.p2Completed)
                assertFalse(repository.snapshot.value.progress.secondRecordViewed)
                assertEquals(id, repository.runProgress.value!!.currentFacts.runId)
                assertEquals(ProgressEventResult.Applied,
                    repository.dispatch(id, ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD)))
                assertEquals(SaveStatus.Saved, repository.saveStatus.value)
            } finally { repository.close() }
        }
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                assertTrue(repository.snapshot.value.progress.secondRecordViewed)
                assertEquals(listOf(MessageId.SECOND_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
                repository.dispatch(id, ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD))
                assertEquals(1, repository.snapshot.value.pendingMessages.size)
                assertTrue(repository.acknowledgeMessage(id, MessageId.SECOND_UNKNOWN_MESSAGE))
            } finally { repository.close() }
        }
        withStore(file) { _, storage ->
            val restored = storage.loadOrMigrate("ignored", "ignored")
            assertTrue(restored.currentFacts.wip.progress.secondRecordViewed)
            assertTrue(restored.currentFacts.wip.pendingMessages.isEmpty())
        }
    }

    @Test fun teammateV1PreservesTrueAndQueueWithoutGeneratingMessages() = runBlocking {
        for (explicitVersion in listOf(false, true)) for (confirmed in listOf(false, true))
            for (queue in listOf("", "FIRST_UNKNOWN_MESSAGE", "FIRST_UNKNOWN_MESSAGE,SECOND_UNKNOWN_MESSAGE")) {
                if (!confirmed && queue.contains("SECOND")) continue
                val file = folder.newFile("legacy-$explicitVersion-$confirmed-${queue.length}.preferences_pb")
                withStore(file) { store, storage ->
                    seedFirstRecord(store)
                    store.edit {
                        if (explicitVersion) it[DataStoreProgressStorage.KEY_VERSION] = 1
                        it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true
                        it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = confirmed
                        it[DataStoreProgressStorage.KEY_PENDING_MESSAGES] = queue
                        it[stringPreferencesKey("unrelated")] = "keep"
                    }
                    val result = storage.loadOrMigrate("run", "owner")
                    assertTrue(result.currentFacts.wip.progress.p2Completed)
                    assertEquals(confirmed, result.currentFacts.wip.progress.secondRecordViewed)
                    assertEquals(if (queue.isEmpty()) emptyList<String>() else queue.split(','),
                        result.currentFacts.wip.pendingMessages.map { it.name })
                    assertFalse(result.currentFacts.introMessageRead)
                    assertTrue(result.currentFacts.record.choices.isEmpty())
                    val prefs = store.data.first()
                    assertEquals(RunProgressData.SCHEMA_VERSION, prefs[DataStoreProgressStorage.KEY_VERSION])
                    assertNull(prefs[DataStoreProgressStorage.KEY_P2_COMPLETED])
                    assertNull(prefs[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED])
                    assertEquals("keep", prefs[stringPreferencesKey("unrelated")])
                }
            }
    }

    @Test fun v2V3V4PreserveChoicesArchiveReceiptAndIntroWithoutInventingP2() = runBlocking {
        for (version in 2..4) {
            val file = folder.newFile("binary-$version.preferences_pb")
            val history = HistoricalRunFixtures.active()
            val terminal = history.currentFacts.copy(finalChoice = FinalChoice.RESET,
                evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true))
            val ending = EndingRules.evaluate(terminal.endingInput()) as EndingResult.Determined
            val active = history.currentFacts.copy(
                runId = "active", record = ChatChoiceRecord(mapOf(DialogueId.D4 to ChoiceId.B)),
                introMessageRead = version == 4,
                wip = ProgressSnapshot(ProgressState(true, true, true), listOf(MessageId.FIRST_UNKNOWN_MESSAGE)),
            )
            val original = RunProgress(history.owner, CurrentRun.Active(active), mapOf(
                terminal.runId to CompletedRun(terminal, ending.score, ending.ending, 42)),
                revision = if (version == 2) 0 else 7,
                lastStart = if (version == 2) null else RunStartReceipt("request", "previous", "active"),
            )
            val bytes = when (version) {
                2 -> HistoricalRunFixtures.v3(original).let { it.copyOf(it.size - 9).also { b -> b[7] = 2 } }
                3 -> HistoricalRunFixtures.v3(original)
                else -> HistoricalRunFixtures.v4(original)
            }
            withStore(file) { store, storage ->
                store.edit {
                    it[DataStoreProgressStorage.KEY_VERSION] = version
                    it[DataStoreProgressStorage.KEY_PAYLOAD] = bytes
                }
                val migrated = storage.loadOrMigrate("unused", "unused")
                assertEquals(RunProgressMapping.store(original), RunProgressMapping.store(migrated))
                assertFalse(migrated.currentFacts.wip.progress.p2Completed)
                assertFalse(migrated.currentFacts.wip.progress.secondRecordViewed)
                assertEquals(ending.ending, migrated.completedRuns.getValue(terminal.runId).ending)
                assertEquals(RunProgressData.SCHEMA_VERSION, store.data.first()[DataStoreProgressStorage.KEY_VERSION])
            }
            withStore(file) { _, storage ->
                assertEquals(RunProgressMapping.store(original),
                    RunProgressMapping.store(storage.loadOrMigrate("unused", "unused")))
            }
        }
    }

    @Test fun v5PreservesP2FactsAndQueueWhenUpgradedAndReopened() = runBlocking {
        val file = folder.newFile("p2-v5.preferences_pb")
        val original = RunProgressMapping.fromV1(
            ProgressData(
                tutorialCompleted = true,
                p1Completed = true,
                firstRecordViewed = true,
                p2Completed = true,
                secondRecordViewed = true,
                pendingMessages = listOf("FIRST_UNKNOWN_MESSAGE", "SECOND_UNKNOWN_MESSAGE"),
            ),
            "run",
            "owner",
        )
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_VERSION] = 5
                it[DataStoreProgressStorage.KEY_PAYLOAD] = HistoricalRunFixtures.v5(original)
            }
            val migrated = storage.loadOrMigrate("unused", "unused")
            assertEquals(RunProgressMapping.store(original), RunProgressMapping.store(migrated))
            assertEquals(RunProgressData.SCHEMA_VERSION, store.data.first()[DataStoreProgressStorage.KEY_VERSION])
        }
        withStore(file) { _, storage ->
            val restored = storage.readCurrent()
            assertEquals(RunProgressMapping.store(original), RunProgressMapping.store(restored))
        }
    }

    @Test fun contradictoryProgressWrongTypesAndMixedKeysKeepOriginalPreferences() = runBlocking {
        val file = folder.newFile("invalid.preferences_pb")
        withStore(file) { store, storage ->
            val seeds: List<suspend () -> Unit> = listOf(
                { store.edit { it.clear(); it[booleanPreferencesKey("p3_completed")] = true } },
                { store.edit { it.clear(); it[booleanPreferencesKey("third_record_viewed")] = true } },
                { store.edit { it.clear(); it[stringPreferencesKey("p3_completed")] = "true" } },
                { store.edit { it.clear(); it[stringPreferencesKey("p2_completed")] = "true" } },
                { store.edit { it.clear(); it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true } },
                { store.edit { it.clear(); it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = true } },
                { store.edit {
                    it.clear()
                    it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                    it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                    it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
                    it[DataStoreProgressStorage.KEY_PENDING_MESSAGES] = "SECOND_UNKNOWN_MESSAGE"
                } },
                { store.edit {
                    it.clear()
                    it[DataStoreProgressStorage.KEY_VERSION] = 6
                    it[DataStoreProgressStorage.KEY_PAYLOAD] = RunProgressCodec.encode(
                        RunProgressMapping.fromV1(ProgressData(), "run", "owner"))
                    it[DataStoreProgressStorage.KEY_P2_COMPLETED] = false
                } },
            )
            for (seed in seeds) {
                seed()
                val before = store.data.first()
                val repository = ProgressRepository(storage)
                try {
                    assertTrue(repository.loadInitialData() is InitializationState.Error)
                    assertEquals(ProgressResetResult.NotInitialized, repository.resetNewGame())
                    assertEquals(before, store.data.first())
                } finally { repository.close() }
            }
        }
    }

    @Test fun failedLegacyP2MigrationIsAtomic() = runBlocking {
        val file = folder.newFile("migration-failure.preferences_pb")
        withStore(file) { store, storage ->
            seedFirstRecord(store)
            store.edit {
                it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = true
            }
            val before = store.data.first()
            val failing = object : DataStore<Preferences> {
                override val data = store.data
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                    store.updateData { transform(it); throw java.io.IOException("Injected migration failure") }
            }
            val repository = ProgressRepository(DataStoreProgressStorage(failing))
            try {
                assertTrue(repository.loadInitialData() is InitializationState.Error)
                assertNull(repository.runProgress.value)
                assertEquals(before, store.data.first())
                assertTrue(storage.loadOrMigrate("run", "owner").currentFacts.wip.progress.secondRecordViewed)
            } finally { repository.close() }
        }
    }
}
