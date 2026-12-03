package com.example.containment.story

/** Outcome of dispatching an event to the in-memory WIP store. */
sealed interface ProgressEventResult {
    data object Applied : ProgressEventResult

    data object IgnoredDuplicate : ProgressEventResult

    data class Rejected(val missingPrerequisite: Prerequisite) : ProgressEventResult

    enum class Prerequisite {
        NOT_INITIALIZED,
        TUTORIAL_COMPLETED,
        P1_COMPLETED,
        FIRST_RECORD_VIEWED,
        P2_COMPLETED,
        SECOND_RECORD_VIEWED,
        P3_COMPLETED,
        THIRD_RECORD_VIEWED,
        P4_COMPLETED,
        D4_CONFIRMED,
        WRONG_RUN,
        RUN_COMPLETED,
        PENDING_SAVE,
        STORAGE_VALIDATION,
        VERIFIED_ANSWER_REQUIRED,
    }
}
