package com.example.containment.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressEventResult
import com.example.containment.story.ProgressRepository
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow

/** The body is in composition before its resumed frame confirms this exact record and run. */
@Composable
fun rememberDisplayedRecord(
    repository: ProgressRepository?,
    runId: String,
    event: ProgressEvent,
    saves: AccountLocalSaves? = null,
    ready: AccountSaveState.Ready? = null,
    enabled: Boolean = true,
): ProgressActionStateHolder {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val entry = remember(repository, runId, event, lifecycle) { RecordEntryState() }
    val action = remember(repository, runId, event, saves, ready, entry) {
        ProgressActionStateHolder(repository, runId, event, { entry.token.value }) {
            val token = entry.token
            if (saves != null && ready != null) {
                saves.confirmDisplayedRecord(ready, runId, event, token)
            } else ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.NOT_INITIALIZED)
        }
    }
    DisposableEffect(lifecycle, entry) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) entry.pause()
        }
        lifecycle.addObserver(observer)
        onDispose { entry.pause(); lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(action, enabled, lifecycle) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var token: MutableStateFlow<Boolean>? = null
            try {
                withFrameNanos { }
                if (lifecycle.currentState != Lifecycle.State.RESUMED) return@repeatOnLifecycle
                token = entry.resume()
                if (action.status.value is ProgressActionStatus.Idle) action.submit()
                awaitCancellation()
            } finally { token?.value = false }
        }
    }
    return action
}

/** Attach to the actual record body, not the screen or navigation container. */
@Composable
fun recordBodyVisibility(visible: MutableState<Boolean>): Modifier {
    val view = LocalView.current
    return Modifier.onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        visible.value = coordinates.isAttached && bounds.width > 0 && bounds.height > 0 &&
            bounds.bottom > 0 && bounds.top < view.height && bounds.right > 0 && bounds.left < view.width
    }
}
