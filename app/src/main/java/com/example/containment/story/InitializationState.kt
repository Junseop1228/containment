package com.example.containment.story

/** Initialization state of progress persistence and store. */
sealed interface InitializationState {
    data object Loading : InitializationState

    data class Ready(val snapshot: ProgressSnapshot) : InitializationState

    data class RecoveredFromCorruption(val snapshot: ProgressSnapshot) : InitializationState

    data class Error(val cause: Throwable) : InitializationState
}
