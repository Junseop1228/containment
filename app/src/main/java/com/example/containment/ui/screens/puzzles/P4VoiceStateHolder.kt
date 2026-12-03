package com.example.containment.ui.screens.puzzles

import com.example.containment.judge.P4AnswerJudge
import com.example.containment.judge.P4AnswerResult
import com.example.containment.speech.SpeechRecognitionResult
import com.example.containment.speech.SpeechRecognizerPort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface P4VoiceUiState {
    data object Idle : P4VoiceUiState
    data object PermissionRequired : P4VoiceUiState
    data object PermissionPermanentlyDenied : P4VoiceUiState
    data object Listening : P4VoiceUiState
    data class Close(val heard: String) : P4VoiceUiState
    data class NoMatch(val heard: String) : P4VoiceUiState
    data object NoSpeech : P4VoiceUiState
    data class Failed(val message: String) : P4VoiceUiState
    data class Solved(val match: P4AnswerResult.Match) : P4VoiceUiState
}

class P4VoiceStateHolder(
    private val recognizer: SpeechRecognizerPort,
    private val judge: P4AnswerJudge = P4AnswerJudge(),
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<P4VoiceUiState>(P4VoiceUiState.Idle)
    val state: StateFlow<P4VoiceUiState> = _state.asStateFlow()

    private var listeningJob: Job? = null

    fun startListening(hasPermission: Boolean) {
        val current = _state.value
        if (current is P4VoiceUiState.Listening || current is P4VoiceUiState.Solved) {
            return
        }

        if (!hasPermission) {
            _state.value = P4VoiceUiState.PermissionRequired
            return
        }

        _state.value = P4VoiceUiState.Listening
        listeningJob = scope.launch {
            try {
                val result = recognizer.listenOnce()
                handleResult(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = P4VoiceUiState.Failed(e.message ?: "Recognition error")
            }
        }
    }

    private fun handleResult(result: SpeechRecognitionResult) {
        when (result) {
            is SpeechRecognitionResult.Hypotheses -> {
                when (val eval = judge.evaluate(result.texts)) {
                    is P4AnswerResult.Match -> _state.value = P4VoiceUiState.Solved(eval)
                    is P4AnswerResult.Close -> _state.value = P4VoiceUiState.Close(eval.hypothesis)
                    is P4AnswerResult.NoMatch -> _state.value = P4VoiceUiState.NoMatch(eval.hypothesis)
                    is P4AnswerResult.Empty -> _state.value = P4VoiceUiState.NoSpeech
                }
            }
            is SpeechRecognitionResult.NoSpeech -> {
                _state.value = P4VoiceUiState.NoSpeech
            }
            is SpeechRecognitionResult.Failed -> {
                _state.value = P4VoiceUiState.Failed(result.message)
            }
        }
    }

    fun onPermissionResult(granted: Boolean, shouldShowRationale: Boolean) {
        if (_state.value is P4VoiceUiState.Solved) return

        if (granted) {
            startListening(true)
        } else if (shouldShowRationale) {
            _state.value = P4VoiceUiState.PermissionRequired
        } else {
            _state.value = P4VoiceUiState.PermissionPermanentlyDenied
        }
    }

    fun cancel(preserveSolved: Boolean = true) {
        listeningJob?.cancel()
        listeningJob = null
        recognizer.cancel()
        if (!preserveSolved || _state.value !is P4VoiceUiState.Solved) {
            _state.value = P4VoiceUiState.Idle
        }
    }
}
