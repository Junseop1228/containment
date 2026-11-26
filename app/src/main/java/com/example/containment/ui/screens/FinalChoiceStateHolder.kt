package com.example.containment.ui.screens

import com.example.containment.story.CurrentRun
import com.example.containment.story.FinalChoice
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.VerifiedRunCondition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface FinalChoiceUiStatus {
    data object Idle : FinalChoiceUiStatus
    data object Executing : FinalChoiceUiStatus
    data class Selected(val choice: FinalChoice) : FinalChoiceUiStatus
    data object Completed : FinalChoiceUiStatus
    data class Failed(val message: String) : FinalChoiceUiStatus
}

/**
 * Manages the final choice UI state and execution sequence.
 * Tapping a direction on FinalChoiceScreen ONLY sets tentative UI selection.
 * Only real operation completion dispatches SelectFinal and Complete in sequence.
 * Locked runId, choice, and timestamp are preserved across retries.
 */
class FinalChoiceStateHolder(
    private val repository: ProgressRepository,
    val runId: String,
) {
    private val mutableStatus = MutableStateFlow<FinalChoiceUiStatus>(FinalChoiceUiStatus.Idle)
    val status = mutableStatus.asStateFlow()

    private var activeOperationRunId: String? = null
    private var activeChoice: FinalChoice? = null
    private var activeTimestampMillis: Long? = null

    fun isCurrentRun(): Boolean = repository.runProgress.value?.let {
        it.currentFacts.runId == runId
    } == true

    /**
     * Tentatively selects a choice in the UI without modifying persistent save state.
     * Allows navigating back to choose a different direction before operation completion.
     */
    fun selectTentativeChoice(choice: FinalChoice) {
        mutableStatus.value = FinalChoiceUiStatus.Selected(choice)
    }

    /**
     * Confirms the real physical final operation for the chosen direction.
     * Executes ConfirmCondition(REQUIRED_PROGRESS), SelectFinal, then Complete in sequence.
     * Locks and reuses runId, choice, and timestamp across retries for idempotent execution.
     */
    suspend fun completeChoiceOperation(
        choice: FinalChoice,
        timestampMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val currentStatus = mutableStatus.value
        if (currentStatus is FinalChoiceUiStatus.Executing ||
            !mutableStatus.compareAndSet(currentStatus, FinalChoiceUiStatus.Executing)
        ) {
            return false
        }

        try {
            val currentRunProgress = repository.runProgress.value
            val activeRunId = currentRunProgress?.currentFacts?.runId ?: runId

            if (activeRunId != runId || !isCurrentRun()) {
                mutableStatus.value = FinalChoiceUiStatus.Failed("Active game session changed.")
                return false
            }

            // Lock runId, choice, and timestamp for retries
            val targetTimestamp = activeTimestampMillis ?: timestampMillis
            activeOperationRunId = runId
            activeChoice = choice
            activeTimestampMillis = targetTimestamp

            // Idempotency check: if run is ALREADY completed with an ending
            val completedRun = currentRunProgress?.completedRuns?.get(runId)
            if (currentRunProgress?.current is CurrentRun.Completed || completedRun != null) {
                mutableStatus.value = FinalChoiceUiStatus.Completed
                return true
            }

            // Step 1: Ensure REQUIRED_PROGRESS condition is confirmed if not already
            if (currentRunProgress?.currentFacts?.evidence?.requiredProgressCompleted != true) {
                val reqCmd = RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS)
                when (val reqResult = repository.execute(reqCmd)) {
                    is RunCommandResult.Committed -> { /* confirmed */ }
                    is RunCommandResult.Rejected -> {
                        mutableStatus.value = FinalChoiceUiStatus.Failed("Prerequisites not met: ${reqResult.reason}")
                        return false
                    }
                    is RunCommandResult.SaveFailed -> {
                        mutableStatus.value = FinalChoiceUiStatus.Failed("Save failed: ${reqResult.cause.localizedMessage}")
                        return false
                    }
                    is RunCommandResult.ValidationFailed -> {
                        mutableStatus.value = FinalChoiceUiStatus.Failed("Validation failed: ${reqResult.cause.localizedMessage}")
                        return false
                    }
                }
            }

            // Step 2: Confirm SelectFinal choice if not already committed
            if (repository.runProgress.value?.currentFacts?.finalChoice != choice) {
                val selectCmd = RunCommand.SelectFinal(runId, choice)
                when (val selectResult = repository.execute(selectCmd)) {
                    is RunCommandResult.Committed -> { /* confirmed */ }
                    is RunCommandResult.Rejected -> {
                        mutableStatus.value = FinalChoiceUiStatus.Failed("Final choice rejected: ${selectResult.reason}")
                        return false
                    }
                    is RunCommandResult.SaveFailed -> {
                        mutableStatus.value = FinalChoiceUiStatus.Failed("Save failed: ${selectResult.cause.localizedMessage}")
                        return false
                    }
                    is RunCommandResult.ValidationFailed -> {
                        mutableStatus.value = FinalChoiceUiStatus.Failed("Validation failed: ${selectResult.cause.localizedMessage}")
                        return false
                    }
                }
            }

            // Step 3: Confirm Complete with locked timestamp
            val completeCmd = RunCommand.Complete(runId, choice, targetTimestamp)
            val completeResult = repository.execute(completeCmd)

            val isNowCompleted = repository.runProgress.value?.current is CurrentRun.Completed ||
                repository.runProgress.value?.completedRuns?.containsKey(runId) == true

            return when {
                completeResult is RunCommandResult.Committed || isNowCompleted -> {
                    mutableStatus.value = FinalChoiceUiStatus.Completed
                    true
                }
                completeResult is RunCommandResult.Rejected -> {
                    mutableStatus.value = FinalChoiceUiStatus.Failed("Completion rejected: ${completeResult.reason}")
                    false
                }
                completeResult is RunCommandResult.SaveFailed -> {
                    mutableStatus.value = FinalChoiceUiStatus.Failed("Save failed: ${completeResult.cause.localizedMessage}")
                    false
                }
                completeResult is RunCommandResult.ValidationFailed -> {
                    mutableStatus.value = FinalChoiceUiStatus.Failed("Validation failed: ${completeResult.cause.localizedMessage}")
                    false
                }
                else -> false
            }
        } catch (error: CancellationException) {
            mutableStatus.value = FinalChoiceUiStatus.Idle
            throw error
        } catch (error: Exception) {
            mutableStatus.value = FinalChoiceUiStatus.Failed(error.localizedMessage ?: "Failed to complete final operation.")
            return false
        }
    }

    fun resetStatus() {
        mutableStatus.value = FinalChoiceUiStatus.Idle
    }
}
