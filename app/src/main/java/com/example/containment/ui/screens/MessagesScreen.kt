package com.example.containment.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.example.containment.story.MessageId
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ConversationItem(
    val id: String,
    val senderName: String,
    val latestMessage: String,
    val time: String,
    val unreadCount: Int = 0,
    val isUnknown: Boolean = false
)

@Composable
fun MessagesScreen(
    initialConversationId: String? = "UNKNOWN",
    hasUnreadMessage: Boolean = true,
    arrivalTimeMillis: Long = 0L,
    hasPostP1Message: Boolean = false,
    hasPostP2Message: Boolean = false,
    hasPostP3Message: Boolean = false,
    onFirstMessageRead: () -> Unit,
    onNavigateToHome: () -> Unit,
    introMessageRead: Boolean = false,
    pendingMessageId: MessageId? = null,
    messageSaveError: String? = null,
    messageSaveBusy: Boolean = false,
    onRetryMessageSave: () -> Unit = {},
    onMessageDisplayed: (MessageId?) -> Unit = {},
) {
    var selectedConversationId by rememberSaveable { mutableStateOf<String?>(initialConversationId) }

    BackHandler {
        if (selectedConversationId != null) {
            selectedConversationId = null
        } else {
            onNavigateToHome()
        }
    }


    val arrivalTimeStr = remember(arrivalTimeMillis) {
        val sdf = SimpleDateFormat("hh:mm a", Locale.US)
        sdf.format(Date(arrivalTimeMillis))
    }

    val latestUnknownMessage = when {
        hasPostP3Message -> "The photos in the gallery... they hold the remembrance of what happened before isolation."
        hasPostP2Message -> "The Morse signal transmission has been decrypted. Check the camera album in the gallery app."
        hasPostP1Message -> "The signal alignment protocol verified the operator interface. Check the recovered work files."
        else -> "Could you open the Containment app on the home screen?"
    }

    val conversations = remember(arrivalTimeStr, hasUnreadMessage, hasPostP1Message, hasPostP2Message, hasPostP3Message) {
        listOf(
            ConversationItem(
                id = "UNKNOWN",
                senderName = "UNKNOWN",
                latestMessage = latestUnknownMessage,
                time = arrivalTimeStr,
                unreadCount = if (hasUnreadMessage) 1 else 0,
                isUnknown = true
            ),
            ConversationItem(
                id = "SYSTEM",
                senderName = "System",
                latestMessage = "Security management check completed.",
                time = "03:15 AM",
                unreadCount = 0
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (selectedConversationId == null) {
            // First/Root Screen (Messages Conversation List)
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top App Bar Rules for First Screen: Leftmost item = Home Button (28dp icon, min 48x48dp touch area), Right = Title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Leftmost In-Game Home Icon Button (28dp icon, min 48x48dp touch area)
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable { onNavigateToHome() }
                            .semantics { contentDescription = "Game Home" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "⌂", color = TextPrimary, fontSize = 28.sp)
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "Messages",
                        color = TextPrimary,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(conversations) { item ->
                        ConversationRow(
                            item = item,
                            onClick = {
                                selectedConversationId = item.id
                            }
                        )
                        HorizontalDivider(color = BorderDark.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        } else {
            // Sub/Detail Screen (Chat Detail View)
            val activeConv = conversations.firstOrNull { it.id == selectedConversationId }
            ChatDetailView(
                conversationId = selectedConversationId ?: "UNKNOWN",
                senderName = activeConv?.senderName ?: "UNKNOWN",
                arrivalTimeStr = arrivalTimeStr,
                hasPostP1Message = hasPostP1Message,
                hasPostP2Message = hasPostP2Message,
                hasPostP3Message = hasPostP3Message,
                onBack = { selectedConversationId = null },
                onNavigateToHome = onNavigateToHome,
                introMessageRead = introMessageRead,
                pendingMessageId = pendingMessageId,
                onMessageDisplayed = { id ->
                    if (id == null) onFirstMessageRead()
                    onMessageDisplayed(id)
                },
                messageSaveError = messageSaveError,
                messageSaveBusy = messageSaveBusy,
                onRetryMessageSave = onRetryMessageSave,
            )
        }
    }
}

@Composable
private fun ConversationRow(
    item: ConversationItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar Circle
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    if (item.isUnknown) CyanAccent.copy(alpha = 0.2f) else PanelBackground,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.senderName.take(1).uppercase(),
                color = if (item.isUnknown) CyanAccent else TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Center Content
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.senderName,
                color = TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.latestMessage,
                color = TextMuted,
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.sp,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right Time & Unread Badge
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = item.time,
                color = TextMuted,
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp
            )
            if (item.unreadCount > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .background(AlertRed, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.unreadCount.toString(),
                        color = TextPrimary,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatDetailView(
    conversationId: String,
    senderName: String,
    arrivalTimeStr: String,
    hasPostP1Message: Boolean,
    hasPostP2Message: Boolean,
    hasPostP3Message: Boolean,
    onBack: () -> Unit,
    onNavigateToHome: () -> Unit,
    introMessageRead: Boolean,
    pendingMessageId: MessageId?,
    onMessageDisplayed: (MessageId?) -> Unit,
    messageSaveError: String?,
    messageSaveBusy: Boolean,
    onRetryMessageSave: () -> Unit,
) {
    val listState = rememberLazyListState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateAsState()
    LaunchedEffect(conversationId, introMessageRead, pendingMessageId, lifecycleState, messageSaveBusy, messageSaveError) {
        if (conversationId == "UNKNOWN" && lifecycleState == Lifecycle.State.RESUMED &&
            !messageSaveBusy && messageSaveError == null
        ) {
            snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key }.toSet() }
                .distinctUntilChanged().collect { visible ->
                    withFrameNanos { }
                    if (lifecycle.currentState != Lifecycle.State.RESUMED) return@collect
                    val stillVisible = listState.layoutInfo.visibleItemsInfo.map { it.key }.toSet().intersect(visible)
                    if (!introMessageRead && "intro_body" in stillVisible) {
                        onMessageDisplayed(null)
                    } else if (introMessageRead && pendingMessageId != null && pendingMessageId.name in stillVisible) {
                        onMessageDisplayed(pendingMessageId)
                    }
                }
        }
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top App Bar Rules for Sub Screen: Leftmost = Back Arrow, Center = Title, Rightmost = Home Button (28dp icon, min 48x48dp touch)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable { onBack() }
                        .padding(end = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "←",
                        color = TextPrimary,
                        fontSize = 22.sp
                    )
                }

                Text(
                    text = senderName,
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            // Rightmost In-Game Home Button (28dp icon, min 48x48dp touch area)
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { onNavigateToHome() }
                    .semantics { contentDescription = "Game Home" },
                contentAlignment = Alignment.Center
            ) {
                Text(text = "⌂", color = TextPrimary, fontSize = 28.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Chat Log List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // Centered Date Header
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Monday, November 4, 2024",
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(PanelBackground.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            if (conversationId == "UNKNOWN") {
                item {
                    ReceivedMessageRow(
                        message = "Is anyone there?",
                        timestamp = "03:16 AM"
                    )
                }

                item(key = "intro_body") {
                    ReceivedMessageRow(
                        message = "The device is locked, so I can't control anything except messages.\n\nCould you open the Containment app on the home screen for me?",
                        timestamp = arrivalTimeStr
                    )
                }

                if (hasPostP1Message) {
                    item(key = MessageId.FIRST_UNKNOWN_MESSAGE.name) {
                        ReceivedMessageRow(
                            message = "The signal alignment protocol verified the operator interface. Check the recovered work files.",
                            timestamp = arrivalTimeStr
                        )
                    }
                }

                if (hasPostP2Message) {
                    item(key = MessageId.SECOND_UNKNOWN_MESSAGE.name) {
                        ReceivedMessageRow(
                            message = "The Morse signal transmission has been decrypted. Check the camera album in the gallery app.",
                            timestamp = arrivalTimeStr
                        )
                    }
                }

                if (hasPostP3Message) {
                    item(key = MessageId.THIRD_UNKNOWN_MESSAGE.name) {
                        ReceivedMessageRow(
                            message = "The photos in the gallery... they hold the remembrance of what happened before isolation.",
                            timestamp = arrivalTimeStr
                        )
                    }
                }
            } else {
                item {
                    ReceivedMessageRow(
                        message = "Security management check completed.",
                        timestamp = "03:15 AM"
                    )
                }
            }
        }

        if (messageSaveError != null) {
            Text(messageSaveError, color = AlertRed)
            Button(onClick = onRetryMessageSave) { Text("Retry Save") }
        }

        // Reply Footer Hint
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "This sender does not accept replies.",
                color = TextMuted,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ReceivedMessageRow(
    message: String,
    timestamp: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 270.dp)
                .background(PanelBackground, shape = RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Text(
                text = message,
                color = TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = timestamp,
            color = TextMuted,
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MessagesScreenPreview() {
    ContainmentTheme {
        MessagesScreen(
            initialConversationId = "UNKNOWN",
            hasUnreadMessage = true,
            arrivalTimeMillis = System.currentTimeMillis(),
            hasPostP1Message = true,
            hasPostP2Message = true,
            hasPostP3Message = true,
            onFirstMessageRead = {},
            onNavigateToHome = {}
        )
    }
}
