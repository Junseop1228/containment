package com.example.containment.ui.screens

import kotlinx.coroutines.flow.MutableStateFlow

/** Main-thread lifecycle owner; previously captured tokens can never be reactivated. */
class RecordEntryState {
    @Volatile var token = MutableStateFlow(false)
        private set

    fun resume(): MutableStateFlow<Boolean> {
        if (!token.value) token = MutableStateFlow(true)
        return token
    }

    fun pause() { token.value = false }
}
