package com.example.containment.ui

import com.example.containment.speech.SpeechRecognitionResult
import com.example.containment.judge.P4AnswerJudge
import com.example.containment.judge.P4AnswerResult
import com.example.containment.speech.SpeechRecognizerPort
import com.example.containment.ui.screens.puzzles.P4VoiceStateHolder
import com.example.containment.ui.screens.puzzles.P4VoiceUiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class P4VoiceStateHolderTest {

    private fun solved() = P4VoiceUiState.Solved(
        P4AnswerJudge().evaluate(listOf("remember our days")) as P4AnswerResult.Match,
    )

    private class FakeSpeechRecognizer : SpeechRecognizerPort {
        var resultToReturn: SpeechRecognitionResult = SpeechRecognitionResult.NoSpeech
        var callCount = 0
        var isCancelled = false

        override suspend fun listenOnce(): SpeechRecognitionResult {
            callCount++
            return resultToReturn
        }

        override fun cancel() {
            isCancelled = true
        }
    }

    @Test
    fun noPermissionTransitionsToPermissionRequiredAndRecognizerNeverCalled() = runBlocking {
        val fakeRecognizer = FakeSpeechRecognizer()
        val stateHolder = P4VoiceStateHolder(
            recognizer = fakeRecognizer,
            scope = this
        )

        stateHolder.startListening(hasPermission = false)

        assertEquals(P4VoiceUiState.PermissionRequired, stateHolder.state.value)
        assertEquals(0, fakeRecognizer.callCount)
    }

    @Test
    fun rememberOurDaysLeadsToSolvedAndSubsequentStartListeningIgnored() = runBlocking {
        val fakeRecognizer = FakeSpeechRecognizer()
        fakeRecognizer.resultToReturn = SpeechRecognitionResult.Hypotheses(listOf("remember our days"))
        val stateHolder = P4VoiceStateHolder(
            recognizer = fakeRecognizer,
            scope = this
        )

        stateHolder.startListening(hasPermission = true)
        yield()

        assertEquals(solved(), stateHolder.state.value)
        assertEquals(1, fakeRecognizer.callCount)

        // Second call while Solved should be ignored
        fakeRecognizer.resultToReturn = SpeechRecognitionResult.Hypotheses(listOf("something else"))
        stateHolder.startListening(hasPermission = true)
        yield()

        assertEquals(solved(), stateHolder.state.value)
        assertEquals(1, fakeRecognizer.callCount)
    }

    @Test
    fun rememberDaysLeadsToCloseAndHelloWorldLeadsToNoMatch() = runBlocking {
        val fakeRecognizer = FakeSpeechRecognizer()
        fakeRecognizer.resultToReturn = SpeechRecognitionResult.Hypotheses(listOf("remember days"))
        val stateHolder = P4VoiceStateHolder(
            recognizer = fakeRecognizer,
            scope = this
        )

        stateHolder.startListening(hasPermission = true)
        yield()
        assertEquals(P4VoiceUiState.Close("remember days"), stateHolder.state.value)

        fakeRecognizer.resultToReturn = SpeechRecognitionResult.Hypotheses(listOf("hello world"))
        stateHolder.startListening(hasPermission = true)
        yield()
        assertEquals(P4VoiceUiState.NoMatch("hello world"), stateHolder.state.value)
    }

    @Test
    fun noSpeechAndFailedMapToTheirOwnStatesAndRetryWorks() = runBlocking {
        val fakeRecognizer = FakeSpeechRecognizer()
        fakeRecognizer.resultToReturn = SpeechRecognitionResult.NoSpeech
        val stateHolder = P4VoiceStateHolder(
            recognizer = fakeRecognizer,
            scope = this
        )

        stateHolder.startListening(hasPermission = true)
        yield()
        assertEquals(P4VoiceUiState.NoSpeech, stateHolder.state.value)

        fakeRecognizer.resultToReturn = SpeechRecognitionResult.Failed("Engine error")
        stateHolder.startListening(hasPermission = true)
        yield()
        assertEquals(P4VoiceUiState.Failed("Engine error"), stateHolder.state.value)

        fakeRecognizer.resultToReturn = SpeechRecognitionResult.Hypotheses(listOf("remember our days"))
        stateHolder.startListening(hasPermission = true)
        yield()
        assertEquals(solved(), stateHolder.state.value)
    }

    @Test
    fun cancelWhileListeningTransitionsToIdle() = runBlocking {
        val deferred = CompletableDeferred<SpeechRecognitionResult>()
        val suspendingRecognizer = object : SpeechRecognizerPort {
            var isCancelled = false
            override suspend fun listenOnce(): SpeechRecognitionResult = deferred.await()
            override fun cancel() { isCancelled = true }
        }
        val stateHolder = P4VoiceStateHolder(
            recognizer = suspendingRecognizer,
            scope = this
        )

        stateHolder.startListening(hasPermission = true)
        assertEquals(P4VoiceUiState.Listening, stateHolder.state.value)

        stateHolder.cancel()
        assertEquals(P4VoiceUiState.Idle, stateHolder.state.value)
        assertTrue(suspendingRecognizer.isCancelled)
    }

    @Test
    fun onPermissionResultHandling() = runBlocking {
        val fakeRecognizer = FakeSpeechRecognizer()
        fakeRecognizer.resultToReturn = SpeechRecognitionResult.Hypotheses(listOf("remember our days"))
        val stateHolder = P4VoiceStateHolder(
            recognizer = fakeRecognizer,
            scope = this
        )

        // Not granted, with rationale
        stateHolder.onPermissionResult(granted = false, shouldShowRationale = true)
        assertEquals(P4VoiceUiState.PermissionRequired, stateHolder.state.value)

        // Not granted, without rationale
        stateHolder.onPermissionResult(granted = false, shouldShowRationale = false)
        assertEquals(P4VoiceUiState.PermissionPermanentlyDenied, stateHolder.state.value)

        // Granted
        stateHolder.onPermissionResult(granted = true, shouldShowRationale = false)
        yield()
        assertEquals(solved(), stateHolder.state.value)
    }
}
