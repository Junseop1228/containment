package com.example.containment.story

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class ProgressRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeProgressStorage : ProgressStorage {
        var data: ProgressData? = null
        var readError: Throwable? = null
        var writeError: Throwable? = null
        var legacyJsonContent: String? = null

        var run: RunProgress? = null

        override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress {
            readError?.let { throw it }
            if (legacyJsonContent != null) {
                throw LegacyDataFormatException("Legacy JSON progress_data key detected")
            }
            return run ?: RunProgressMapping.fromV1(data ?: ProgressData(), runId, localOwnerId)
                .also { writeError?.let { error -> throw error }; run = it }
        }

        override suspend fun readCurrent(): RunProgress {
            readError?.let { throw it }
            return checkNotNull(run)
        }

        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            writeError?.let { throw it }
            check(run!!.revision == expectedRevision)
            run = data
        }
    }

    private val tutorial = ProgressEvent.TutorialCompleted
    private val p1 = ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT)
    private val record = ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD)
    private val message = MessageId.FIRST_UNKNOWN_MESSAGE

    @Test
    fun uninitializedRepositoryRejectsOperations() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)

        assertEquals(InitializationState.Loading, repository.initializationState.value)
        assertEquals(
            ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.NOT_INITIALIZED),
            repository.dispatch(tutorial),
        )
        assertFalse(repository.acknowledgeMessage(message))
        assertEquals(ProgressResetResult.NotInitialized, repository.resetNewGame())
        assertFalse(repository.retryLastSave())
    }

    @Test
    fun firstRunInitializesDefaultSnapshotAndSavesToFile() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)

        val initState = repository.loadInitialData()
        assertTrue(initState is InitializationState.Ready)
        val snapshot = (initState as InitializationState.Ready).snapshot
        assertEquals(ProgressState(), snapshot.progress)
        assertTrue(snapshot.pendingMessages.isEmpty())
        assertEquals(SaveStatus.Saved, repository.saveStatus.value)
        assertEquals(RunProgressData.SCHEMA_VERSION, RunProgressMapping.store(storage.run!!).schemaVersion)
    }

    @Test
    fun sequenceSavesLatestSnapshotAndRestoresInNewRepository() = runBlocking {
        val storage = FakeProgressStorage()
        val repository1 = ProgressRepository(storage)
        repository1.loadInitialData()

        assertEquals(ProgressEventResult.Applied, repository1.dispatch(tutorial))
        assertEquals(ProgressEventResult.Applied, repository1.dispatch(p1))
        assertEquals(ProgressEventResult.Applied, repository1.dispatch(record))
        assertEquals(SaveStatus.Saved, repository1.saveStatus.value)

        val repository2 = ProgressRepository(storage)
        val initState = repository2.loadInitialData()
        assertTrue(initState is InitializationState.Ready)
        val restored = (initState as InitializationState.Ready).snapshot
        assertEquals(ProgressState(true, true, true), restored.progress)
        assertEquals(listOf(message), restored.pendingMessages)
    }

    @Test
    fun acknowledgeUpdatesQueueAndSavesToDiskWhilePreservingUnlock() = runBlocking {
        val storage = FakeProgressStorage()
        val repository1 = ProgressRepository(storage)
        repository1.loadInitialData()
        repository1.dispatch(tutorial)
        repository1.dispatch(p1)
        repository1.dispatch(record)

        assertTrue(repository1.acknowledgeMessage(message))
        assertEquals(SaveStatus.Saved, repository1.saveStatus.value)
        assertTrue(repository1.snapshot.value.pendingMessages.isEmpty())
        assertTrue(WipAccessRules.canAccessMessage(repository1.snapshot.value.progress, message))

        val repository2 = ProgressRepository(storage)
        repository2.loadInitialData()
        assertTrue(repository2.snapshot.value.pendingMessages.isEmpty())
        assertTrue(WipAccessRules.canAccessMessage(repository2.snapshot.value.progress, message))
    }

    @Test
    fun newGameResetWipesDiskAndResetsMemoryStore() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)
        repository.loadInitialData()
        repository.dispatch(tutorial)

        val result = repository.resetNewGame()
        assertEquals(ProgressResetResult.Success, result)
        assertEquals(SaveStatus.Saved, repository.saveStatus.value)
        assertEquals(ProgressState(), repository.snapshot.value.progress)

        val restored = ProgressRepository(storage)
        restored.loadInitialData()
        assertEquals(ProgressState(), restored.snapshot.value.progress)
    }

    @Test
    fun newGameResetDiskFailureReportsErrorAndDoesNotResetMemory() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)
        repository.loadInitialData()
        repository.dispatch(tutorial)

        storage.writeError = IOException("Disk full")
        val result = repository.resetNewGame()
        assertTrue(result is ProgressResetResult.DiskFailed)
        assertTrue(repository.saveStatus.value is SaveStatus.SaveFailed)

        assertEquals(ProgressState(tutorialCompleted = true), repository.snapshot.value.progress)
    }

    @Test
    fun writeFailureSetsSaveFailedStatusAndAllowsRetry() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)
        repository.loadInitialData()

        storage.writeError = IOException("Write blocked")
        val dispatchResult = repository.dispatch(tutorial)
        assertEquals(ProgressEventResult.Applied, dispatchResult)
        assertTrue(repository.saveStatus.value is SaveStatus.SaveFailed)

        // Clear error and retry
        storage.writeError = null
        assertTrue(repository.retryLastSave())
        assertEquals(SaveStatus.Saved, repository.saveStatus.value)

        val restored = ProgressRepository(storage)
        restored.loadInitialData()
        assertEquals(ProgressState(tutorialCompleted = true), restored.snapshot.value.progress)
    }

    @Test
    fun ioFailureAndUnsupportedVersionDoNotOverwriteDisk() = runBlocking {
        val storageIo = FakeProgressStorage()
        storageIo.readError = IOException("Permission denied")
        val repositoryIo = ProgressRepository(storageIo)
        val stateIo = repositoryIo.loadInitialData()
        assertTrue(stateIo is InitializationState.Error)
        assertEquals("Permission denied", (stateIo as InitializationState.Error).cause.message)

        // Retry loadInitialData after IO error clears
        storageIo.readError = null
        val stateIoRetry = repositoryIo.loadInitialData()
        assertTrue(stateIoRetry is InitializationState.Ready)

        val storageVer = FakeProgressStorage()
        storageVer.data = ProgressData(version = 999)
        val repositoryVer = ProgressRepository(storageVer)
        val stateVer = repositoryVer.loadInitialData()
        assertTrue(stateVer is InitializationState.Error)
        assertTrue((stateVer as InitializationState.Error).cause is InvalidRunDataException)
        assertEquals(999, storageVer.data!!.version)
    }

    @Test
    fun inconsistentDataIsPreservedAndNewGameIsBlocked() = runBlocking {
        val storage = FakeProgressStorage()
        // Inconsistent: p1Completed is true but tutorialCompleted is false
        storage.data = ProgressData(version = 1, tutorialCompleted = false, p1Completed = true)
        val repository = ProgressRepository(storage)

        val initState = repository.loadInitialData()
        assertTrue(initState is InitializationState.Error)
        assertTrue((initState as InitializationState.Error).cause is InvalidRunDataException)
        assertEquals(false, storage.data!!.tutorialCompleted)
        assertEquals(true, storage.data!!.p1Completed)

        // Read errors must never authorize destructive recovery.
        assertEquals(ProgressResetResult.NotInitialized, repository.resetNewGame())
        assertTrue(repository.initializationState.value is InitializationState.Error)
        assertEquals(true, storage.data!!.p1Completed)
    }

    @Test
    fun legacyJsonDataIsPreservedAndNewGameIsBlocked() = runBlocking {
        val storage = FakeProgressStorage()
        storage.legacyJsonContent = "{\"version\":1,\"tutorialCompleted\":true}"
        val repository = ProgressRepository(storage)

        val initState = repository.loadInitialData()
        assertTrue(initState is InitializationState.Error)
        assertTrue((initState as InitializationState.Error).cause is LegacyDataFormatException)

        assertEquals(ProgressResetResult.NotInitialized, repository.resetNewGame())
        assertTrue(repository.initializationState.value is InitializationState.Error)
        assertTrue(storage.legacyJsonContent != null)
    }

    @Test
    fun dataParserRejectsInconsistentFlagsAndFiltersUnknownMessages() {
        val inconsistentData = ProgressData(
            version = 1,
            tutorialCompleted = false,
            p1Completed = true,
            firstRecordViewed = false,
            pendingMessages = listOf("UNKNOWN_FUTURE_ID", "FIRST_UNKNOWN_MESSAGE"),
        )
        try {
            inconsistentData.toSnapshot()
            org.junit.Assert.fail("Expected InvalidProgressDataException")
        } catch (e: InvalidProgressDataException) {
            assertTrue(e.message!!.contains("Inconsistent"))
        }

        val validData = ProgressData(
            version = 1,
            tutorialCompleted = true,
            p1Completed = true,
            firstRecordViewed = true,
            pendingMessages = listOf("UNKNOWN_FUTURE_ID", "FIRST_UNKNOWN_MESSAGE", "FIRST_UNKNOWN_MESSAGE"),
        )

        val validSnapshot = validData.toSnapshot()
        assertEquals(ProgressState(true, true, true), validSnapshot.progress)
        assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), validSnapshot.pendingMessages)
    }

    @Test
    fun realDataStorePersistenceAndRestoration() = runBlocking {
        val prefsFile = tempFolder.newFile("test_progress.preferences_pb")

        // 1st DataStore instance & scope
        val job1 = Job()
        val scope1 = CoroutineScope(Dispatchers.IO + job1)
        val dataStore1 = PreferenceDataStoreFactory.create(
            scope = scope1,
            produceFile = { prefsFile },
        )
        val storage1 = DataStoreProgressStorage(dataStore1)
        val repository1 = ProgressRepository(storage1)
        repository1.loadInitialData()

        repository1.dispatch(tutorial)
        repository1.dispatch(p1)
        repository1.dispatch(record)
        assertEquals(SaveStatus.Saved, repository1.saveStatus.value)

        // Cancel scope1 and wait for job1 completion before scope2 / dataStore2 creation!
        job1.cancel()
        job1.join()

        // 2nd DataStore instance & scope on exact same file
        val job2 = Job()
        val scope2 = CoroutineScope(Dispatchers.IO + job2)
        val dataStore2 = PreferenceDataStoreFactory.create(
            scope = scope2,
            produceFile = { prefsFile },
        )
        val storage2 = DataStoreProgressStorage(dataStore2)
        val repository2 = ProgressRepository(storage2)

        val initState = repository2.loadInitialData()
        assertTrue(initState is InitializationState.Ready)
        val restoredSnapshot = repository2.snapshot.value

        assertEquals(ProgressState(true, true, true), restoredSnapshot.progress)
        assertEquals(listOf(message), restoredSnapshot.pendingMessages)

        job2.cancel()
        job2.join()
    }

    @Test
    fun realDataStoreLegacyKeyDetectionAndRecovery() = runBlocking {
        val prefsFile = tempFolder.newFile("test_legacy.preferences_pb")

        val job1 = Job()
        val scope1 = CoroutineScope(Dispatchers.IO + job1)
        val dataStore1 = PreferenceDataStoreFactory.create(
            scope = scope1,
            produceFile = { prefsFile },
        )
        // Manually write legacy JSON key to DataStore file
        dataStore1.edit { prefs ->
            prefs[DataStoreProgressStorage.KEY_LEGACY_JSON] = "{\"version\":1}"
        }
        val storage1 = DataStoreProgressStorage(dataStore1)
        val repository1 = ProgressRepository(storage1)

        val initState = repository1.loadInitialData()
        assertTrue(initState is InitializationState.Error)
        assertTrue((initState as InitializationState.Error).cause is LegacyDataFormatException)

        assertEquals(ProgressResetResult.NotInitialized, repository1.resetNewGame())
        assertTrue(repository1.initializationState.value is InitializationState.Error)
        assertEquals("{\"version\":1}", dataStore1.data.first()[DataStoreProgressStorage.KEY_LEGACY_JSON])

        job1.cancel()
        job1.join()
    }

    @Test
    fun concurrentDispatchAcknowledgeResetOperationsAreSafelySerialized() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)
        repository.loadInitialData()

        val job1 = async { repository.dispatch(tutorial) }
        val job2 = async { repository.dispatch(p1) }
        val job3 = async { repository.dispatch(record) }
        val job4 = async { repository.acknowledgeMessage(message) }

        job1.await()
        job2.await()
        job3.await()
        job4.await()

        assertTrue(repository.initializationState.value is InitializationState.Ready)
        assertEquals(SaveStatus.Saved, repository.saveStatus.value)

        val resetJob = async { repository.resetNewGame() }
        assertEquals(ProgressResetResult.Success, resetJob.await())
        assertEquals(ProgressState(), repository.snapshot.value.progress)
    }
}
