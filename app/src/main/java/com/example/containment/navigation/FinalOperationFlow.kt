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
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.ui.screens.FinalChoiceUiStatus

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
    private var delivered = false

    private fun isCurrentRun() =
        isCurrentSession() && ready.repository.runProgress.value?.currentFacts?.runId == runId

    suspend fun prepare(choice: FinalChoice) {
        if (!isCurrentRun() || request != null || status == FinalChoiceUiStatus.Executing) return
        status = FinalChoiceUiStatus.Executing
        val repository = ready.repository
        if (repository.runProgress.value?.currentFacts?.evidence?.requiredProgressCompleted != true) {
            val required = RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS)
            if (repository.executeForCurrentRun(required, ::isCurrentRun) !is RunCommandResult.Committed) {
                status = FinalChoiceUiStatus.Failed("Could not save the required progress.")
                return
            }
        }
        val saved = repository.executeForCurrentRun(RunCommand.SelectFinal(runId, choice), ::isCurrentRun)
        if (saved is RunCommandResult.Committed && isCurrentRun()) {
            request = saves.beginFinalOperation(ready, runId, choice)
        }
        status = if (request != null) FinalChoiceUiStatus.Idle
        else FinalChoiceUiStatus.Failed("Could not prepare the final operation. Retry the same direction.")
    }

    suspend fun confirm(operation: FinalOperationRequest, completedAtMillis: Long) {
        if (request !== operation || !isCurrentRun() || result != null ||
            status == FinalChoiceUiStatus.Executing
        ) return
        status = FinalChoiceUiStatus.Executing
        val saved = saves.confirmFinalOperation(operation, completedAtMillis)
        if (saved is RunCommandResult.Committed && isCurrentRun() &&
            saved.progress.current == CurrentRun.Completed(operation.runId)
        ) {
            result = saved.progress.completedRuns.getValue(operation.runId)
            status = FinalChoiceUiStatus.Idle
        } else {
            status = FinalChoiceUiStatus.Failed("Could not save the ending.")
        }
    }

    fun deliver(navigate: (CompletedRun) -> Boolean) {
        val saved = result ?: return
        if (!delivered && isCurrentRun() &&
            ready.repository.runProgress.value?.current == CurrentRun.Completed(runId)
        ) {
            delivered = navigate(saved)
        }
    }

    fun cancel() {
        if (status != FinalChoiceUiStatus.Executing && result == null) {
            request = null
            status = FinalChoiceUiStatus.Idle
        }
    }
}
