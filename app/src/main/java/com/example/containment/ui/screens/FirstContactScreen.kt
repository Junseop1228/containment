package com.example.containment.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun FirstContactScreen(
    showNotification: Boolean,
    notificationPreview: String = "Is anyone there? I can't control anything except messages.",
    hasUnreadMessage: Boolean,
    isP1Unlocked: Boolean,
    p1Completed: Boolean = false,
    p2Completed: Boolean = false,
    p3Completed: Boolean = false,
    weatherState: HomeWeatherUiState = HomeWeatherUiState.Initial,
    onRefreshWeather: () -> Unit = {},
    onDismissNotification: () -> Unit,
    onOpenNotification: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenRecorder: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenP1Puzzle: () -> Unit,
    onOpenFinalChoice: (() -> Unit)? = null,
    onOpenWeatherTask: (() -> Unit)? = null,
    onOpenLocationTask: (() -> Unit)? = null,
    onOpenRecordLink: (() -> Unit)? = null,
) {
    BackHandler(enabled = showNotification, onBack = onDismissNotification)

    Box(modifier = Modifier.fillMaxSize()) {
        // Underlying actual Game Home screen
        HomeScreen(
            isP1Unlocked = isP1Unlocked,
            hasUnreadMessage = hasUnreadMessage,
            p1Completed = p1Completed,
            p2Completed = p2Completed,
            p3Completed = p3Completed,
            weatherState = weatherState,
            onRefreshWeather = onRefreshWeather,
            onOpenWeatherTask = onOpenWeatherTask,
            onOpenLocationTask = onOpenLocationTask,
            onOpenRecordLink = onOpenRecordLink,
            onOpenMessages = onOpenMessages,
            onOpenRecorder = onOpenRecorder,
            onOpenGallery = onOpenGallery,
            onOpenP1Puzzle = onOpenP1Puzzle,
            onOpenFinalChoice = onOpenFinalChoice,
        )

        // Notification Overlay on top of actual Game Home
        AnimatedVisibility(
            visible = showNotification,
            enter = slideInVertically(initialOffsetY = { -it }),
            exit = slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(20.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(20.dp))
                    .clickable { onOpenNotification() }
                    .padding(16.dp)
            ) {
                // Notification Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(AlertRed, shape = CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Messages",
                            color = CyanAccent,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = onDismissNotification) {
                        Text(text = "Dismiss", color = TextMuted, fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Notification Sender & Preview
                Text(
                    text = "UNKNOWN",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notificationPreview,
                    color = TextMuted,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun FirstContactScreenPreview() {
    ContainmentTheme {
        FirstContactScreen(
            showNotification = true,
            hasUnreadMessage = true,
            isP1Unlocked = false,
            p1Completed = false,
            p2Completed = false,
            p3Completed = false,
            onDismissNotification = {},
            onOpenNotification = {},
            onOpenMessages = {},
            onOpenRecorder = {},
            onOpenGallery = {},
            onOpenP1Puzzle = {}
        )
    }
}
