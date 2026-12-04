package com.example.containment.ui.screens

import com.example.containment.save.SpecialChoiceAvailability
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.SpecialChoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SpecialChoiceUiState(
    val isAnimating: Boolean = true,
    val animationProgress: Float = 0f,
    val confirmed: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    val available: Boolean = false,
)

/** One immutable request, retained by SpecialChoiceViewModel until the account/run changes. */
class SpecialChoiceStateHolder internal constructor(
    private val command: RunCommand.Special,
    private val isCurrent: () -> Boolean,
    private val availability: () -> SpecialChoiceAvailability?,
    private val execute: suspend (RunCommand.Special) -> RunCommandResult,
    private val scope: CoroutineScope,
    previouslyVisited: Boolean,
) {
    private val mutableState = MutableStateFlow(SpecialChoiceUiState(
        isAnimating = !previouslyVisited,
        animationProgress = if (previouslyVisited) 1f else 0f,
    ))
    val state = mutableState.asStateFlow()

    init { refresh() }

    fun refresh() {
        if (mutableState.value.saving || mutableState.value.error != null) return
        val access = availability().takeIf { isCurrent() }
        val confirmed = command.choice in access?.confirmed.orEmpty()
        mutableState.value = mutableState.value.copy(
            available = command.choice in access?.available.orEmpty(),
            confirmed = confirmed,
            isAnimating = mutableState.value.isAnimating && !confirmed,
            animationProgress = if (confirmed) 1f else mutableState.value.animationProgress,
        )
    }

    fun updateAnimationProgress(progress: Float) {
        if (!mutableState.value.isAnimating) return
        val clamped = progress.coerceIn(0f, 1f)
        mutableState.value = mutableState.value.copy(
            animationProgress = clamped,
            isAnimating = clamped < 1f,
        )
    }

    fun completeAnimation() = updateAnimationProgress(1f)
    fun skipAnimation() = completeAnimation()

    fun submit() {
        val before = mutableState.value
        if (before.saving || before.confirmed || before.isAnimating || !isCurrent()) return
        val access = availability()
        // A failed disk write retains a pending command. Retry the same command even if
        // its provisional in-memory facts already contain the choice.
        if (before.error == null && command.choice !in access?.available.orEmpty()) return
        if (!mutableState.compareAndSet(before, before.copy(saving = true, error = null))) return
        scope.launch {
            try {
                val result = execute(command)
                if (!isCurrent()) {
                    mutableState.value = mutableState.value.copy(saving = false)
                    return@launch
                }
                val confirmed = result is RunCommandResult.Committed &&
                    result.progress.currentFacts.runId == command.expectedRunId &&
                    command.choice in result.progress.currentFacts.record.specialChoices
                val error = when {
                    confirmed -> null
                    result is RunCommandResult.Rejected -> "This action is unavailable. Please return and try again."
                    else -> "Could not save your choice. Please retry."
                }
                mutableState.value = mutableState.value.copy(saving = false, confirmed = confirmed, error = error)
            } catch (error: CancellationException) {
                mutableState.value = mutableState.value.copy(saving = false)
                throw error
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(
                    saving = false,
                    error = if (isCurrent()) "Could not save your choice. Please retry." else null,
                )
            }
        }
    }

    fun retry() { if (mutableState.value.error != null) submit() }
}
