package com.example.containment.navigation

import androidx.lifecycle.ViewModel
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState

/** Retains the original request and verified completion time across Activity recreation. */
internal class FinalOperationFlowOwner : ViewModel() {
    private var session: AccountSaveState.Ready? = null
    private var runId: String? = null
    private var flow: FinalOperationFlow? = null
    private var sessionIsCurrent: () -> Boolean = { false }
    private var generation = 0L

    fun bind(
        saves: AccountLocalSaves,
        ready: AccountSaveState.Ready?,
        currentRunId: String?,
        isCurrentSession: () -> Boolean,
    ): FinalOperationFlow? {
        sessionIsCurrent = isCurrentSession
        if (session !== ready || runId != currentRunId) {
            session = ready
            runId = currentRunId
            val bindingGeneration = ++generation
            flow = if (ready != null && currentRunId != null) {
                FinalOperationFlow(saves, ready, currentRunId) {
                    generation == bindingGeneration && sessionIsCurrent()
                }
            } else null
        }
        return flow
    }
}
