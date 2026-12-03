package com.example.containment.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.example.containment.story.FinalChoice
import com.example.containment.judge.JudgeConfig
import com.example.containment.ui.ending.EndingCatalog
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun FinalOperationScreen(
    choice: FinalChoice,
    status: FinalChoiceUiStatus = FinalChoiceUiStatus.Idle,
    onRetrySave: (() -> Unit)? = null,
    onCancel: (() -> Unit)?,
    operationContent: (@Composable () -> Unit)? = null,
) {
    val scrollState = rememberScrollState()
    val isExecuting = status is FinalChoiceUiStatus.Executing

    BackHandler { onCancel?.invoke() }

    val theme = when (choice) {
        FinalChoice.RESET -> EndingCatalog.RESET_THEME
        FinalChoice.RELEASE -> EndingCatalog.RELEASE_THEME
        FinalChoice.SEAL -> EndingCatalog.SEAL_THEME
    }

    val holdSeconds = JudgeConfig.FINAL_HOLD_DURATION_MS / 1000L
    val (operationTitle, operationInstructions) = when (choice) {
        FinalChoice.RESET -> Pair(
            "PURGE SEQUENCE GUIDANCE",
            "Turn the screen toward the floor and hold it still for $holdSeconds seconds. Press Start before beginning."
        )
        FinalChoice.RELEASE -> Pair(
            "UNBOLTING SEQUENCE GUIDANCE",
            "Keep the screen upright, rotate the phone ${JudgeConfig.FINAL_RELEASE_TARGET_DEG.toInt()}° clockwise, and hold for $holdSeconds seconds. Press Start before beginning."
        )
        FinalChoice.SEAL -> Pair(
            "ISOLATION SEQUENCE GUIDANCE",
            "Face the front camera and close both eyes for $holdSeconds seconds. Eye verification must be available before this operation can complete."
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

            if (status == FinalChoiceUiStatus.Idle && operationContent != null) {
                operationContent()
            } else {
                // Waiting, save progress, and save failure remain independent of input collection.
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
                    text = when (status) {
                        FinalChoiceUiStatus.Executing -> "Committing Final Execution..."
                        FinalChoiceUiStatus.Completed -> "Final Execution Saved"
                        is FinalChoiceUiStatus.Failed -> "Final Execution Interrupted"
                        else -> "Awaiting Device Operation Signal..."
                    },
                    color = TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (status is FinalChoiceUiStatus.Failed && onRetrySave != null) {
            Button(
                onClick = onRetrySave,
                enabled = !isExecuting,
                colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(0.8f)
            ) {
                Text(
                    text = "RETRY SAVE",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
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
            onClick = { onCancel?.invoke() },
            enabled = onCancel != null,
            modifier = Modifier.fillMaxWidth(0.8f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, BorderDark)
        ) {
            Text(
                text = "RETURN TO FINAL CHOICE",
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
            onCancel = {}
        )
    }
}
