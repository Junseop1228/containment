package com.example.containment.ui.screens

import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.story.ChoiceId
import com.example.containment.story.CurrentRun
import com.example.containment.story.DialogueId
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingChoiceState(
    val dialogueId: DialogueId,
    val choiceId: ChoiceId,
    val status: ProgressActionStatus = ProgressActionStatus.Idle
)

class ChatChoiceStateHolder private constructor(
    private val repository: ProgressRepository,
    val runId: String,
    private val isSessionCurrent: () -> Boolean,
    private val canSubmit: () -> Boolean,
    private val submitChoice: suspend (RunCommand.Choose) -> RunCommandResult,
) {
    constructor(
        saves: AccountLocalSaves,
        ready: AccountSaveState.Ready,
        runId: String,
        isSessionCurrent: () -> Boolean,
        canSubmit: () -> Boolean,
    ) : this(ready.repository, runId, isSessionCurrent, canSubmit, { command ->
        // The repository evaluates access again after settling any pending write.
        if (isSessionCurrent() && canSubmit() &&
            saves.dialogueStatus(ready, runId, command.dialogue) != null
        ) {
            saves.submitDialogueChoice(ready, command)
        } else {
            RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
        }
    })

    internal constructor(repository: ProgressRepository, runId: String) :
        this(repository, runId, { true }, { true }, { repository.execute(it) })

    private val mutablePendingChoice = MutableStateFlow<PendingChoiceState?>(null)
    val pendingChoice = mutablePendingChoice.asStateFlow()

    fun isCurrentRun(): Boolean = isSessionCurrent() && repository.runProgress.value?.let {
        it.current is CurrentRun.Active && it.currentFacts.runId == runId
    } == true

    suspend fun selectChoice(dialogueId: DialogueId, choiceId: ChoiceId) {
        val currentPending = mutablePendingChoice.value
        if (currentPending != null || !isCurrentRun() || !canSubmit()) return

        val newState = PendingChoiceState(dialogueId, choiceId, ProgressActionStatus.Saving)
        if (!mutablePendingChoice.compareAndSet(null, newState)) return

        submitChoiceInternal(dialogueId, choiceId)
    }

    suspend fun retry() {
        val currentPending = mutablePendingChoice.value ?: return
        if (currentPending.status !is ProgressActionStatus.Failed || !isCurrentRun() || !canSubmit()) return

        val dialogueId = currentPending.dialogueId
        val choiceId = currentPending.choiceId

        if (!mutablePendingChoice.compareAndSet(
                currentPending, currentPending.copy(status = ProgressActionStatus.Saving)
            )
        ) return
        submitChoiceInternal(dialogueId, choiceId)
    }

    private suspend fun submitChoiceInternal(dialogueId: DialogueId, choiceId: ChoiceId) {
        try {
            val result = submitChoice(RunCommand.Choose(runId, dialogueId, choiceId))
            if (!isCurrentRun()) {
                mutablePendingChoice.value = null
                return
            }

            when (result) {
                is RunCommandResult.Committed -> {
                    mutablePendingChoice.value = if (
                        result.progress.currentFacts.runId == runId &&
                        result.progress.currentFacts.record.choices[dialogueId] == choiceId
                    ) null else PendingChoiceState(
                        dialogueId, choiceId,
                        ProgressActionStatus.Failed("Choice save could not be confirmed. Please retry.")
                    )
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
            mutablePendingChoice.value = null
            throw error
        } catch (error: Exception) {
            mutablePendingChoice.value = if (isCurrentRun()) PendingChoiceState(
                dialogueId, choiceId,
                ProgressActionStatus.Failed(error.localizedMessage ?: "Unable to submit choice.")
            ) else null
        }
    }
}
