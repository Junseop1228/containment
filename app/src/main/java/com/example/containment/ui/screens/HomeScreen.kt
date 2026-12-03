package com.example.containment.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Composable
fun HomeScreen(
    isP1Unlocked: Boolean = true,
    hasUnreadMessage: Boolean = true,
    p1Completed: Boolean = false,
    p2Completed: Boolean = false,
    p3Completed: Boolean = false,
    weatherState: HomeWeatherUiState = HomeWeatherUiState.Initial,
    onRefreshWeather: () -> Unit = {},
    onOpenMessages: () -> Unit,
    onOpenRecorder: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenP1Puzzle: () -> Unit,
    onOpenFinalChoice: (() -> Unit)? = null,
    onOpenWeatherTask: (() -> Unit)? = null,
    onOpenLocationTask: (() -> Unit)? = null,
    onOpenRecordLink: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Clock & Date Widget (One UI Home Launcher Style)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "03:17",
                color = TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Light,
                fontSize = 48.sp
            )
            Text(
                text = "Monday, November 4",
                color = TextMuted,
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Home Weather Card
        HomeWeatherCard(
            state = weatherState,
            onRefresh = onRefreshWeather,
            onOpenWeatherTask = onOpenWeatherTask
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Main App Grid (3x2 Layout)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Row 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                OneUiAppIcon(
                    label = "Messages",
                    iconType = IconType.MESSAGES,
                    hasBadge = hasUnreadMessage,
                    isCompleted = true,
                    onClick = onOpenMessages
                )
                OneUiAppIcon(
                    label = "Recorder",
                    iconType = IconType.RECORDER,
                    isCompleted = p2Completed,
                    onClick = onOpenRecorder
                )
                OneUiAppIcon(
                    label = "Gallery",
                    iconType = IconType.GALLERY,
                    isCompleted = p3Completed,
                    onClick = onOpenGallery
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Row 2
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                OneUiAppIcon(
                    label = "Maps",
                    iconType = IconType.MAPS,
                    isCompleted = false,
                    onClick = { onOpenLocationTask?.invoke() }
                )
                OneUiAppIcon(
                    label = "Link",
                    iconType = IconType.LINK,
                    isCompleted = false,
                    onClick = { onOpenRecordLink?.invoke() }
                )
                OneUiAppIcon(
                    label = "Archive",
                    iconType = IconType.ARCHIVE,
                    isCompleted = onOpenFinalChoice != null,
                    onClick = { onOpenFinalChoice?.invoke() },
                )
                OneUiAppIcon(
                    label = "Containment",
                    iconType = if (isP1Unlocked) IconType.CONTAINMENT_UNLOCKED else IconType.CONTAINMENT_LOCKED,
                    isCompleted = isP1Unlocked,
                    onClick = {
                        if (isP1Unlocked) {
                            onOpenP1Puzzle()
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

private enum class IconType {
    MESSAGES, RECORDER, GALLERY, FILES, DEVICE_INFO, MAPS, LINK, ARCHIVE, CONTAINMENT_LOCKED, CONTAINMENT_UNLOCKED
}

@Composable
private fun OneUiAppIcon(
    label: String,
    iconType: IconType,
    hasBadge: Boolean = false,
    isCompleted: Boolean = false,
    showLabel: Boolean = true,
    onClick: () -> Unit
) {
    val iconColor = if (isCompleted) CyanAccent else TextPrimary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .background(PanelBackground, shape = RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Draw clean One UI style vector icon
            Canvas(modifier = Modifier.size(28.dp)) {
                val w = size.width
                val h = size.height

                when (iconType) {
                    IconType.MESSAGES -> {
                        // Speech bubble icon
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(0f, 0f),
                            size = Size(w, h * 0.75f),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        val path = Path().apply {
                            moveTo(w * 0.2f, h * 0.75f)
                            lineTo(w * 0.1f, h)
                            lineTo(w * 0.4f, h * 0.75f)
                            close()
                        }
                        drawPath(path, color = iconColor)
                    }

                    IconType.RECORDER -> {
                        // Microphone icon
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(w * 0.35f, h * 0.15f),
                            size = Size(w * 0.3f, h * 0.45f),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawArc(
                            color = iconColor,
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(w * 0.2f, h * 0.3f),
                            size = Size(w * 0.6f, h * 0.4f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawLine(color = iconColor, start = Offset(w * 0.5f, h * 0.7f), end = Offset(w * 0.5f, h * 0.9f), strokeWidth = 2.dp.toPx())
                    }

                    IconType.GALLERY -> {
                        // Picture frame icon
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(w * 0.1f, h * 0.15f),
                            size = Size(w * 0.8f, h * 0.7f),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(color = iconColor, radius = 3.dp.toPx(), center = Offset(w * 0.35f, h * 0.35f))
                        val path = Path().apply {
                            moveTo(w * 0.1f, h * 0.7f)
                            lineTo(w * 0.4f, h * 0.45f)
                            lineTo(w * 0.6f, h * 0.65f)
                            lineTo(w * 0.8f, h * 0.5f)
                            lineTo(w * 0.9f, h * 0.85f)
                        }
                        drawPath(path, color = iconColor, style = Stroke(width = 2.dp.toPx()))
                    }

                    IconType.FILES -> {
                        // Folder icon
                        val path = Path().apply {
                            moveTo(0f, h * 0.2f)
                            lineTo(w * 0.4f, h * 0.2f)
                            lineTo(w * 0.55f, h * 0.35f)
                            lineTo(w, h * 0.35f)
                            lineTo(w, h * 0.9f)
                            lineTo(0f, h * 0.9f)
                            close()
                        }
                        drawPath(path, color = iconColor, style = Stroke(width = 2.dp.toPx()))
                    }

                    IconType.DEVICE_INFO -> {
                        // Phone icon
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(w * 0.2f, 0f),
                            size = Size(w * 0.6f, h),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(color = iconColor, radius = 2.dp.toPx(), center = Offset(w * 0.5f, h * 0.85f))
                    }

                    IconType.MAPS -> {
                        // Map / Location pin icon
                        drawArc(
                            color = iconColor,
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            topLeft = Offset(w * 0.2f, h * 0.1f),
                            size = Size(w * 0.6f, h * 0.5f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        val path = Path().apply {
                            moveTo(w * 0.23f, h * 0.45f)
                            lineTo(w * 0.5f, h * 0.85f)
                            lineTo(w * 0.77f, h * 0.45f)
                        }
                        drawPath(path, color = iconColor, style = Stroke(width = 2.dp.toPx()))
                        drawCircle(color = iconColor, radius = 3.dp.toPx(), center = Offset(w * 0.5f, h * 0.35f))
                    }

                    IconType.LINK -> {
                        // Two overlapping rounded chain links
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(w * 0.1f, h * 0.15f),
                            size = Size(w * 0.55f, h * 0.45f),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(w * 0.35f, h * 0.4f),
                            size = Size(w * 0.55f, h * 0.45f),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    IconType.ARCHIVE -> {
                        // Box icon
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(0f, h * 0.2f),
                            size = Size(w, h * 0.7f),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawLine(color = iconColor, start = Offset(w * 0.3f, h * 0.45f), end = Offset(w * 0.7f, h * 0.45f), strokeWidth = 2.dp.toPx())
                    }

                    IconType.CONTAINMENT_LOCKED -> {
                        // Lock icon
                        drawRoundRect(
                            color = TextMuted,
                            topLeft = Offset(w * 0.15f, h * 0.4f),
                            size = Size(w * 0.7f, h * 0.55f),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawArc(
                            color = TextMuted,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(w * 0.25f, h * 0.15f),
                            size = Size(w * 0.5f, h * 0.5f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    IconType.CONTAINMENT_UNLOCKED -> {
                        // Shield core icon
                        val path = Path().apply {
                            moveTo(w * 0.5f, 0f)
                            lineTo(w, h * 0.25f)
                            lineTo(w, h * 0.65f)
                            lineTo(w * 0.5f, h)
                            lineTo(0f, h * 0.65f)
                            lineTo(0f, h * 0.25f)
                            close()
                        }
                        drawPath(path, color = iconColor, style = Stroke(width = 2.dp.toPx()))
                        drawCircle(color = iconColor, radius = 4.dp.toPx(), center = Offset(w * 0.5f, h * 0.5f))
                    }
                }
            }

            if (hasBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(10.dp)
                        .background(AlertRed, shape = CircleShape)
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                color = TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    ContainmentTheme {
        HomeScreen(
            isP1Unlocked = true,
            hasUnreadMessage = true,
            p1Completed = true,
            p2Completed = false,
            p3Completed = false,
            weatherState = HomeWeatherUiState.Success(
                temperatureC = 18.5,
                observedAt = "2026-11-04T03:00",
                locationName = "Seoul"
            ),
            onRefreshWeather = {},
            onOpenMessages = {},
            onOpenRecorder = {},
            onOpenGallery = {},
            onOpenP1Puzzle = {}
        )
    }
}
