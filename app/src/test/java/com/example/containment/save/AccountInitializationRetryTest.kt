package com.example.containment.save

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.InitializationState
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressStorageConflictException
import com.example.containment.story.FinalChoice
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class AccountInitializationRetryTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    private enum class Fault { NONE, CANCEL_AFTER_WRITE, READ_IO, CORRUPT, CONFLICT }
    private val session = SaveSession("retry-account", development = false)

    @Test fun sameReadySelectionRetriesTransientInitializationFailure() = runBlocking {
        val fault = AtomicReference(Fault.NONE)
        val saves = savesWithFault(fault)

        try {
            saves.select(session)
            val ready = saves.state.value as AccountSaveState.Ready
            val original = ready.repository.restoreCommittedRun()
            val repo = ready.repository
            val previousId = original.currentFacts.runId
            repo.playThroughRequiredRecordsAndChoices(previousId)
            assertTrue(repo.execute(RunCommand.ConfirmCondition(previousId, VerifiedRunCondition.REQUIRED_PROGRESS))
                is RunCommandResult.Committed)
            assertTrue(repo.execute(RunCommand.SelectFinal(previousId, FinalChoice.RESET)) is RunCommandResult.Committed)
            assertTrue(repo.execute(RunCommand.Complete(previousId, FinalChoice.RESET, 100)) is RunCommandResult.Committed)
            assertTrue(repo.execute(RunCommand.Start("retry-next", previousId, "active-after-ending"))
                is RunCommandResult.Committed)
            val before = repo.restoreCommittedRun()
            fault.set(Fault.CANCEL_AFTER_WRITE)
            val interrupted = runCatching {
                ready.repository.dispatch(before.currentFacts.runId, ProgressEvent.TutorialCompleted)
            }
            assertTrue(interrupted.exceptionOrNull() is CancellationException)

            fault.set(Fault.READ_IO)
            val failed = ready.repository.loadInitialData() as InitializationState.Error
            assertTrue(failed.cause is IOException)
            assertSame(ready, saves.state.value)

            fault.set(Fault.NONE)
            saves.select(session)

            assertSame(ready, saves.state.value)
            assertTrue(ready.repository.initializationState.value is InitializationState.Ready)
            val restored = ready.repository.restoreCommittedRun()
            assertEquals(before.currentFacts.runId, restored.currentFacts.runId)
            assertEquals(before.revision + 1, restored.revision)
            assertTrue(restored.currentFacts.wip.progress.tutorialCompleted)
            assertEquals(before.completedRuns.keys, restored.completedRuns.keys)
            assertEquals(100L, restored.completedRuns.getValue(previousId).completedAtMillis)
        } finally {
            saves.close()
        }
    }

    @Test fun healthySelectionAndStaleReadyRetryDoNotReplaceCurrentSave() = runBlocking {
        val saves = savesWithFault(AtomicReference(Fault.NONE))
        try {
            saves.select(session)
            val first = saves.state.value as AccountSaveState.Ready
            saves.select(session)
            assertSame(first, saves.state.value)
            assertFalse(saves.retryLocalSave(first))

            saves.select(SaveSession("other-account", development = false))
            val other = saves.state.value as AccountSaveState.Ready
            assertFalse(saves.retryLocalSave(first))
            assertSame(other, saves.state.value)

            saves.select(session)
            val relogged = saves.state.value as AccountSaveState.Ready
            assertFalse(saves.retryLocalSave(first))
            assertSame(relogged, saves.state.value)
        } finally {
            saves.close()
        }
    }

    @Test fun corruptionAndConflictsAreNotAutomaticallyRepaired() = runBlocking {
        for (error in listOf(Fault.CORRUPT, Fault.CONFLICT)) {
            val fault = AtomicReference(Fault.NONE)
            val saves = savesWithFault(fault)
            try {
                saves.select(session)
                val ready = saves.state.value as AccountSaveState.Ready
                val repo = ready.repository
                val before = repo.restoreCommittedRun()
                fault.set(Fault.CANCEL_AFTER_WRITE)
                assertTrue(runCatching {
                    repo.dispatch(before.currentFacts.runId, ProgressEvent.TutorialCompleted)
                }.exceptionOrNull() is CancellationException)
                fault.set(error)
                val failed = repo.loadInitialData() as InitializationState.Error
                assertTrue(when (error) {
                    Fault.CORRUPT -> failed.cause is CorruptionException
                    Fault.CONFLICT -> failed.cause is ProgressStorageConflictException
                    else -> false
                })
                fault.set(Fault.NONE)
                assertFalse(saves.retryLocalSave(ready))
                saves.select(session)
                assertSame(failed, repo.initializationState.value)
                val disk = repo.readBackupSnapshot()
                assertEquals(before.currentFacts.runId, disk.currentFacts.runId)
                assertEquals(before.revision + 1, disk.revision)
            } finally {
                saves.close()
            }
        }
    }

    private fun savesWithFault(fault: AtomicReference<Fault>): AccountLocalSaves {
        return AccountLocalSaves(folder.newFolder()) { file, scope ->
            val real = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by real {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    return when (fault.get()) {
                        Fault.NONE -> real.updateData(transform)
                        Fault.CANCEL_AFTER_WRITE -> {
                            real.updateData(transform)
                            throw CancellationException("Fixture lost the write acknowledgement")
                        }
                        Fault.READ_IO -> throw IOException("Fixture could not read the save")
                        Fault.CORRUPT -> throw CorruptionException("Fixture could not decode the save")
                        Fault.CONFLICT -> throw ProgressStorageConflictException()
                    }
                }
            })
        }
    }
}
