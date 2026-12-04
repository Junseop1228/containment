package com.example.containment.ui.screens.puzzles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.containment.judge.JudgeConfig
import com.example.containment.ui.theme.*

/** Shows the existing verified phrase. No new audio or narrative is synthesized. */
@Composable
fun P4ResultScreen(onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(DarkBackground)
        .windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
        .padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Text("VOICE FRAGMENT RESTORED", color = CyanAccent, fontFamily = FontFamily.Monospace)
        Text("Recovered phrase", color = TextMuted)
        Text(JudgeConfig.P4_ANSWER_PHRASE, color = TextPrimary, fontFamily = FontFamily.Monospace)
        Button(onClick = onClose) { Text("RETURN HOME") }
    }
}

@Preview
@Composable
private fun P4ResultPreview() {
    ContainmentTheme { P4ResultScreen({}) }
}
