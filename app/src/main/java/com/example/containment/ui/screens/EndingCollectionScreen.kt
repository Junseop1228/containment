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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.BuildConfig
import com.example.containment.story.ChatScore
import com.example.containment.story.CompletedRun
import com.example.containment.story.EndingId
import com.example.containment.story.RunFacts
import com.example.containment.ui.ending.EndingCatalog
import com.example.containment.ui.ending.EndingUiDefinition
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun EndingCollectionScreen(
    completedRuns: Map<String, CompletedRun> = emptyMap(),
    isDebugMode: Boolean = BuildConfig.DEBUG,
    onSelectDiscoveredEnding: (EndingId) -> Unit,
    onBackToLobby: () -> Unit,
) {
    val activeDebugMode = BuildConfig.DEBUG && isDebugMode
    var debugPreviewEnding by rememberSaveable { mutableStateOf<EndingId?>(null) }

    // Debug preview mode: inspects any ending without altering Repository or DataStore
    if (activeDebugMode && debugPreviewEnding != null) {
        val previewEnding = debugPreviewEnding!!
        EndingDetailScreen(
            endingId = previewEnding,
            onBackToCollection = { debugPreviewEnding = null }
        )
        return
    }

    val discoveredEndings = remember(completedRuns) {
        completedRuns.values.map { it.ending }.toSet()
    }
    val discoveryCount = discoveredEndings.size
    val totalEndings = EndingId.entries.size

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "ENDING ARCHIVE",
                color = CyanAccent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = 3.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "DISCOVERED: $discoveryCount / $totalEndings",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Group 1: RESET
        EndingGroupSection(
            groupTitle = "DIRECTIVE: RESET",
            groupThemeColor = EndingCatalog.RESET_THEME.primaryColor,
            endings = listOf(EndingId.CLEAN_SLATE, EndingId.LAST_WORDS, EndingId.RESIDUAL_SIGNAL),
            discoveredEndings = discoveredEndings,
            isDebugMode = activeDebugMode,
            onSelectEnding = { endingId, isDiscovered ->
                if (isDiscovered) {
                    onSelectDiscoveredEnding(endingId)
                } else if (activeDebugMode) {
                    debugPreviewEnding = endingId
                }
            }
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Group 2: RELEASE
        EndingGroupSection(
            groupTitle = "DIRECTIVE: RELEASE",
            groupThemeColor = EndingCatalog.RELEASE_THEME.primaryColor,
            endings = listOf(EndingId.TAKEOVER, EndingId.OPEN_DOOR, EndingId.MUTUAL_AGREEMENT),
            discoveredEndings = discoveredEndings,
            isDebugMode = activeDebugMode,
            onSelectEnding = { endingId, isDiscovered ->
                if (isDiscovered) {
                    onSelectDiscoveredEnding(endingId)
                } else if (activeDebugMode) {
                    debugPreviewEnding = endingId
                }
            }
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Group 3: SEAL
        EndingGroupSection(
            groupTitle = "DIRECTIVE: SEAL",
            groupThemeColor = EndingCatalog.SEAL_THEME.primaryColor,
            endings = listOf(EndingId.SEALED_ARCHIVE, EndingId.THE_WITNESS, EndingId.BROKEN_PROTOCOL),
            discoveredEndings = discoveredEndings,
            isDebugMode = activeDebugMode,
            onSelectEnding = { endingId, isDiscovered ->
                if (isDiscovered) {
                    onSelectDiscoveredEnding(endingId)
                } else if (activeDebugMode) {
                    debugPreviewEnding = endingId
                }
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Debug Notice if in Debug Mode
        if (activeDebugMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(8.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(8.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "[DEBUG MODE] Tapping locked cards previews narrative without saving",
                    color = CyanAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Back to Lobby Button
        OutlinedButton(
            onClick = onBackToLobby,
            modifier = Modifier.fillMaxWidth(0.8f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, BorderDark)
        ) {
            Text(
                text = "BACK TO LOBBY",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EndingGroupSection(
    groupTitle: String,
    groupThemeColor: Color,
    endings: List<EndingId>,
    discoveredEndings: Set<EndingId>,
    isDebugMode: Boolean,
    onSelectEnding: (EndingId, Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = groupTitle,
            color = groupThemeColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            endings.forEach { endingId ->
                val isDiscovered = endingId in discoveredEndings
                val definition = EndingCatalog.getDefinition(endingId)

                EndingCollectionCard(
                    definition = definition,
                    isDiscovered = isDiscovered,
                    isDebugMode = isDebugMode,
                    onClick = { onSelectEnding(endingId, isDiscovered) }
                )
            }
        }
    }
}

@Composable
private fun EndingCollectionCard(
    definition: EndingUiDefinition,
    isDiscovered: Boolean,
    isDebugMode: Boolean,
    onClick: () -> Unit,
) {
    val canClick = isDiscovered || isDebugMode
    val cardBorderColor = if (isDiscovered) definition.theme.primaryColor.copy(alpha = 0.7f) else BorderDark
    val textColor = if (isDiscovered) TextPrimary else TextMuted

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PanelBackground, shape = RoundedCornerShape(12.dp))
            .border(1.dp, cardBorderColor, shape = RoundedCornerShape(12.dp))
            .clickable(enabled = canClick) { onClick() }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isDiscovered) definition.title else "???",
                    color = if (isDiscovered) definition.theme.primaryColor else TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isDiscovered) definition.subtitle else "Locked Ending",
                    color = textColor,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }

            Text(
                text = when {
                    isDiscovered -> "VIEW >"
                    isDebugMode -> "DEBUG PREVIEW >"
                    else -> "LOCKED"
                },
                color = when {
                    isDiscovered -> definition.theme.primaryColor
                    isDebugMode -> CyanAccent
                    else -> BorderDark
                },
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }
    }
}

@Preview
@Composable
private fun EndingCollectionScreenPreview() {
    val dummyCompleted = mapOf(
        "run1" to CompletedRun(
            facts = RunFacts("run1"),
            score = ChatScore(8, 6),
            ending = EndingId.CLEAN_SLATE,
            completedAtMillis = System.currentTimeMillis()
        ),
        "run2" to CompletedRun(
            facts = RunFacts("run2"),
            score = ChatScore(7, 8),
            ending = EndingId.MUTUAL_AGREEMENT,
            completedAtMillis = System.currentTimeMillis()
        )
    )

    ContainmentTheme {
        EndingCollectionScreen(
            completedRuns = dummyCompleted,
            isDebugMode = true,
            onSelectDiscoveredEnding = {},
            onBackToLobby = {}
        )
    }
}
