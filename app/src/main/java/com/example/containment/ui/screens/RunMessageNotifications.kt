package com.example.containment.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.containment.save.AccountSaveState
import com.example.containment.story.*

fun messageNotificationPreview(message: MessageId): String = when (message) {
    MessageId.FIRST_UNKNOWN_MESSAGE -> "The signal alignment protocol verified the operator interface. Check the recovered work files."
    MessageId.SECOND_UNKNOWN_MESSAGE -> "The Morse signal transmission has been decrypted. Check the camera album in the gallery app."
    MessageId.THIRD_UNKNOWN_MESSAGE -> "The photos in the gallery... they hold the remembrance of what happened before isolation."
}

/** One presenter above the graph; presentation history lasts only for this account/run in memory. */
@Composable
fun RunMessageNotifications(
    ready: AccountSaveState.Ready?,
    run: RunProgress?,
    enabled: Boolean,
    onOpen: () -> Unit,
) {
    val runId = run?.currentFacts?.runId
    var presented by remember(ready, runId) { mutableStateOf(emptySet<MessageId>()) }
    var selected by remember(ready, runId) { mutableStateOf<MessageId?>(null) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val active = enabled && ready != null && lifecycleState == Lifecycle.State.RESUMED
    val facts = run?.takeIf { it.current is CurrentRun.Active }?.currentFacts

    LaunchedEffect(active, facts, selected, presented) {
        if (selected != null && (facts == null || MessageNotificationRules.next(facts, presented - setOfNotNull(selected)) != selected)) {
            selected = null
        }
        if (active && selected == null && facts != null) {
            selected = MessageNotificationRules.next(facts, presented)
        }
    }
    // Count only a banner rendered in an active frame. No progress event or storage write.
    LaunchedEffect(active, selected) {
        val message = selected ?: return@LaunchedEffect
        if (active) {
            withFrameNanos { }
            presented = presented + message
        }
    }
    fun dismiss() {
        selected?.let { presented = presented + it }
        selected = null
    }
    BackHandler(enabled = active && selected != null) { dismiss() }
    if (active) {
        selected?.let { message ->
            MessageNotificationBanner(true, messageNotificationPreview(message),
                onDismissNotification = { dismiss() },
                onOpenNotification = { dismiss(); onOpen() })
        }
    }
}
