package com.example.containment.ui.screens.puzzles

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.speech.VoskSpeechRecognizer
import kotlinx.coroutines.flow.StateFlow

class P4VoiceViewModel(application: Application) : AndroidViewModel(application) {
    val stateHolder = P4VoiceStateHolder(
        recognizer = VoskSpeechRecognizer(application),
        scope = viewModelScope
    )

    val state: StateFlow<P4VoiceUiState> = stateHolder.state

    override fun onCleared() {
        super.onCleared()
        stateHolder.cancel()
    }
}
