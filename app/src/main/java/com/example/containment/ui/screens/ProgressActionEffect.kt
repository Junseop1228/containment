package com.example.containment.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.ui.theme.AlertRed
import kotlinx.coroutines.launch

@Composable
fun rememberProgressAction(
    repository: ProgressRepository?,
    event: ProgressEvent,
    readyToLeave: Boolean = true,
    onSaved: () -> Unit,
): ProgressActionStateHolder {
    val runId = rememberSaveable { repository?.runProgress?.value?.currentFacts?.runId.orEmpty() }
    val action = remember(repository, runId, event) { ProgressActionStateHolder(repository, runId, event) }
    val status by action.status.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateAsState()
    val currentOnSaved by rememberUpdatedState(onSaved)
    var delivered by remember(action) { mutableStateOf(false) }
    LaunchedEffect(status, readyToLeave, lifecycleState) {
        if (!delivered && readyToLeave && status is ProgressActionStatus.Saved &&
            lifecycleState == Lifecycle.State.RESUMED && action.isSaved() &&
            lifecycle.currentState == Lifecycle.State.RESUMED && action.isCurrentRun()
        ) {
            delivered = true
            currentOnSaved()
        }
    }
    return action
}

@Composable
fun ProgressSaveError(action: ProgressActionStateHolder) {
    val status by action.status.collectAsState()
    val scope = rememberCoroutineScope()
    val failure = status as? ProgressActionStatus.Failed ?: return
    Column {
        Text(failure.message, color = AlertRed)
        Button(onClick = { scope.launch { action.submit() } }, enabled = action.isCurrentRun()) {
            Text("Retry Save")
        }
    }
}
