package com.example.containment.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.BuildConfig
import com.example.containment.story.FinalChoice
import com.example.containment.ui.ending.EndingCatalog
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun FinalOperationScreen(
    choice: FinalChoice,
    status: FinalChoiceUiStatus = FinalChoiceUiStatus.Idle,
    isDebugMode: Boolean = BuildConfig.DEBUG,
    onOperationSuccess: () -> Unit,
    onDebugPreviewWithoutSave: (() -> Unit)? = null,
    onCancel: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val isExecuting = status is FinalChoiceUiStatus.Executing

    // Intercept system back during execution
    BackHandler(enabled = isExecuting) { /* Block system back while save is executing */ }

    val theme = when (choice) {
        FinalChoice.RESET -> EndingCatalog.RESET_THEME
        FinalChoice.RELEASE -> EndingCatalog.RELEASE_THEME
        FinalChoice.SEAL -> EndingCatalog.SEAL_THEME
    }

    val (operationTitle, operationInstructions) = when (choice) {
        FinalChoice.RESET -> Pair(
            "PURGE SEQUENCE GUIDANCE",
            "To complete the factory purge, execute the hardware wipe alignment. Ensure phone orientation matches system zero before triggering reset."
        )
        FinalChoice.RELEASE -> Pair(
            "UNBOLTING SEQUENCE GUIDANCE",
            "To complete digital release, align the network frequency resonance. Maintain steady posture while unlocking the firewall."
        )
        FinalChoice.SEAL -> Pair(
            "ISOLATION SEQUENCE GUIDANCE",
            "To seal the offline vault, execute the shielding sequence. Lock the device sensors into isolated orientation."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "FINAL DEVICE OPERATION",
                color = theme.primaryColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = theme.tagText,
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                letterSpacing = 1.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Operation Guidance Box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelBackground, shape = RoundedCornerShape(16.dp))
                .border(1.dp, theme.primaryColor.copy(alpha = 0.8f), shape = RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = operationTitle,
                color = theme.primaryColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = operationInstructions,
                color = TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Pulse Indicator / Waiting State
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(theme.cardBackground, shape = RoundedCornerShape(40.dp))
                    .border(2.dp, theme.primaryColor, shape = RoundedCornerShape(40.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (isExecuting) {
                    CircularProgressIndicator(
                        color = theme.primaryColor,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(40.dp)
                    )
                } else {
                    Text(
                        text = choice.name.take(3),
                        color = theme.primaryColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isExecuting) "Committing Final Execution..." else "Awaiting Device Operation Signal...",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Debug Preview Action (Debug Mode Only)
        if (isDebugMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "[DEBUG TOOL] SIMULATE / PREVIEW",
                    color = CyanAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onDebugPreviewWithoutSave != null) {
                        Button(
                            onClick = onDebugPreviewWithoutSave,
                            enabled = !isExecuting,
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "PREVIEW (NO SAVE)",
                                color = Color.Black,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Button(
                        onClick = onOperationSuccess,
                        enabled = !isExecuting,
                        colors = ButtonDefaults.buttonColors(containerColor = theme.primaryColor),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "SIMULATE SAVE",
                            color = Color.Black,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Status Error message if any
        if (status is FinalChoiceUiStatus.Failed) {
            Text(
                text = status.message,
                color = AlertRed,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        // Cancel Button (Does not commit complete command)
        OutlinedButton(
            onClick = onCancel,
            enabled = !isExecuting,
            modifier = Modifier.fillMaxWidth(0.8f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, BorderDark)
        ) {
            Text(
                text = "CHANGE DIRECTION",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Preview
@Composable
private fun FinalOperationScreenPreview() {
    ContainmentTheme {
        FinalOperationScreen(
            choice = FinalChoice.RESET,
            status = FinalChoiceUiStatus.Idle,
            isDebugMode = true,
            onOperationSuccess = {},
            onCancel = {}
        )
    }
}
