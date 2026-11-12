package com.example.containment.story

/** Input only from a trusted integration owner after validation, not an external API client. */
enum class VerifiedRunCondition { WEATHER_CLUE, OTHER_RECORD_LINKED, LOCATION_TASK, REQUIRED_PROGRESS }

sealed interface RunCommand {
    val expectedRunId: String

    data class Choose(
        override val expectedRunId: String, val dialogue: DialogueId, val choice: ChoiceId,
    ) : RunCommand
    data class Special(
        override val expectedRunId: String, val choice: SpecialChoice,
    ) : RunCommand
    data class ConfirmCondition(
        override val expectedRunId: String, val condition: VerifiedRunCondition,
    ) : RunCommand
    data class SelectFinal(
        override val expectedRunId: String, val choice: FinalChoice,
    ) : RunCommand
    /** Confirms a real final operation. Timestamp is supplied once and reused on retry. */
    data class Complete(
        override val expectedRunId: String, val choice: FinalChoice, val completedAtMillis: Long,
    ) : RunCommand
    data class Start(
        val requestId: String, override val expectedRunId: String, val newRunId: String,
    ) : RunCommand
}

enum class RunCommandRejection {
    NOT_INITIALIZED, WRONG_RUN, COMPLETED, PENDING_SAVE, CONFLICT, PREREQUISITES,
    INVALID_REQUEST, STORAGE_VALIDATION, RECOVERY_REQUIRED,
}

sealed interface RunCommandResult {
    data class Committed(val progress: RunProgress, val duplicate: Boolean = false) : RunCommandResult
    data class Rejected(val reason: RunCommandRejection) : RunCommandResult
    data class SaveFailed(val cause: java.io.IOException) : RunCommandResult
    data class ValidationFailed(val cause: Throwable) : RunCommandResult
}
