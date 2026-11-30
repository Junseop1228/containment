package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.navigation.FinalOperationFlow
import com.example.containment.story.ChatScore
import com.example.containment.story.CompletedRun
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

            val flow = FinalOperationFlow(saves, ready, runId) { saves.state.value === ready }
            flow.prepare(FinalChoice.RESET)
            val request = checkNotNull(flow.request)
            val before = repository.restoreCommittedRun()
            failNext = true
            flow.confirm(request, 10)
            assertNull(flow.result)
            flow.deliver { error("Failed save must not navigate") }
            assertEquals(before.revision, repository.committedRevision.value)
            val failed = checkNotNull(repository.runProgress.value)
            assertFalse(failed.currentFacts.evidence.finalOperationCompleted)
            assertTrue(failed.completedRuns.isEmpty())

            assertTrue(flow.canRetrySave)
            flow.confirm(request, 11)
            assertNull(flow.result)
            assertTrue(flow.canRetrySave)
            flow.retrySave()
            assertFalse(flow.canRetrySave)
            val delivered = mutableListOf<CompletedRun>()
            flow.deliver { delivered.add(it) }
            val saved = repository.restoreCommittedRun()
            assertDisplayed(saved.completedRuns.getValue(runId), delivered.single())
            assertEquals(before.revision + 1, saved.revision)
            assertEquals(10L, saved.completedRuns.getValue(runId).completedAtMillis)
            assertTrue(saved.currentFacts.evidence.finalOperationCompleted)
        } finally {
            saves.close()
        }
    }

    @Test fun navigationUsesCommittedEndingAndDeliversOnce() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = saves.ready(accountA)
            val repository = ready.repository
            val runId = repository.restoreCommittedRun().currentFacts.runId
            val flow = FinalOperationFlow(saves, ready, runId) { saves.state.value === ready }

            flow.prepare(FinalChoice.RESET)
            assertNull(flow.request)
            repository.playThroughRequiredRecordsAndChoices(runId)
            flow.prepare(FinalChoice.RESET)
            val request = checkNotNull(flow.request)
            val committedChoice = repository.restoreCommittedRun().currentFacts
            assertTrue(committedChoice.evidence.requiredProgressCompleted)
            assertEquals(FinalChoice.RESET, committedChoice.finalChoice)
            assertFalse(committedChoice.evidence.finalOperationCompleted)

            flow.confirm(request, 12L)
            flow.confirm(request, 13L)
            val delivered = mutableListOf<CompletedRun>()
            flow.deliver { false }
            repeat(2) { flow.deliver { delivered.add(it) } }

            val stored = repository.restoreCommittedRun().completedRuns.getValue(runId)
            assertDisplayed(stored, delivered.single())
            assertEquals(EndingId.LAST_WORDS, stored.ending)
            assertEquals(ChatScore(trust = 7, control = 10), stored.score)
            assertEquals(12L, stored.completedAtMillis)
        } finally {
            saves.close()
        }
    }

    @Test fun navigationRejectsOldOperationAndStaleCommittedResult() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = saves.ready(accountA)
            val runId = prepare(ready)
            val flow = FinalOperationFlow(saves, ready, runId) { saves.state.value === ready }
            flow.prepare(FinalChoice.RESET)
            val oldOperation = checkNotNull(flow.request)
            flow.cancel()
            flow.prepare(FinalChoice.RESET)
            val currentOperation = checkNotNull(flow.request)
            flow.confirm(oldOperation, 1L)
            flow.deliver { error("Canceled operation must not navigate") }
            assertNull(flow.result)

            flow.confirm(currentOperation, 2L)
            assertEquals(2L, flow.result?.completedAtMillis)
            assertCommitted(ready.repository.execute(RunCommand.Start("new-run", runId, "next")))
            flow.deliver { error("Previous run must not navigate") }
            saves.select(null)
            flow.deliver { error("Previous session must not navigate") }
        } finally {
            saves.close()
        }
    }

    private fun assertDisplayed(stored: CompletedRun, delivered: CompletedRun) {
        assertEquals(stored.facts.runId, delivered.facts.runId)
        assertEquals(stored.ending, delivered.ending)
        assertEquals(stored.score, delivered.score)
        assertEquals(stored.completedAtMillis, delivered.completedAtMillis)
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
