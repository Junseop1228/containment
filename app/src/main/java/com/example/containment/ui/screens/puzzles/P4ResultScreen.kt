package com.example.containment.ui.screens.puzzles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.example.containment.ui.screens.recordBodyVisibility
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.containment.judge.JudgeConfig
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.ui.screens.ProgressSaveError
import com.example.containment.ui.screens.rememberDisplayedRecord
import com.example.containment.ui.theme.*

/** Shows the existing verified phrase. No new audio or narrative is synthesized. */
@Composable
fun P4ResultScreen(
    repository: ProgressRepository?,
    runId: String,
    onClose: () -> Unit,
    saves: AccountLocalSaves? = null,
    ready: AccountSaveState.Ready? = null,
) {
    val bodyVisible = remember { mutableStateOf(false) }
    val action = rememberDisplayedRecord(repository, runId, ProgressEvent.P4ResultViewed, saves, ready, enabled = bodyVisible.value)
    Column(Modifier.fillMaxSize().background(DarkBackground)
        .windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
        .padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Text("VOICE FRAGMENT RESTORED", color = CyanAccent, fontFamily = FontFamily.Monospace)
        Text("Recovered phrase", color = TextMuted)
        Text(JudgeConfig.P4_ANSWER_PHRASE, modifier = recordBodyVisibility(bodyVisible), color = TextPrimary, fontFamily = FontFamily.Monospace)
        ProgressSaveError(action)
        Button(onClick = onClose) { Text("RETURN HOME") }
    }
}

@Preview
@Composable
private fun P4ResultPreview() {
    ContainmentTheme { P4ResultScreen(null, "preview", {}) }
}
