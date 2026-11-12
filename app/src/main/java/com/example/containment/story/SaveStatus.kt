package com.example.containment.story

/** Read-only status of background save operations. */
sealed interface SaveStatus {
    data object Idle : SaveStatus

    data object Saving : SaveStatus

    data object Saved : SaveStatus

    data class SaveFailed(val cause: Throwable) : SaveStatus

    data class ValidationFailed(val cause: Throwable) : SaveStatus

    data object ReconciliationRequired : SaveStatus
}
