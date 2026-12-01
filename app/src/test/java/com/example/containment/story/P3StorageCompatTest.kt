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

class P3StorageCompatTest {
    @get:Rule val folder = TemporaryFolder()

    private suspend fun withStore(file: File, block: suspend (DataStore<Preferences>, DataStoreProgressStorage) -> Unit) {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file },
        )
        try { block(store, DataStoreProgressStorage(store)) }
        finally { job.cancelAndJoin() }
    }

    @Test fun freshInstallWithTeammateP3FalseKeysLoadsSuccessfullyAndWritesV6() = runBlocking {
        val file = folder.newFile("fresh-p3-false.preferences_pb")
        withStore(file) { store, storage ->
            store.edit {
                it[booleanPreferencesKey("p3_completed")] = false
                it[booleanPreferencesKey("third_record_viewed")] = false
            }
            val repository = ProgressRepository(storage)
            try {
                val state = repository.loadInitialData()
                assertTrue(state is InitializationState.Ready)
                val snapshot = repository.snapshot.value
                assertFalse(snapshot.progress.tutorialCompleted)
                assertFalse(snapshot.progress.p1Completed)
                assertFalse(snapshot.progress.p2Completed)
                assertFalse(snapshot.progress.p3Completed)
                assertFalse(snapshot.progress.thirdRecordViewed)
                assertTrue(snapshot.pendingMessages.isEmpty())
            } finally { repository.close() }
        }
        // Verify disk payload and cleared old keys upon re-opening DataStore
        withStore(file) { store, storage ->
            val prefs = store.data.first()
            assertEquals(RunProgressData.SCHEMA_VERSION, prefs[DataStoreProgressStorage.KEY_VERSION])
            assertNull(prefs[booleanPreferencesKey("p3_completed")])
            assertNull(prefs[booleanPreferencesKey("third_record_viewed")])
            val restored = storage.readCurrent()
            assertFalse(restored.currentFacts.wip.progress.p3Completed)
            assertFalse(restored.currentFacts.wip.progress.thirdRecordViewed)
        }
    }

    @Test fun p2UserProgressAndPendingMessageOrderArePreservedAcrossMigration() = runBlocking {
        val file = folder.newFile("p2-user-migration.preferences_pb")
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
                it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = true
                it[booleanPreferencesKey("p3_completed")] = false
                it[booleanPreferencesKey("third_record_viewed")] = false
                it[DataStoreProgressStorage.KEY_PENDING_MESSAGES] = "SECOND_UNKNOWN_MESSAGE"
                it[stringPreferencesKey("custom_unrelated_key")] = "preserve_me"
            }
            val repository = ProgressRepository(storage)
            try {
                val state = repository.loadInitialData()
                assertTrue(state is InitializationState.Ready)
                val snapshot = repository.snapshot.value
                assertTrue(snapshot.progress.p2Completed)
                assertTrue(snapshot.progress.secondRecordViewed)
                assertFalse(snapshot.progress.p3Completed)
                assertFalse(snapshot.progress.thirdRecordViewed)
                assertEquals(listOf(MessageId.SECOND_UNKNOWN_MESSAGE), snapshot.pendingMessages)
            } finally { repository.close() }
        }
        withStore(file) { store, storage ->
            val prefs = store.data.first()
            assertEquals(RunProgressData.SCHEMA_VERSION, prefs[DataStoreProgressStorage.KEY_VERSION])
            assertEquals("preserve_me", prefs[stringPreferencesKey("custom_unrelated_key")])
            val restored = storage.readCurrent()
            assertTrue(restored.currentFacts.wip.progress.secondRecordViewed)
            assertFalse(restored.currentFacts.wip.progress.p3Completed)
            assertEquals(listOf(MessageId.SECOND_UNKNOWN_MESSAGE), restored.currentFacts.wip.pendingMessages)
        }
    }

    @Test fun p3CompletedUserProgressAndConsumedMessagesArePreserved() = runBlocking {
        val file = folder.newFile("p3-completed.preferences_pb")
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
                it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = true
                it[booleanPreferencesKey("p3_completed")] = true
                it[booleanPreferencesKey("third_record_viewed")] = true
                it[DataStoreProgressStorage.KEY_PENDING_MESSAGES] = "" // Message consumed already
            }
            val repository = ProgressRepository(storage)
            try {
                val state = repository.loadInitialData()
                assertTrue(state is InitializationState.Ready)
                val snapshot = repository.snapshot.value
                assertTrue(snapshot.progress.p3Completed)
                assertTrue(snapshot.progress.thirdRecordViewed)
                assertTrue(snapshot.pendingMessages.isEmpty())
            } finally { repository.close() }
        }
        withStore(file) { store, storage ->
            val prefs = store.data.first()
            assertEquals(RunProgressData.SCHEMA_VERSION, prefs[DataStoreProgressStorage.KEY_VERSION])
            val restored = storage.readCurrent()
            assertTrue(restored.currentFacts.wip.progress.p3Completed)
            assertTrue(restored.currentFacts.wip.progress.thirdRecordViewed)
            assertTrue(restored.currentFacts.wip.pendingMessages.isEmpty())
        }
    }

    @Test fun contradictoryP3ValuesAndUnknownMessagesPreserveOriginalDiskData() = runBlocking {
        val file = folder.newFile("contradictory-p3.preferences_pb")
        withStore(file) { store, storage ->
            // Contradiction: third_record_viewed is true but p3Completed is false
            store.edit {
                it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
                it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = true
                it[booleanPreferencesKey("p3_completed")] = false
                it[booleanPreferencesKey("third_record_viewed")] = true
            }
            val before = store.data.first()
            val repository = ProgressRepository(storage)
            try {
                val state = repository.loadInitialData()
                assertTrue(state is InitializationState.Error)
                assertEquals(before, store.data.first())
            } finally { repository.close() }
        }
    }

    @Test fun legacyPrematureP3MessageRejectsMigrationAndPreservesOriginalFile() = runBlocking {
        val file = folder.newFile("legacy-early-p3-message.preferences_pb")
        lateinit var original: Preferences
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
                it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = true
                it[DataStoreProgressStorage.KEY_VERSION] = 1
                it[booleanPreferencesKey("p3_completed")] = true
                it[booleanPreferencesKey("third_record_viewed")] = false
                it[DataStoreProgressStorage.KEY_PENDING_MESSAGES] =
                    "FIRST_UNKNOWN_MESSAGE,SECOND_UNKNOWN_MESSAGE,THIRD_UNKNOWN_MESSAGE"
            }
            original = store.data.first()
            val repository = ProgressRepository(storage)
            try {
                val state = repository.loadInitialData()
                assertTrue(state is InitializationState.Error)
                assertTrue((state as InitializationState.Error).cause is InvalidRunDataException)
                assertNull(repository.runProgress.value)
                assertEquals(ProgressResetResult.NotInitialized, repository.resetNewGame())
                assertEquals(original, store.data.first())
            } finally { repository.close() }
        }
        withStore(file) { store, storage ->
            val repository = ProgressRepository(storage)
            try {
                assertTrue(repository.loadInitialData() is InitializationState.Error)
                assertNull(repository.runProgress.value)
                assertEquals(original, store.data.first())
            } finally { repository.close() }
        }
    }

    @Test fun p3DispatchAndSaveConfirmationWorkEndToEnd() = runBlocking {
        val file = folder.newFile("p3-dispatch.preferences_pb")
        var runId = ""
        withStore(file) { store, storage ->
            store.edit {
                it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_P1_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_FIRST_RECORD_VIEWED] = true
                it[DataStoreProgressStorage.KEY_P2_COMPLETED] = true
                it[DataStoreProgressStorage.KEY_SECOND_RECORD_VIEWED] = true
            }
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                runId = repository.runProgress.value!!.currentFacts.runId

                // PuzzleSucceeded(P3_DARKROOM)
                val p3Result = repository.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))
                assertEquals(ProgressEventResult.Applied, p3Result)
                assertTrue(repository.isWipEventSaved(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM)))
                assertTrue(repository.snapshot.value.progress.p3Completed)
                assertFalse(repository.snapshot.value.progress.thirdRecordViewed)

                // RecordViewed(THIRD_WORKSHOP_RECORD)
                val recordResult = repository.dispatch(runId, ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD))
                assertEquals(ProgressEventResult.Applied, recordResult)
                assertTrue(repository.isWipEventSaved(runId, ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD)))
                assertTrue(repository.snapshot.value.progress.thirdRecordViewed)
                assertEquals(listOf(MessageId.THIRD_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
            } finally { repository.close() }
        }
        // Verify disk restoration
        withStore(file) { _, storage ->
            val repository = ProgressRepository(storage)
            try {
                repository.loadInitialData()
                assertTrue(repository.snapshot.value.progress.p3Completed)
                assertTrue(repository.snapshot.value.progress.thirdRecordViewed)
                assertEquals(listOf(MessageId.THIRD_UNKNOWN_MESSAGE), repository.snapshot.value.pendingMessages)
                assertTrue(repository.isWipEventSaved(runId, ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD)))
            } finally { repository.close() }
        }
    }
}
