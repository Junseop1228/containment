package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.story.ChatScore
import com.example.containment.story.CurrentRun
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.EndingId
import com.example.containment.story.FinalChoice
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class FinalOperationSaveTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    private val accountA = SaveSession("test-A", development = false)
    private val accountB = SaveSession("test-B", development = false)

    @Test fun completionAndDuplicatePreserveTheSameResultOnReopen() = runBlocking {
        val directory = folder.newFolder()
        val saves = AccountLocalSaves(directory)
        val runId: String
        try {
            val ready = saves.ready(accountA)
            val repository = ready.repository
            runId = repository.restoreCommittedRun().currentFacts.runId
            assertNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
            repository.playThroughRequiredRecordsAndChoices(runId)
            assertNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
            assertCommitted(repository.execute(RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS)))
            assertNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
            assertCommitted(repository.execute(RunCommand.SelectFinal(runId, FinalChoice.RESET)))
            assertNull(saves.beginFinalOperation(ready, runId, FinalChoice.RELEASE))

            val request = checkNotNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
            val before = repository.restoreCommittedRun()
            assertFalse(before.currentFacts.evidence.finalOperationCompleted)
            val committed = saves.confirmFinalOperation(request, 1234L) as RunCommandResult.Committed
            assertFalse(committed.duplicate)
            assertEquals(before.revision + 1, committed.progress.revision)
            val duplicate = saves.confirmFinalOperation(request, 5678L) as RunCommandResult.Committed
            assertTrue(duplicate.duplicate)
            assertEquals(committed.progress.revision, duplicate.progress.revision)
            assertEquals(committed.progress.completedRuns, duplicate.progress.completedRuns)
            assertNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
        } finally {
            saves.close()
        }
        val reopened = AccountLocalSaves(directory)
        try {
            val saved = reopened.ready(accountA).repository.restoreCommittedRun()
            assertEquals(CurrentRun.Completed(runId), saved.current)
            assertEquals(setOf(runId), saved.completedRuns.keys)
            val result = saved.completedRuns.getValue(runId)
            assertEquals(runId, result.facts.runId)
            assertEquals(FinalChoice.RESET, result.facts.finalChoice)
            assertTrue(result.facts.evidence.finalOperationCompleted)
            assertEquals(ChatScore(trust = 7, control = 10), result.score)
            assertEquals(EndingId.LAST_WORDS, result.ending)
            assertEquals(1234L, result.completedAtMillis)
        } finally {
            reopened.close()
        }
    }

    @Test fun callbackCannotCompleteAfterUidChangesReloginOrNewGame() = runBlocking {
        var uid: String? = accountA.uid
        val saves = AccountLocalSaves(folder.newFolder(), authenticatedUid = { uid })
        try {
            val original = saves.ready(accountA)
            val runId = prepare(original)
            val oldSession = checkNotNull(saves.beginFinalOperation(original, runId, FinalChoice.RESET))
            val staleSession = RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
            uid = null
            assertEquals(staleSession, saves.confirmFinalOperation(oldSession, 1))
            saves.select(null)
            assertEquals(staleSession, saves.confirmFinalOperation(oldSession, 1))
            uid = accountB.uid
            val b = saves.ready(accountB)
            val before = b.repository.restoreCommittedRun()
            assertEquals(staleSession, saves.confirmFinalOperation(oldSession, 1))
            assertEquals(before.revision, b.repository.restoreCommittedRun().revision)
            assertTrue(b.repository.restoreCommittedRun().completedRuns.isEmpty())

            uid = accountA.uid
            val relogged = saves.ready(accountA)
            assertEquals(runId, relogged.repository.restoreCommittedRun().currentFacts.runId)
            assertEquals(staleSession, saves.confirmFinalOperation(oldSession, 1))
            val oldRun = checkNotNull(saves.beginFinalOperation(relogged, runId, FinalChoice.RESET))
            assertCommitted(relogged.repository.execute(RunCommand.Start("start", runId, "next")))
            val active = relogged.repository.restoreCommittedRun()
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN),
                saves.confirmFinalOperation(oldRun, 1))
            assertEquals(active.revision, relogged.repository.restoreCommittedRun().revision)
            assertTrue(relogged.repository.restoreCommittedRun().completedRuns.isEmpty())
        } finally {
            saves.close()
        }
    }

    @Test fun failedChoiceBlocksOperationAndFailedCompletionRetriesWithOriginalTimestamp() = runBlocking {
        var failNext = false
        val saves = AccountLocalSaves(folder.newFolder()) { file, scope ->
            val real = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by real {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext) {
                        failNext = false
                        throw IOException("Final write failed")
                    }
                    return real.updateData(transform)
                }
            })
        }
        try {
            val ready = saves.ready(accountA)
            val repository = ready.repository
            val runId = repository.restoreCommittedRun().currentFacts.runId
            repository.playThroughRequiredRecordsAndChoices(runId)
            assertCommitted(repository.execute(RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS)))
            val select = RunCommand.SelectFinal(runId, FinalChoice.RESET)
            failNext = true
            assertTrue(repository.execute(select) is RunCommandResult.SaveFailed)
            assertNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
            assertCommitted(repository.execute(select))

            val request = checkNotNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
            val before = repository.restoreCommittedRun()
            failNext = true
            assertTrue(saves.confirmFinalOperation(request, 10) is RunCommandResult.SaveFailed)
            assertEquals(before.revision, repository.committedRevision.value)
            val failed = checkNotNull(repository.runProgress.value)
            assertFalse(failed.currentFacts.evidence.finalOperationCompleted)
            assertTrue(failed.completedRuns.isEmpty())

            assertCommitted(saves.confirmFinalOperation(request, 11))
            val saved = repository.restoreCommittedRun()
            assertEquals(before.revision + 1, saved.revision)
            assertEquals(10L, saved.completedRuns.getValue(runId).completedAtMillis)
            assertTrue(saved.currentFacts.evidence.finalOperationCompleted)
        } finally {
            saves.close()
        }
    }

    private suspend fun prepare(ready: AccountSaveState.Ready): String {
        val repository = ready.repository
        val runId = repository.restoreCommittedRun().currentFacts.runId
        repository.playThroughRequiredRecordsAndChoices(runId)
        assertCommitted(repository.execute(RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS)))
        assertCommitted(repository.execute(RunCommand.SelectFinal(runId, FinalChoice.RESET)))
        return runId
    }

    private suspend fun AccountLocalSaves.ready(session: SaveSession): AccountSaveState.Ready {
        select(session)
        return state.value as AccountSaveState.Ready
    }

    private fun assertCommitted(result: RunCommandResult) {
        assertTrue(result is RunCommandResult.Committed)
    }
}
