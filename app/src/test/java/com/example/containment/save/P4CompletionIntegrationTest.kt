package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.judge.P4AnswerJudge
import com.example.containment.judge.P4AnswerResult
import com.example.containment.story.AccountEndingConditions
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.FinalChoice
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressEventResult
import com.example.containment.story.PuzzleId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunProgressCodec
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class P4CompletionIntegrationTest {
    @get:Rule val directory = TemporaryFolder()

    private val alice = SaveSession("p4-test-alice", development = false)
    private val bob = SaveSession("p4-test-bob", development = false)
    private val judge = P4AnswerJudge()
    private val correct = judge.evaluate(listOf(judge.config.answerPhrase)) as P4AnswerResult.Match

    @Test
    fun onlyVerifiedAnswerAfterThirdRecordCommitsAndDuplicatesKeepRevision() = runBlocking {
        val saves = AccountLocalSaves(directory.newFolder())
        try {
            val ready = saves.ready(alice)
            val repo = ready.repository
            val runId = repo.restoreCommittedRun().currentFacts.runId
            assertNull(saves.beginP4Completion(ready, runId, MutableStateFlow(true)))
            repo.playThroughRequiredRecordsAndChoices(runId, stopBeforeP4 = true)
            val request = saves.request(ready, runId)
            val before = repo.restoreCommittedRun()

            val invalid = RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST)
            for (result in listOf(
                P4AnswerResult.Empty,
                judge.evaluate(listOf("remember")),
                judge.evaluate(listOf("remember our")),
                P4AnswerResult.Match(1.0, "unrelated answer"),
            )) {
                assertEquals(invalid, saves.confirmP4Completion(request, result))
            }
            val raw = ProgressEvent.PuzzleSucceeded(PuzzleId.P4_VOICE)
            assertEquals(ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.VERIFIED_ANSWER_REQUIRED),
                repo.dispatch(runId, raw))
            assertEquals(before.revision, repo.restoreCommittedRun().revision)
            assertFalse(repo.isWipEventSaved(runId, raw))

            val committed = saves.confirmP4Completion(request, correct) as RunCommandResult.Committed
            assertFalse(committed.duplicate)
            assertTrue(repo.isWipEventSaved(runId, raw))
            assertEquals(before.revision + 1, committed.progress.revision)
            assertEquals(before.currentFacts.wip.pendingMessages, committed.progress.currentFacts.wip.pendingMessages)
            val duplicate = saves.confirmP4Completion(request, correct) as RunCommandResult.Committed
            assertTrue(duplicate.duplicate)
            assertEquals(committed.progress.revision, duplicate.progress.revision)
        } finally {
            saves.close()
        }
    }

    @Test
    fun screenExitNewGameAndAccountSwitchRejectLateMatches() = runBlocking {
        val saves = AccountLocalSaves(directory.newFolder())
        try {
            val ready = saves.ready(alice)
            val runId = ready.repository.restoreCommittedRun().currentFacts.runId
            ready.repository.playThroughRequiredRecordsAndChoices(runId, stopBeforeP4 = true)
            val entry = MutableStateFlow(true)
            val exited = checkNotNull(saves.beginP4Completion(ready, runId, entry))
            val oldRun = saves.request(ready, runId)
            entry.value = false
            val inactive = RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
            assertEquals(inactive, saves.confirmP4Completion(exited, correct))

            assertTrue(ready.repository.execute(RunCommand.Start("start-p4", runId, "next")) is RunCommandResult.Committed)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN),
                saves.confirmP4Completion(oldRun, correct))
            ready.repository.playThroughRequiredRecordsAndChoices("next", stopBeforeP4 = true)
            val previousAccount = saves.request(ready, "next")
            val other = saves.ready(bob)
            assertEquals(inactive, saves.confirmP4Completion(previousAccount, correct))
            assertFalse(other.repository.restoreCommittedRun().currentFacts.wip.progress.p4Completed)
            val relogged = saves.ready(alice)
            assertEquals(inactive, saves.confirmP4Completion(previousAccount, correct))
            assertFalse(relogged.repository.restoreCommittedRun().currentFacts.wip.progress.p4Completed)
        } finally {
            saves.close()
        }
    }

    @Test
    fun failedWritePublishesNothingAndSameMatchCanRetry() = runBlocking {
        val failNext = AtomicBoolean(false)
        val saves = AccountLocalSaves(directory.newFolder()) { file, scope ->
            val disk = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by disk {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext.compareAndSet(true, false)) throw IOException("P4 write failed")
                    return disk.updateData(transform)
                }
            })
        }
        try {
            val ready = saves.ready(alice)
            val repo = ready.repository
            val runId = repo.restoreCommittedRun().currentFacts.runId
            repo.playThroughRequiredRecordsAndChoices(runId, stopBeforeP4 = true)
            val request = saves.request(ready, runId)
            val before = repo.committedRevision.value
            failNext.set(true)
            assertTrue(saves.confirmP4Completion(request, correct) is RunCommandResult.SaveFailed)
            assertEquals(before, repo.committedRevision.value)
            assertFalse(checkNotNull(repo.runProgress.value).currentFacts.wip.progress.p4Completed)
            assertTrue(saves.confirmP4Completion(request, correct) is RunCommandResult.Committed)
            assertTrue(repo.restoreCommittedRun().currentFacts.wip.progress.p4Completed)
        } finally {
            saves.close()
        }
    }

    @Test
    fun v7RestoreV8RestartAndNewGameKeepAccountEvidenceAndArchivedRun() = runBlocking {
        val folder = directory.newFolder()
        var archived: Map<String, Map<String, Any?>> = emptyMap()
        var runId = ""
        val saves = AccountLocalSaves(folder)
        try {
            val ready = saves.ready(alice)
            val repo = ready.repository
            runId = repo.restoreCommittedRun().currentFacts.runId
            repo.playThroughRequiredRecordsAndChoices(runId, stopBeforeP4 = true)
            val weather = checkNotNull(saves.beginOptionalTask(ready, OptionalRunTask.WEATHER))
            assertTrue(saves.confirmOptionalTask(weather) is RunCommandResult.Committed)
            val before = repo.restoreCommittedRun()
            val wireV7 = com.example.containment.story.HistoricalRunFixtures.v7(before)
            val legacy = RunProgressCodec.decode(wireV7)
            assertEquals(RunProgressMapping.store(before), RunProgressMapping.store(legacy))
            assertFalse(legacy.currentFacts.wip.progress.p4Completed)
            val source = BackupSource(alice.uid, ready.owner.id, "fixture")
            val baseline = GameBackupPayload(source, legacy)
            assertEquals(7L, baseline.current["local_schema_version"])
            assertFalse("p4_completed" in (baseline.current["active_facts"] as Map<*, *>))
            assertEquals(baseline.current, GameBackupPayload(source, before).current)

            assertTrue(saves.confirmP4Completion(saves.request(ready, runId), correct) is RunCommandResult.Committed)
            val current = GameBackupPayload(source, repo.restoreCommittedRun()).current
            assertEquals(7L, current["local_schema_version"])
            assertEquals(true, (current["active_facts"] as Map<*, *>)["p4_completed"])
            assertEquals(ProgressEventResult.Applied, repo.dispatch(runId, ProgressEvent.P4ResultViewed))
            assertTrue(repo.execute(RunCommand.Choose(runId, com.example.containment.story.DialogueId.D5,
                com.example.containment.story.ChoiceId.A)) is RunCommandResult.Committed)
            assertTrue(repo.execute(RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS))
                is RunCommandResult.Committed)
            assertTrue(repo.execute(RunCommand.SelectFinal(runId, FinalChoice.RESET)) is RunCommandResult.Committed)
            val operation = checkNotNull(saves.beginFinalOperation(ready, runId, FinalChoice.RESET))
            assertTrue(saves.confirmFinalOperation(operation, 123L) is RunCommandResult.Committed)
            archived = GameBackupPayload(source, repo.restoreCommittedRun()).history
            assertEquals(true, (archived.getValue(runId)["facts"] as Map<*, *>)["p4_completed"])
        } finally {
            saves.close()
        }

        val reopened = AccountLocalSaves(folder)
        try {
            val ready = reopened.ready(alice)
            val repo = ready.repository
            assertTrue(repo.restoreCommittedRun().currentFacts.wip.progress.p4Completed)
            assertTrue(repo.execute(RunCommand.Start("next-p4", runId, "next")) is RunCommandResult.Committed)
            val next = repo.restoreCommittedRun()
            assertFalse(next.currentFacts.wip.progress.p4Completed)
            assertEquals(AccountEndingConditions(weatherClueOwned = true), next.accountEvidence)
            assertTrue(next.completedRuns.getValue(runId).facts.wip.progress.p4Completed)
            assertEquals(archived, GameBackupPayload(BackupSource(alice.uid, ready.owner.id, "fixture"), next).history)
        } finally {
            reopened.close()
        }
    }

    private suspend fun AccountLocalSaves.ready(session: SaveSession): AccountSaveState.Ready {
        select(session)
        return state.value as AccountSaveState.Ready
    }

    private fun AccountLocalSaves.request(ready: AccountSaveState.Ready, runId: String): P4CompletionRequest =
        checkNotNull(beginP4Completion(ready, runId, MutableStateFlow(true)))
}
