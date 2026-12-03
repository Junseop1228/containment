package com.example.containment.ui.screens

import com.example.containment.story.CurrentRun
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressEventResult
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressSnapshot
import com.example.containment.story.SaveStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface ProgressActionStatus {
    data object Idle : ProgressActionStatus
    data object Saving : ProgressActionStatus
    data object Saved : ProgressActionStatus
    data class Failed(val message: String) : ProgressActionStatus
}

/** Binds an event to the screen's original run; Applied alone never permits navigation. */
class ProgressActionStateHolder(
    private val repository: ProgressRepository?,
    val runId: String,
    private val event: ProgressEvent,
    private val isEntryCurrent: () -> Boolean = { true },
    private val dispatchEvent: (suspend () -> ProgressEventResult)? = null,
) {
    private val mutableStatus = MutableStateFlow<ProgressActionStatus>(ProgressActionStatus.Idle)
    val status = mutableStatus.asStateFlow()

    fun isCurrentRun(): Boolean = isEntryCurrent() && repository?.runProgress?.value?.let {
        it.current is CurrentRun.Active && it.currentFacts.runId == runId
    } == true

    suspend fun isSaved(): Boolean = isCurrentRun() && repository!!.isWipEventSaved(runId, event)

    suspend fun submit() {
        val before = mutableStatus.value
        if (before is ProgressActionStatus.Saving ||
            !mutableStatus.compareAndSet(before, ProgressActionStatus.Saving)) return
        try {
            if (!isCurrentRun()) {
                mutableStatus.value = ProgressActionStatus.Failed("This game session is no longer active.")
                return
            }
            val result = dispatchEvent?.invoke() ?: repository!!.dispatch(runId, event)
            mutableStatus.value = when {
                result is ProgressEventResult.Rejected ->
                    ProgressActionStatus.Failed("Progress was rejected: ${result.missingPrerequisite}")
                isSaved() -> ProgressActionStatus.Saved
                else -> ProgressActionStatus.Failed("Progress could not be saved. Please retry.")
            }
        } catch (error: CancellationException) {
            mutableStatus.value = ProgressActionStatus.Idle
            throw error
        } catch (error: Exception) {
            mutableStatus.value = ProgressActionStatus.Failed(error.localizedMessage ?: "Unable to save progress.")
        }
    }
}

/** Keep optimistic WIP facts out of navigation, content unlocks and message presentation. */
suspend fun savedProgressSnapshot(repository: ProgressRepository): ProgressSnapshot? {
    val run = repository.runProgress.value ?: return null
    // A serialized query also settles an unknown cancelled write before checking public state.
    repository.isWipEventSaved(run.currentFacts.runId, ProgressEvent.TutorialCompleted)
    return if (repository.runProgress.value === run && repository.pendingSave.value == null &&
        repository.saveStatus.value is SaveStatus.Saved
    ) run.currentFacts.wip else null
}
