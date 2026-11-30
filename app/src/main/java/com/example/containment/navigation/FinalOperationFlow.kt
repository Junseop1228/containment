package com.example.containment.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.save.FinalOperationRequest
import com.example.containment.story.CompletedRun
import com.example.containment.story.CurrentRun
import com.example.containment.story.FinalChoice
import com.example.containment.story.FinalProgressAccess
import com.example.containment.story.FinalProgressRules
import com.example.containment.story.InitializationState
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.SaveStatus
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.ui.screens.FinalChoiceUiStatus
import kotlinx.coroutines.CancellationException

/** Owned by one navigation host on the main thread, for a single Ready session and run. */
internal class FinalOperationFlow(
    private val saves: AccountLocalSaves,
    private val ready: AccountSaveState.Ready,
    private val runId: String,
    private val isCurrentSession: () -> Boolean,
) {
    var status: FinalChoiceUiStatus by mutableStateOf(FinalChoiceUiStatus.Idle)
        private set
    var request: FinalOperationRequest? by mutableStateOf(null)
        private set
    var result: CompletedRun? by mutableStateOf(null)
        private set
    private data class VerifiedOperation(val request: FinalOperationRequest, val completedAtMillis: Long)

    private val repository = ready.repository
    private var preparationChoice by mutableStateOf<FinalChoice?>(null)
    private var verifiedOperation by mutableStateOf<VerifiedOperation?>(null)
    private var delivered = false

    val isPreparing: Boolean
        get() = request == null && status == FinalChoiceUiStatus.Executing

    val canLeaveChoice: Boolean
        get() = !isPreparing && (preparationChoice == null || repository.pendingSave.value == null)

    val canRetrySave: Boolean
        get() = verifiedOperation != null && status is FinalChoiceUiStatus.Failed

    val canCancelOperation: Boolean
        get() = verifiedOperation == null && status != FinalChoiceUiStatus.Executing

    private fun isCurrentRun(): Boolean =
        saves.state.value === ready && isCurrentSession() &&
            repository.runProgress.value?.currentFacts?.runId == runId

    suspend fun prepare(choice: FinalChoice) {
        if (!isCurrentRun() || request != null || isPreparing) return
        val progress = repository.runProgress.value ?: return
        if (progress.current !is CurrentRun.Active ||
            repository.initializationState.value !is InitializationState.Ready ||
            FinalProgressRules.status(progress) != FinalProgressAccess.Available
        ) return

        val previousChoice = preparationChoice ?: progress.currentFacts.finalChoice
        if (previousChoice != null && previousChoice != choice) {
            status = FinalChoiceUiStatus.Failed("Continue with the same direction: ${previousChoice.name}.")
            return
        }
        if (preparationChoice == null &&
            (repository.pendingSave.value != null || repository.saveStatus.value !is SaveStatus.Saved)
        ) return

        preparationChoice = choice
        status = FinalChoiceUiStatus.Executing
        try {
            if (!progress.currentFacts.evidence.requiredProgressCompleted) {
                val required = RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS)
                if (repository.executeForCurrentRun(required, ::isCurrentRun) !is RunCommandResult.Committed) {
                    status = FinalChoiceUiStatus.Failed("Could not save the required progress. Retry the same direction.")
                    return
                }
            }
            if (!isCurrentRun()) return
            val selected = repository.executeForCurrentRun(RunCommand.SelectFinal(runId, choice), ::isCurrentRun)
            if (selected !is RunCommandResult.Committed) {
                status = FinalChoiceUiStatus.Failed("Could not save the final choice. Retry the same direction.")
                return
            }
            if (!isCurrentRun()) return
            request = saves.beginFinalOperation(ready, runId, choice)?.takeIf { isCurrentRun() }
            status = if (request != null) FinalChoiceUiStatus.Idle else FinalChoiceUiStatus.Failed(
                "Could not start the final operation. Retry the same direction."
            )
        } catch (error: CancellationException) {
            status = FinalChoiceUiStatus.Failed("Final choice preparation was interrupted. Retry the same direction.")
            throw error
        } catch (_: Exception) {
            status = FinalChoiceUiStatus.Failed("Could not prepare the final choice. Retry the same direction.")
        }
    }

    private fun isObserving(operation: FinalOperationRequest): Boolean {
        val progress = repository.runProgress.value ?: return false
        val current = progress.current as? CurrentRun.Active ?: return false
        return request === operation && operation.ready === ready && operation.runId == runId &&
            isCurrentRun() && current.facts.finalChoice == operation.choice &&
            current.facts.evidence.requiredProgressCompleted &&
            FinalProgressRules.status(progress) == FinalProgressAccess.Available &&
            repository.pendingSave.value == null && repository.saveStatus.value is SaveStatus.Saved &&
            status == FinalChoiceUiStatus.Idle && verifiedOperation == null
    }

    /** Accepts only the success callback from the operation bound to this request. */
    suspend fun confirm(operation: FinalOperationRequest, completedAtMillis: Long) {
        if (completedAtMillis < 0 || !isObserving(operation)) return
        val verified = VerifiedOperation(operation, completedAtMillis)
        verifiedOperation = verified
        saveVerifiedOperation(verified)
    }

    fun reportOperationFailure(operation: FinalOperationRequest, message: String) {
        if (isObserving(operation)) status = FinalChoiceUiStatus.Failed(message)
    }

    suspend fun retrySave() {
        val verified = verifiedOperation ?: return
        if (canRetrySave) saveVerifiedOperation(verified)
    }

    private suspend fun saveVerifiedOperation(verified: VerifiedOperation) {
        val operation = verified.request
        if (!isCurrentRun() || request !== operation || result != null) return
        status = FinalChoiceUiStatus.Executing
        val failure = FinalChoiceUiStatus.Failed("Could not save the ending. Retry the verified operation save.")
        try {
            val saved = saves.confirmFinalOperation(operation, verified.completedAtMillis)
            if (!isCurrentRun()) return
            val committed = (saved as? RunCommandResult.Committed)?.progress
            val completed = committed?.completedRuns?.get(runId)?.takeIf {
                committed.current == CurrentRun.Completed(runId) && it.facts.runId == runId &&
                    it.facts.evidence.finalOperationCompleted && it.facts.finalChoice == operation.choice &&
                    it.completedAtMillis == verified.completedAtMillis
            }
            result = completed
            status = if (completed != null) FinalChoiceUiStatus.Completed else failure
        } catch (error: CancellationException) {
            status = failure
            throw error
        } catch (_: Exception) {
            status = failure
        }
    }

    fun deliver(navigate: (CompletedRun) -> Boolean) {
        val saved = result ?: return
        val progress = repository.runProgress.value ?: return
        if (!delivered && isCurrentRun() && repository.pendingSave.value == null &&
            repository.saveStatus.value is SaveStatus.Saved &&
            progress.current == CurrentRun.Completed(runId) && progress.completedRuns[runId] == saved
        ) {
            delivered = navigate(saved)
        }
    }

    fun cancel() {
        if (!canCancelOperation || !canLeaveChoice) return
        request = null
        preparationChoice = null
        status = FinalChoiceUiStatus.Idle
    }
}
