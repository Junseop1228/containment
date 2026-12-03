package com.example.containment.ui.screens.puzzles

import com.example.containment.judge.P4AnswerResult
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.save.P4CompletionRequest
import com.example.containment.story.ProgressEvent
import com.example.containment.story.PuzzleId
import com.example.containment.story.RunCommandResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface P4CompletionUiState {
    data object Idle : P4CompletionUiState
    data object Saving : P4CompletionUiState
    data object Saved : P4CompletionUiState
    data class Failed(val message: String) : P4CompletionUiState
}

/** Keeps a judge result and save retry bound to the account, run and listening attempt. */
class P4CompletionStateHolder(
    private val saves: AccountLocalSaves,
    private val ready: AccountSaveState.Ready,
    private val runId: String,
    private val scope: CoroutineScope,
) {
    private class Attempt(val active: MutableStateFlow<Boolean>, val request: P4CompletionRequest) {
        var match: P4AnswerResult.Match? = null
    }

    private val mutableState = MutableStateFlow<P4CompletionUiState>(P4CompletionUiState.Idle)
    val state = mutableState.asStateFlow()
    private var attempt: Attempt? = null
    val canRetrySave: Boolean get() = attempt?.let { it.active.value && it.match != null } == true

    /** Called only while resumed, immediately before starting recognition. */
    fun beginAttempt(): Boolean {
        if (mutableState.value is P4CompletionUiState.Saving ||
            mutableState.value is P4CompletionUiState.Saved
        ) return false
        pause()
        val active = MutableStateFlow(true)
        val request = saves.beginP4Completion(ready, runId, active)
        if (request == null) {
            active.value = false
            mutableState.value = P4CompletionUiState.Failed("Could not start voice verification. Return Home and retry.")
            return false
        }
        attempt = Attempt(active, request)
        mutableState.value = P4CompletionUiState.Idle
        return true
    }

    /** The original Match object is retained for a failed write's retry. */
    fun submit(match: P4AnswerResult.Match) {
        val current = attempt ?: return
        if (current.match != null) return
        current.match = match
        save(current)
    }

    fun retry() {
        val current = attempt ?: return
        if (mutableState.value !is P4CompletionUiState.Failed || current.match == null) return
        save(current)
    }

    private fun save(current: Attempt) {
        if (mutableState.value is P4CompletionUiState.Saving ||
            mutableState.value is P4CompletionUiState.Saved
        ) return
        val match = current.match ?: return
        mutableState.value = P4CompletionUiState.Saving
        scope.launch {
            try {
                val result = saves.confirmP4Completion(current.request, match)
                mutableState.value = when (result) {
                    is RunCommandResult.Committed -> P4CompletionUiState.Saved
                    is RunCommandResult.SaveFailed -> P4CompletionUiState.Failed("Progress could not be saved. Please retry.")
                    is RunCommandResult.ValidationFailed -> P4CompletionUiState.Failed("The saved game could not be verified.")
                    is RunCommandResult.Rejected -> {
                        if (isSaved()) P4CompletionUiState.Saved
                        else P4CompletionUiState.Failed("This voice attempt is no longer active. Try speaking again.")
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.value = P4CompletionUiState.Failed("Progress could not be saved. Please retry.")
            }
        }
    }

    /** Never reactivate an old attempt after pause, exit or another listening attempt. */
    fun pause() {
        attempt?.active?.value = false
    }

    /** Also settles a write whose UI await was interrupted by pause or rotation. */
    fun refreshSaved() {
        scope.launch {
            try {
                if (isSaved()) mutableState.value = P4CompletionUiState.Saved
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Keep a failed save and its retry visible; a read failure cannot imply success.
            }
        }
    }

    private suspend fun isSaved(): Boolean = saves.state.value === ready &&
        ready.repository.isWipEventSaved(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P4_VOICE)) &&
        saves.state.value === ready
}
