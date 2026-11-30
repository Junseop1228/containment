package com.example.containment.ui.screens.tasks

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.containment.weather.DailyWeatherCheckScheduler

private val ScreenBackground = Color(0xFF08080A)
private val PanelBackground = Color(0xFF13131A)
private val CyanAccent = Color(0xFF00E5FF)
private val TextPrimary = Color(0xFFEEEEEE)
private val TextSecondary = Color(0xFF888899)
private val WarningRed = Color(0xFFFF5252)

@Composable
fun WeatherTaskScreen(
    state: WeatherTaskUiState,
    dailyCheckStatus: DailyCheckStatus = DailyCheckStatus.NotScheduled,
    onCheckClicked: () -> Unit,
    onRetryRecordClicked: () -> Unit,
    onUpdateDailyCheckStatus: (DailyCheckStatus) -> Unit = {},
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        DailyWeatherCheckScheduler.schedule(context)
        val notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled() && granted
        if (notificationsAllowed) {
            onUpdateDailyCheckStatus(DailyCheckStatus.EnabledNotificationsAllowed)
        } else {
            onUpdateDailyCheckStatus(DailyCheckStatus.EnabledNotificationsBlocked)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClicked) {
                    Text(
                        text = "◀",
                        color = CyanAccent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "WEATHER TASK",
                    color = CyanAccent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Guidance Panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "TODAY'S TARGET TEMPERATURE",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = getGuidanceText(state),
                        color = if (state is WeatherTaskUiState.Mismatch ||
                            state is WeatherTaskUiState.RecordFailed ||
                            state is WeatherTaskUiState.NotAccepted ||
                            state is WeatherTaskUiState.NoNetwork ||
                            state is WeatherTaskUiState.Unavailable
                        ) WarningRed else TextSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Main Action Area
            when (state) {
                is WeatherTaskUiState.Checking, is WeatherTaskUiState.Recording -> {
                    CircularProgressIndicator(color = CyanAccent)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (state is WeatherTaskUiState.Recording) "RECORDING WEATHER CLUE..." else "FETCHING TEMPERATURE...",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                is WeatherTaskUiState.RecordFailed -> {
                    Button(
                        onClick = onRetryRecordClicked,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ScreenBackground)
                    ) {
                        Text("RETRY RECORDING", fontWeight = FontWeight.Bold)
                    }
                }
                is WeatherTaskUiState.Completed, is WeatherTaskUiState.NotAccepted -> {
                    // Hide action button on Completed and NotAccepted
                }
                else -> {
                    Button(
                        onClick = onCheckClicked,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ScreenBackground)
                    ) {
                        Text("CHECK TEMPERATURE", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Enable Daily Check Button
            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        DailyWeatherCheckScheduler.schedule(context)
                        val notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
                        if (notificationsAllowed) {
                            onUpdateDailyCheckStatus(DailyCheckStatus.EnabledNotificationsAllowed)
                        } else {
                            onUpdateDailyCheckStatus(DailyCheckStatus.EnabledNotificationsBlocked)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("ENABLE DAILY CHECK", color = CyanAccent)
            }

            if (dailyCheckStatus !is DailyCheckStatus.NotScheduled) {
                Spacer(modifier = Modifier.height(8.dp))
                val statusText = when (dailyCheckStatus) {
                    DailyCheckStatus.EnabledNotificationsAllowed -> "Daily check enabled."
                    DailyCheckStatus.EnabledNotificationsBlocked -> "Daily check enabled, but notifications are blocked."
                    DailyCheckStatus.NotScheduled -> ""
                }
                Text(
                    text = statusText,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

private fun getGuidanceText(state: WeatherTaskUiState): String {
    return when (state) {
        is WeatherTaskUiState.Idle -> "Today's target: ${state.targetC}°C. Press 'Check Temperature' to compare with current weather."
        WeatherTaskUiState.Checking -> "Fetching current temperature..."
        WeatherTaskUiState.Recording -> "Verifying weather clue..."
        WeatherTaskUiState.Completed -> "Weather clue unlocked. Today's target temperature verified."
        is WeatherTaskUiState.Mismatch -> "Current temperature is ${state.roundedCurrentC}°C, but today's target is ${state.targetC}°C."
        WeatherTaskUiState.NoNetwork -> "No network connection available. Please check your internet connection."
        WeatherTaskUiState.Timeout -> "Weather request timed out. Please try again."
        is WeatherTaskUiState.HttpError -> "Weather service returned error code ${state.statusCode}."
        WeatherTaskUiState.ParseError -> "Unable to parse weather response data."
        WeatherTaskUiState.Unavailable -> "Unable to fetch current temperature."
        WeatherTaskUiState.InvalidInput -> "Invalid temperature reading received."
        is WeatherTaskUiState.RecordFailed -> "Failed to save weather clue: ${state.message}"
        is WeatherTaskUiState.NotAccepted -> "Weather clue rejected: ${state.reason}"
    }
}

@Preview
@Composable
private fun WeatherTaskScreenIdlePreview() {
    WeatherTaskScreen(
        state = WeatherTaskUiState.Idle(3),
        onCheckClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun WeatherTaskScreenMismatchPreview() {
    WeatherTaskScreen(
        state = WeatherTaskUiState.Mismatch(targetC = 3, roundedCurrentC = -1),
        onCheckClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun WeatherTaskScreenNoNetworkPreview() {
    WeatherTaskScreen(
        state = WeatherTaskUiState.NoNetwork,
        onCheckClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun WeatherTaskScreenCompletedPreview() {
    WeatherTaskScreen(
        state = WeatherTaskUiState.Completed,
        dailyCheckStatus = DailyCheckStatus.EnabledNotificationsAllowed,
        onCheckClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}
