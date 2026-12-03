package com.example.containment.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.story.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow

fun messageNotificationPreview(message: MessageId): String = when (message) {
    MessageId.FIRST_UNKNOWN_MESSAGE -> "The signal alignment protocol verified the operator interface. Check the recovered work files."
    MessageId.SECOND_UNKNOWN_MESSAGE -> "The Morse signal transmission has been decrypted. Check the camera album in the gallery app."
    MessageId.THIRD_UNKNOWN_MESSAGE -> "The photos in the gallery... they hold the remembrance of what happened before isolation."
    MessageId.FOURTH_UNKNOWN_MESSAGE -> com.example.containment.judge.JudgeConfig.P4_ANSWER_PHRASE
}

/** One presenter above the graph. A durable receipt is independent from the body-read queue. */
@Composable
fun RunMessageNotifications(
    saves: AccountLocalSaves,
    ready: AccountSaveState.Ready?,
    run: RunProgress?,
    enabled: Boolean,
    onOpen: () -> Unit,
) {
    val runId = run?.currentFacts?.runId
    var presented by rememberSaveable(ready?.session, runId) { mutableStateOf(emptyList<String>()) }
    var selected by rememberSaveable(ready?.session, runId) { mutableStateOf<String?>(null) }
    var receipt by remember(ready, runId, selected) { mutableStateOf<ProgressActionStatus>(ProgressActionStatus.Idle) }
    var retry by remember(ready, runId, selected) { mutableIntStateOf(0) }
    val entry = remember(ready, runId) { RecordEntryState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    SideEffect {
        if (enabled && lifecycle.currentState == Lifecycle.State.RESUMED) entry.resume() else entry.pause()
    }
    DisposableEffect(lifecycle, entry) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) entry.pause()
        }
        lifecycle.addObserver(observer)
        onDispose { entry.pause(); lifecycle.removeObserver(observer) }
    }
    val facts = run?.takeIf { it.current is CurrentRun.Active }?.currentFacts
    LaunchedEffect(enabled, facts, selected) {
        if (enabled && selected == null && facts != null) {
            selected = MessageNotificationRules.next(facts)?.takeUnless { it.name in presented }?.name
        }
        if (facts != null && selected != null && facts.wip.pendingMessages.none { it.name == selected }) {
            selected = null
        }
    }
    val message = MessageId.entries.firstOrNull { it.name == selected }
    LaunchedEffect(ready, runId, message, enabled, retry) {
        if (!enabled || ready == null || runId == null || message == null || receipt is ProgressActionStatus.Saved) return@LaunchedEffect
        try {
            withFrameNanos { }
            val token = entry.token
            if (!token.value) return@LaunchedEffect
            receipt = ProgressActionStatus.Saving
            receipt = when (saves.confirmNotificationShown(ready, runId, message, token)) {
                is RunCommandResult.Committed -> {
                    presented = presented + message.name
                    ProgressActionStatus.Saved
                }
                else -> ProgressActionStatus.Failed("Notification presentation could not be saved.")
            }
        } catch (cancelled: CancellationException) {
            receipt = ProgressActionStatus.Idle
            throw cancelled
        } catch (_: Exception) {
            receipt = ProgressActionStatus.Failed("Notification presentation could not be saved.")
        }
    }
    BackHandler(enabled = enabled && message != null) {
        if (receipt is ProgressActionStatus.Saved) selected = null
    }
    if (enabled && message != null) {
        Column(Modifier.fillMaxWidth()) {
            MessageNotificationBanner(true, messageNotificationPreview(message),
                onDismissNotification = { if (receipt is ProgressActionStatus.Saved) selected = null },
                onOpenNotification = {
                    if (receipt is ProgressActionStatus.Saved) { selected = null; onOpen() }
                })
            if (receipt is ProgressActionStatus.Failed) {
                Button(onClick = { retry++ }) { Text("Retry Notification Save") }
            }
        }
    }
}
