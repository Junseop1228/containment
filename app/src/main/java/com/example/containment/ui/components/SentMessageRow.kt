package com.example.containment.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.screens.ProgressActionStatus
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun SentMessageRow(
    message: String,
    timestamp: String,
    status: ProgressActionStatus = ProgressActionStatus.Saved,
    onRetry: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Bottom
    ) {
        // Status indicator or timestamp on the left of user bubble
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = 6.dp)
        ) {
            when (status) {
                is ProgressActionStatus.Saving -> {
                    Text(
                        text = "Sending...",
                        color = CyanAccent.copy(alpha = 0.8f),
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp
                    )
                }
                is ProgressActionStatus.Failed -> {
                    Text(
                        text = "Failed",
                        color = AlertRed,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Retry",
                        color = AlertRed,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable { onRetry() }
                            .semantics { contentDescription = "Retry sending message" }
                    )
                }
                else -> {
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
        }

        // Right User Speech Bubble
        Box(
            modifier = Modifier
                .widthIn(max = 270.dp)
                .background(
                    color = CyanAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
                )
                .border(
                    width = 1.dp,
                    color = if (status is ProgressActionStatus.Failed) AlertRed else CyanAccent.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
                )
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
    }
}

@Preview(showBackground = true)
@Composable
fun SentMessageRowPreview() {
    ContainmentTheme {
        Column(
            modifier = Modifier
                .background(PanelBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SentMessageRow(
                message = "Proceed with protocol alignment.",
                timestamp = "03:17 AM",
                status = ProgressActionStatus.Saved
            )
            SentMessageRow(
                message = "Explain what this device is first.",
                timestamp = "03:17 AM",
                status = ProgressActionStatus.Saving
            )
            SentMessageRow(
                message = "I will operate with caution.",
                timestamp = "03:17 AM",
                status = ProgressActionStatus.Failed("Network timeout"),
                onRetry = {}
            )
        }
    }
}
