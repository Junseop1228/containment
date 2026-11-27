package com.example.containment.ui.screens

import com.example.containment.story.ChoiceId
import com.example.containment.story.CurrentRun
import com.example.containment.story.DialogueId
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.SaveStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingChoiceState(
    val dialogueId: DialogueId,
    val choiceId: ChoiceId,
    val status: ProgressActionStatus = ProgressActionStatus.Idle
)

class ChatChoiceStateHolder(
    private val repository: ProgressRepository,
    val runId: String
) {
    private val mutablePendingChoice = MutableStateFlow<PendingChoiceState?>(null)
    val pendingChoice = mutablePendingChoice.asStateFlow()

    fun isCurrentRun(): Boolean = repository.runProgress.value?.let {
        it.current is CurrentRun.Active && it.currentFacts.runId == runId
    } == true

    suspend fun selectChoice(dialogueId: DialogueId, choiceId: ChoiceId) {
        val currentPending = mutablePendingChoice.value
        if (currentPending?.status is ProgressActionStatus.Saving) return

        val newState = PendingChoiceState(dialogueId, choiceId, ProgressActionStatus.Saving)
        mutablePendingChoice.value = newState

        submitChoiceInternal(dialogueId, choiceId)
    }

    suspend fun retry() {
        val currentPending = mutablePendingChoice.value ?: return
        if (currentPending.status !is ProgressActionStatus.Failed) return

        val dialogueId = currentPending.dialogueId
        val choiceId = currentPending.choiceId

        mutablePendingChoice.value = currentPending.copy(status = ProgressActionStatus.Saving)
        submitChoiceInternal(dialogueId, choiceId)
    }

    private suspend fun submitChoiceInternal(dialogueId: DialogueId, choiceId: ChoiceId) {
        try {
            if (!isCurrentRun()) {
                mutablePendingChoice.value = PendingChoiceState(
                    dialogueId, choiceId,
                    ProgressActionStatus.Failed("This game session is no longer active.")
                )
                return
            }

            val result = repository.execute(RunCommand.Choose(runId, dialogueId, choiceId))
            when (result) {
                is RunCommandResult.Committed -> {
                    // Flush and settle background save
                    repository.isWipEventSaved(runId, ProgressEvent.TutorialCompleted)
                    val run = repository.runProgress.value
                    val isConfirmedOnDisk = run?.currentFacts?.runId == runId &&
                        repository.pendingSave.value == null &&
                        repository.saveStatus.value is SaveStatus.Saved &&
                        run.currentFacts.record.choices[dialogueId] == choiceId

                    if (isConfirmedOnDisk) {
                        mutablePendingChoice.value = null
                    } else {
                        mutablePendingChoice.value = PendingChoiceState(
                            dialogueId, choiceId,
                            ProgressActionStatus.Failed("Choice save could not be confirmed. Please retry.")
                        )
                    }
                }
                is RunCommandResult.Rejected -> {
                    mutablePendingChoice.value = PendingChoiceState(
                        dialogueId, choiceId,
                        ProgressActionStatus.Failed("Choice rejected: ${result.reason}")
                    )
                }
                is RunCommandResult.SaveFailed -> {
                    mutablePendingChoice.value = PendingChoiceState(
                        dialogueId, choiceId,
                        ProgressActionStatus.Failed(result.cause.localizedMessage ?: "Failed to save choice.")
                    )
                }
                is RunCommandResult.ValidationFailed -> {
                    mutablePendingChoice.value = PendingChoiceState(
                        dialogueId, choiceId,
                        ProgressActionStatus.Failed(result.cause.localizedMessage ?: "Validation failed.")
                    )
                }
            }
        } catch (error: CancellationException) {
            mutablePendingChoice.value = PendingChoiceState(
                dialogueId, choiceId, ProgressActionStatus.Idle
            )
            throw error
        } catch (error: Exception) {
            mutablePendingChoice.value = PendingChoiceState(
                dialogueId, choiceId,
                ProgressActionStatus.Failed(error.localizedMessage ?: "Unable to submit choice.")
            )
        }
    }
}
