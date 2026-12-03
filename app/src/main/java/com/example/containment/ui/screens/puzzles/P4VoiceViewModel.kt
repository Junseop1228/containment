package com.example.containment.ui.screens.puzzles

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.speech.VoskSpeechRecognizer
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import kotlinx.coroutines.flow.StateFlow

class P4VoiceViewModel(application: Application) : AndroidViewModel(application) {
    val stateHolder = P4VoiceStateHolder(
        recognizer = VoskSpeechRecognizer(application),
        scope = viewModelScope
    )

    val state: StateFlow<P4VoiceUiState> = stateHolder.state

    private var completionBinding: Pair<AccountSaveState.Ready, String>? = null
    private var completionHolder: P4CompletionStateHolder? = null

    fun completionFor(saves: AccountLocalSaves, ready: AccountSaveState.Ready, runId: String): P4CompletionStateHolder {
        if (completionBinding?.first !== ready || completionBinding?.second != runId) {
            completionHolder?.pause()
            stateHolder.cancel(preserveSolved = false)
            completionBinding = ready to runId
            completionHolder = P4CompletionStateHolder(saves, ready, runId, viewModelScope)
        }
        return checkNotNull(completionHolder)
    }

    override fun onCleared() {
        super.onCleared()
        completionHolder?.pause()
        stateHolder.cancel()
    }
}
