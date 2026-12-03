package com.example.containment.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.judge.P4AnswerJudge
import com.example.containment.judge.P4AnswerResult
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.save.SaveSession
import com.example.containment.speech.SpeechRecognitionResult
import com.example.containment.speech.SpeechRecognizerPort
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import com.example.containment.ui.screens.puzzles.P4CompletionStateHolder
import com.example.containment.ui.screens.puzzles.P4CompletionUiState
import com.example.containment.ui.screens.puzzles.P4VoiceStateHolder
import com.example.containment.ui.screens.puzzles.P4VoiceUiState
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class P4CompletionUiFlowTest {
    @get:Rule val directory = TemporaryFolder()
    private val match = P4AnswerJudge().evaluate(listOf("remember our days")) as P4AnswerResult.Match

    @Test
    fun recognizedMatchCommitsThroughAccountBoundaryAndDuplicateSubmissionDoesNotWriteAgain() = runBlocking<Unit> {
        val saves = AccountLocalSaves(directory.newFolder())
        try {
            val ready = saves.prepare()
            val repo = ready.repository
            val runId = repo.restoreCommittedRun().currentFacts.runId
            val before = repo.restoreCommittedRun().revision
            val completion = P4CompletionStateHolder(saves, ready, runId, this)
            var text = "hello world"
            val recognizer = object : SpeechRecognizerPort {
                override suspend fun listenOnce() = SpeechRecognitionResult.Hypotheses(listOf(text))
                override fun cancel() = Unit
            }
            val voice = P4VoiceStateHolder(recognizer, scope = this)
            assertTrue(completion.beginAttempt())
            voice.startListening(true)
            yield()
            assertTrue(voice.state.value is P4VoiceUiState.NoMatch)
            assertFalse(repo.restoreCommittedRun().currentFacts.wip.progress.p4Completed)

            text = "remember our days"
            assertTrue(completion.beginAttempt())
            voice.startListening(true)
            yield()
            val solved = voice.state.value as P4VoiceUiState.Solved
            completion.submit(solved.match)
            assertEquals(P4CompletionUiState.Saved, completion.awaitResult())
            assertTrue(repo.restoreCommittedRun().currentFacts.wip.progress.p4Completed)
            assertEquals(before + 1, repo.restoreCommittedRun().revision)
            completion.submit(solved.match)
            assertFalse(completion.beginAttempt())
            assertEquals(before + 1, repo.restoreCommittedRun().revision)

            val reopened = P4CompletionStateHolder(saves, ready, runId, this)
            reopened.refreshSaved()
            withTimeout(5000) { reopened.state.first { it is P4CompletionUiState.Saved } }
        } finally {
            saves.close()
        }
    }

    @Test
    fun pausedAttemptRejectsLateMatchAndResumedRecognitionCanStartANewAttempt() = runBlocking {
        val saves = AccountLocalSaves(directory.newFolder())
        try {
            val ready = saves.prepare()
            val repo = ready.repository
            val runId = repo.restoreCommittedRun().currentFacts.runId
            val completion = P4CompletionStateHolder(saves, ready, runId, this)
            assertTrue(completion.beginAttempt())
            completion.pause()
            completion.submit(match)
            assertTrue(completion.awaitResult() is P4CompletionUiState.Failed)
            assertFalse(repo.restoreCommittedRun().currentFacts.wip.progress.p4Completed)

            assertTrue(completion.beginAttempt())
            completion.submit(match)
            assertEquals(P4CompletionUiState.Saved, completion.awaitResult())
        } finally {
            saves.close()
        }
    }

    @Test
    fun failedSaveRetainsMatchAndRetriesWithoutRecognizingAgain() = runBlocking {
        val failNext = AtomicBoolean(false)
        val saves = AccountLocalSaves(directory.newFolder()) { file, scope ->
            val disk = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by disk {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext.compareAndSet(true, false)) throw IOException("P4 UI save failure")
                    return disk.updateData(transform)
                }
            })
        }
        try {
            val ready = saves.prepare()
            val repo = ready.repository
            val runId = repo.restoreCommittedRun().currentFacts.runId
            val completion = P4CompletionStateHolder(saves, ready, runId, this)
            assertTrue(completion.beginAttempt())
            failNext.set(true)
            completion.submit(match)
            assertTrue(completion.awaitResult() is P4CompletionUiState.Failed)
            assertTrue(completion.canRetrySave)
            assertFalse(checkNotNull(repo.runProgress.value).currentFacts.wip.progress.p4Completed)
            completion.retry()
            assertEquals(P4CompletionUiState.Saved, completion.awaitResult())
            assertTrue(repo.restoreCommittedRun().currentFacts.wip.progress.p4Completed)
        } finally {
            saves.close()
        }
    }

    private suspend fun AccountLocalSaves.prepare(): AccountSaveState.Ready {
        select(SaveSession("p4-ui-test", development = false))
        val ready = state.value as AccountSaveState.Ready
        val runId = ready.repository.restoreCommittedRun().currentFacts.runId
        ready.repository.playThroughRequiredRecordsAndChoices(runId, stopBeforeP4 = true)
        return ready
    }

    private suspend fun P4CompletionStateHolder.awaitResult(): P4CompletionUiState =
        withTimeout(5000) { state.first { it !is P4CompletionUiState.Saving } }
}
