package com.example.containment.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.story.EndingId
import com.example.containment.ui.ending.EndingArtworkView
import com.example.containment.ui.ending.EndingCatalog
import com.example.containment.ui.ending.EndingStatsCalculator
import com.example.containment.ui.ending.EndingStatsState
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun EndingDetailScreen(
    endingId: EndingId,
    statsState: EndingStatsState = EndingStatsState.Unconnected,
    onRetryStats: (() -> Unit)? = null,
    onBackToCollection: () -> Unit,
) {
    val definition = remember(endingId) { EndingCatalog.getDefinition(endingId) }
    val theme = definition.theme

    var isReplaying by rememberSaveable(endingId.name) { mutableStateOf(false) }

    // Render EndingResultScreen in pure Replay mode without creating fake CompletedRun or fake score models
    if (isReplaying) {
        EndingResultScreen(
            endingId = endingId,
            isReplay = true,
            statsState = statsState,
            onRetryStats = onRetryStats,
            onBackToDetail = { isReplaying = false }
        )
        return
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.backgroundColor)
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
                text = "DISCOVERED ENDING ARCHIVE",
                color = theme.primaryColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = definition.conceptTag,
                color = theme.accentGlow,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = definition.title,
                color = TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = definition.subtitle,
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Abstract Digital Artwork View
        EndingArtworkView(
            artType = definition.artType,
            theme = theme,
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Central Narrative Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.cardBackground, shape = RoundedCornerShape(16.dp))
                .border(1.5.dp, theme.primaryColor.copy(alpha = 0.8f), shape = RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "NARRATIVE RECORD",
                color = theme.primaryColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = definition.fullNarrative,
                color = TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Statistics Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                .border(1.dp, BorderDark, shape = RoundedCornerShape(12.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "GLOBAL DISCOVERY STATS",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            when (statsState) {
                is EndingStatsState.Unconnected -> {
                    Text(
                        text = "Statistics offline (Development mode)",
                        color = TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                is EndingStatsState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = CyanAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Retrieving statistics...",
                            color = TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
                is EndingStatsState.Success -> {
                    Text(
                        text = statsState.formattedPlayerCount(),
                        color = TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = statsState.formattedPercentage(),
                        color = theme.primaryColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
                is EndingStatsState.NoDiscoveries -> {
                    Text(
                        text = "No ending discovery statistics collected yet.",
                        color = TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                is EndingStatsState.Unavailable -> {
                    Text(
                        text = "Ending statistics are not yet available.",
                        color = TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                is EndingStatsState.Error -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Unable to load statistics",
                            color = TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        if (onRetryStats != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = onRetryStats) {
                                Text(
                                    text = "[ RETRY ]",
                                    color = theme.primaryColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Action Buttons
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { isReplaying = true },
                colors = ButtonDefaults.buttonColors(containerColor = theme.primaryColor),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "REPLAY ENDING",
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            OutlinedButton(
                onClick = onBackToCollection,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "BACK TO COLLECTION",
                    color = TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview
@Composable
private fun EndingDetailScreenPreview() {
    val mockStats = EndingStatsCalculator.mockStats(EndingId.CLEAN_SLATE)

    ContainmentTheme {
        EndingDetailScreen(
            endingId = EndingId.CLEAN_SLATE,
            statsState = mockStats,
            onBackToCollection = {}
        )
    }
}
