package com.example.containment.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.judge.P4AnswerJudge
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.save.SaveSession
import com.example.containment.story.*
import com.example.containment.ui.screens.puzzles.P4ScreenAccess
import com.example.containment.ui.screens.puzzles.P4ScreenAccessRules
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class P4ScreenAccessTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    private class WriteGate(val fail: Boolean = false) {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
    }

    @Test fun delayedCompletionFailedResultAndNotificationWritesKeepConfirmedScreenPermission() = runBlocking {
        val nextWrite = AtomicReference<WriteGate?>(null)
        val saves = AccountLocalSaves(folder.newFolder()) { file, scope ->
            val disk = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by disk {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    nextWrite.getAndSet(null)?.let { gate ->
                        gate.entered.complete(Unit)
                        gate.release.await()
                        if (gate.fail) throw IOException("delayed result save failure")
                    }
                    return disk.updateData(transform)
                }
            })
        }
        try {
            saves.select(SaveSession("p4-access-test", false))
            val ready = saves.state.value as AccountSaveState.Ready
            val repo = ready.repository
            val runId = repo.restoreCommittedRun().currentFacts.runId
            repo.playThroughRequiredRecordsAndChoices(runId, stopBeforeP4 = true)
            val beforeCompletion = repo.restoreCommittedRun()
            val active = MutableStateFlow(true)
            val request = checkNotNull(saves.beginP4Completion(ready, runId, active))
            val judge = P4AnswerJudge()
            val completionGate = WriteGate().also(nextWrite::set)
            val completing = async { saves.confirmP4Completion(request, judge.evaluate(listOf(judge.config.answerPhrase))) }
            withTimeout(5000) { completionGate.entered.await() }
            assertTrue(repo.saveStatus.value is SaveStatus.Saving)
            assertNotNull(repo.pendingSave.value)
            assertEquals(P4ScreenAccess.Allowed(false), P4ScreenAccessRules.evaluate(beforeCompletion, runId, true))
            assertEquals(P4ScreenAccess.Denied, P4ScreenAccessRules.evaluate(beforeCompletion, runId, true, resultScreen = true))
            completionGate.release.complete(Unit)
            assertTrue(completing.await() is RunCommandResult.Committed)
            val confirmedP4 = repo.restoreCommittedRun()
            assertEquals(P4ScreenAccess.Allowed(true), P4ScreenAccessRules.evaluate(confirmedP4, runId, true, resultScreen = true))

            val resultGate = WriteGate(fail = true).also(nextWrite::set)
            val viewing = async { saves.confirmDisplayedRecord(ready, runId, ProgressEvent.P4ResultViewed, active) }
            withTimeout(5000) { resultGate.entered.await() }
            assertTrue(repo.saveStatus.value is SaveStatus.Saving)
            assertTrue(repo.runProgress.value!!.currentFacts.wip.progress.p4ResultViewed)
            assertFalse(confirmedP4.currentFacts.wip.progress.p4ResultViewed)
            assertEquals(P4ScreenAccess.Allowed(true), P4ScreenAccessRules.evaluate(confirmedP4, runId, true, resultScreen = true))
            resultGate.release.complete(Unit)
            viewing.await()
            assertTrue(repo.saveStatus.value is SaveStatus.SaveFailed)
            assertEquals(P4ScreenAccess.Allowed(true), P4ScreenAccessRules.evaluate(confirmedP4, runId, true, resultScreen = true))

            val retryGate = WriteGate().also(nextWrite::set)
            val retrying = async { saves.confirmDisplayedRecord(ready, runId, ProgressEvent.P4ResultViewed, active) }
            withTimeout(5000) { retryGate.entered.await() }
            assertEquals(P4ScreenAccess.Allowed(true), P4ScreenAccessRules.evaluate(confirmedP4, runId, true, resultScreen = true))
            retryGate.release.complete(Unit)
            retrying.await()
            val confirmedResult = repo.restoreCommittedRun()
            assertTrue(confirmedResult.currentFacts.wip.progress.p4ResultViewed)

            val receiptGate = WriteGate().also(nextWrite::set)
            val receipt = async { saves.confirmNotificationShown(ready, runId, MessageId.FOURTH_UNKNOWN_MESSAGE, active) }
            withTimeout(5000) { receiptGate.entered.await() }
            assertNotNull(repo.pendingSave.value)
            assertEquals(P4ScreenAccess.Allowed(true), P4ScreenAccessRules.evaluate(confirmedResult, runId, true, resultScreen = true))
            receiptGate.release.complete(Unit)
            assertTrue(receipt.await() is RunCommandResult.Committed)
            assertTrue(repo.restoreCommittedRun().currentFacts.wip.pendingMessages.contains(MessageId.FOURTH_UNKNOWN_MESSAGE))

            assertTrue(repo.execute(RunCommand.Start("new-run", runId, "next")) is RunCommandResult.Committed)
            assertEquals(P4ScreenAccess.Denied, P4ScreenAccessRules.evaluate(confirmedResult, runId, false, resultScreen = true))
            assertEquals(P4ScreenAccess.Denied, P4ScreenAccessRules.evaluate(repo.restoreCommittedRun(), runId, true, resultScreen = true))
        } finally { saves.close() }
    }

    @Test fun initialUnconfirmedStateWaitsInsteadOfClosingTheScreen() {
        assertEquals(P4ScreenAccess.Waiting, P4ScreenAccessRules.evaluate(null, "run", true))
        assertEquals(P4ScreenAccess.Waiting, P4ScreenAccessRules.evaluate(null, "run", true, resultScreen = true))
        assertEquals(P4ScreenAccess.Denied, P4ScreenAccessRules.evaluate(null, "run", false))
    }
}
