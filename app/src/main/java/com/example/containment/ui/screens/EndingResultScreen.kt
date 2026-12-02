package com.example.containment.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.story.ChatScore
import com.example.containment.story.CompletedRun
import com.example.containment.story.EndingId
import com.example.containment.story.RunFacts
import com.example.containment.ui.ending.EndingArtworkView
import com.example.containment.ui.ending.EndingCatalog
import com.example.containment.ui.ending.EndingStatsCalculator
import com.example.containment.ui.ending.EndingStatsState
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.launch

@Composable
fun EndingResultScreen(
    endingId: EndingId,
    completedRun: CompletedRun? = null,
    isReplay: Boolean = false,
    statsState: EndingStatsState = EndingStatsState.Unconnected,
    onRetryStats: (() -> Unit)? = null,
    onViewMyEndings: ((EndingId) -> Unit)? = null,
    onBackToLobby: (() -> Unit)? = null,
    onBackToDetail: (() -> Unit)? = null,
) {
    // Intercept system back button based on mode
    BackHandler {
        if (isReplay) {
            onBackToDetail?.invoke()
        } else {
            onBackToLobby?.invoke()
        }
    }

    val definition = remember(endingId) { EndingCatalog.getDefinition(endingId) }
    val theme = definition.theme
    val paragraphs = definition.narrativeParagraphs

    val sessionKey = remember(endingId, isReplay) { "${endingId.name}_$isReplay" }
    var paragraphIndex by rememberSaveable(sessionKey) { mutableIntStateOf(0) }
    var presentationFinished by rememberSaveable(sessionKey) { mutableStateOf(false) }
    var isParagraphFading by remember { mutableStateOf(true) }

    val fadeAlpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Trigger fade-in animation for each paragraph transition
    LaunchedEffect(paragraphIndex, presentationFinished) {
        if (!presentationFinished) {
            isParagraphFading = true
            fadeAlpha.snapTo(0f)
            fadeAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200)
            )
            isParagraphFading = false
        }
    }

    fun handleParagraphTap() {
        if (presentationFinished) return

        if (isParagraphFading) {
            // Tap during fade-in: finish current paragraph fade immediately
            scope.launch {
                fadeAlpha.snapTo(1f)
                isParagraphFading = false
            }
        } else {
            // Tap when current paragraph is visible: advance to next paragraph or complete
            if (paragraphIndex < paragraphs.lastIndex) {
                scope.launch {
                    fadeAlpha.snapTo(0f)
                    paragraphIndex++
                }
            } else {
                presentationFinished = true
            }
        }
    }

    fun skipPresentation() {
        scope.launch {
            fadeAlpha.snapTo(1f)
            isParagraphFading = false
            presentationFinished = true
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.backgroundColor)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .clickable { handleParagraphTap() }
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isReplay) "ENDING REPLAY" else "RUN COMPLETED",
                    color = theme.primaryColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 2.sp
                )

                if (!presentationFinished) {
                    TextButton(onClick = { skipPresentation() }) {
                        Text(
                            text = "SKIP >",
                            color = TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Concept Tag & Ending Title
            Text(
                text = definition.conceptTag,
                color = theme.accentGlow,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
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

        // Central Interactive Narrative Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.cardBackground, shape = RoundedCornerShape(16.dp))
                .border(1.5.dp, theme.primaryColor.copy(alpha = 0.8f), shape = RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "NARRATIVE OUTCOME",
                color = theme.primaryColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (!presentationFinished) {
                // Interactive paragraph presentation mode
                val currentText = paragraphs.getOrElse(paragraphIndex) { "" }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(fadeAlpha.value)
                        .semantics {
                            contentDescription = "Paragraph ${paragraphIndex + 1} of ${paragraphs.size}: $currentText"
                        }
                ) {
                    Text(
                        text = currentText,
                        color = TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                val tapPromptText = when {
                    isParagraphFading -> "[ TAP TO REVEAL FULLY ]"
                    paragraphIndex < paragraphs.lastIndex -> "[ TAP FOR NEXT PARAGRAPH ]"
                    else -> "[ TAP TO COMPLETE ]"
                }

                Text(
                    text = tapPromptText,
                    color = theme.primaryColor,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                // Full narrative view when presentation is finished or skipped
                Text(
                    text = definition.fullNarrative,
                    color = TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics {
                        contentDescription = "Full narrative for ${definition.title}"
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Post-presentation Content (Stats & Action Buttons)
        AnimatedVisibility(
            visible = presentationFinished,
            enter = fadeIn() + slideInVertically { it / 2 }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                completedRun?.let { run ->
                    Text(
                        text = "Trust ${run.score.trust}  ·  Control ${run.score.control}",
                        color = TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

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

                Spacer(modifier = Modifier.height(20.dp))

                // Action Buttons
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isReplay) {
                        Button(
                            onClick = { onBackToDetail?.invoke() },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primaryColor),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "RETURN TO DETAIL",
                                color = Color.Black,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        Button(
                            onClick = { onViewMyEndings?.invoke(endingId) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primaryColor),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "VIEW MY ENDINGS",
                                color = Color.Black,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        OutlinedButton(
                            onClick = { onBackToLobby?.invoke() },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "BACK TO LOBBY",
                                color = TextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun EndingResultScreenPreview() {
    val dummyRun = CompletedRun(
        facts = RunFacts("run_01"),
        score = ChatScore(8, 7),
        ending = EndingId.MUTUAL_AGREEMENT,
        completedAtMillis = System.currentTimeMillis()
    )
    val mockStats = EndingStatsCalculator.mockStats(EndingId.MUTUAL_AGREEMENT)

    ContainmentTheme {
        EndingResultScreen(
            endingId = EndingId.MUTUAL_AGREEMENT,
            completedRun = dummyRun,
            isReplay = false,
            statsState = mockStats,
            onViewMyEndings = {},
            onBackToLobby = {}
        )
    }
}
