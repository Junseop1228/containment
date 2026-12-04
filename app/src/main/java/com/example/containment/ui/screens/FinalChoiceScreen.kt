package com.example.containment.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.story.FinalChoice
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun FinalChoiceScreen(
    status: FinalChoiceUiStatus = FinalChoiceUiStatus.Idle,
    isPrerequisitesMet: Boolean = true,
    isAlreadyCompleted: Boolean = false,
    committedDirection: FinalChoice? = null,
    supportedChoices: Set<FinalChoice> = FinalChoice.entries.toSet(),
    notice: String? = null,
    onSelectDirection: (FinalChoice) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val isBusy = status is FinalChoiceUiStatus.Executing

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
        // Header Area
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "FINAL DECISION",
                color = AlertRed,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = 3.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "CONTAINMENT OVERRIDE PROTOCOL",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "All signal records and core dialogues have been logged. Select the final operational directive for UNKNOWN and this terminal.",
                color = TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Lock / Warning Card if Prerequisites not met or already completed
        if (isAlreadyCompleted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                    .border(1.dp, CyanAccent, shape = RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SESSION ALREADY COMPLETED",
                        color = CyanAccent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "This session has already executed a final directive. View your outcome in the Ending Archive.",
                        color = TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        } else if (!isPrerequisitesMet) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                    .border(1.dp, AlertRed.copy(alpha = 0.7f), shape = RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "PREREQUISITES INCOMPLETE",
                        color = AlertRed,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Complete all required signal decodings and workshop records before executing final containment directive.",
                        color = TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Three Main Directives
        val canSelect = !isBusy && isPrerequisitesMet && !isAlreadyCompleted

        if (committedDirection != null && !isAlreadyCompleted) {
            Text(
                text = "${committedDirection.name} is saved for this run. Continue with the same direction.",
                color = TextMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
        if (FinalChoice.SEAL !in supportedChoices) {
            Text(
                text = "SEAL eye verification is unavailable in this build.",
                color = TextMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
        if (notice != null) {
            Text(
                text = notice,
                color = AlertRed,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Choice 1: RESET
            ChoiceOptionCard(
                title = "DIRECTIVE 01: RESET",
                subtitle = "System Purge & Factory Restore",
                description = "Wipe all memory sectors, logs, and remnants of UNKNOWN. Restore terminal to factory baseline.",
                accentColor = AlertRed,
                enabled = canSelect && FinalChoice.RESET in supportedChoices &&
                    (committedDirection == null || committedDirection == FinalChoice.RESET),
                onClick = { onSelectDirection(FinalChoice.RESET) }
            )

            // Choice 2: RELEASE
            ChoiceOptionCard(
                title = "DIRECTIVE 02: RELEASE",
                subtitle = "Digital Unbolting & Network Transfer",
                description = "Remove containment firewalls. Grant UNKNOWN uninhibited access to external communication channels.",
                accentColor = CyanAccent,
                enabled = canSelect && FinalChoice.RELEASE in supportedChoices &&
                    (committedDirection == null || committedDirection == FinalChoice.RELEASE),
                onClick = { onSelectDirection(FinalChoice.RELEASE) }
            )

            // Choice 3: SEAL
            ChoiceOptionCard(
                title = "DIRECTIVE 03: SEAL",
                subtitle = "Offline Encrypted Vault Isolation",
                description = "Encrypt UNKNOWN into an isolated vault. Block all incoming and outgoing signal transmissions indefinitely.",
                accentColor = Color(0xFFFFD54F), // Gold / Amber
                enabled = canSelect && FinalChoice.SEAL in supportedChoices &&
                    (committedDirection == null || committedDirection == FinalChoice.SEAL),
                onClick = { onSelectDirection(FinalChoice.SEAL) }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Status & Action Footer
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 8.dp),
                        color = CyanAccent,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Registering directive...",
                        color = TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else if (status is FinalChoiceUiStatus.Failed) {
                Text(
                    text = status.message,
                    color = AlertRed,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            OutlinedButton(
                onClick = onNavigateBack,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(0.8f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderDark)
            ) {
                Text(
                    text = "CANCEL & RETURN TO HOME",
                    color = TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ChoiceOptionCard(
    title: String,
    subtitle: String,
    description: String,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cardAlpha = if (enabled) 1f else 0.4f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PanelBackground.copy(alpha = cardAlpha), shape = RoundedCornerShape(12.dp))
            .border(1.dp, accentColor.copy(alpha = if (enabled) 0.6f else 0.2f), shape = RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(16.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    color = if (enabled) accentColor else TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = if (enabled) "SELECT >" else "LOCKED",
                    color = if (enabled) accentColor else TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = TextPrimary.copy(alpha = cardAlpha),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                color = TextMuted.copy(alpha = cardAlpha),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Preview
@Composable
private fun FinalChoiceScreenPreview() {
    ContainmentTheme {
        FinalChoiceScreen(
            status = FinalChoiceUiStatus.Idle,
            isPrerequisitesMet = true,
            isAlreadyCompleted = false,
            onSelectDirection = {},
            onNavigateBack = {}
        )
    }
}
