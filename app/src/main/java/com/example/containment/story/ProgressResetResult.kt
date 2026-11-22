package com.example.containment.story

/** Result of a New Game reset request. */
sealed interface ProgressResetResult {
    data object Success : ProgressResetResult

    data class DiskFailed(val cause: Throwable) : ProgressResetResult

    data object NotInitialized : ProgressResetResult

    data class Rejected(val reason: RunCommandRejection) : ProgressResetResult
}
