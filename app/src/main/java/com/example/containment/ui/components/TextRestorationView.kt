package com.example.containment.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted

fun computeRestoredText(text: String, progress: Float, revealOrder: List<Int>): String {
    val p = progress.coerceIn(0f, 1f)
    val count = (p * revealOrder.size).toInt().coerceIn(0, revealOrder.size)
    val revealed = revealOrder.take(count).toSet()
    return text.mapIndexed { idx, c ->
        if (c == ' ') ' '
        else if (idx in revealed) c
        else '·'
    }.joinToString("")
}

@Composable
fun TextRestorationView(
    modifier: Modifier = Modifier,
    text: String = "Save Me",
    restoreProgress: Float = 0f, // 0f to 1f
    revealOrder: List<Int> = text.indices.filter { text[it] != ' ' }
) {
    val progress = restoreProgress.coerceIn(0f, 1f)
    val displayText = computeRestoredText(text, progress, revealOrder)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(PanelBackground, shape = RoundedCornerShape(12.dp))
            .border(1.dp, BorderDark, shape = RoundedCornerShape(12.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "RECOVERY STREAM [${(progress * 100).toInt()}%]",
                color = TextMuted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = displayText,
                color = CyanAccent,
                fontSize = 16.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Preview(name = "0% Restoration", showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun TextRestoration0Preview() {
    ContainmentTheme {
        TextRestorationView(text = "Save Me", restoreProgress = 0f, revealOrder = listOf(0, 1, 2, 3, 5, 6))
    }
}

@Preview(name = "50% Restoration", showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun TextRestoration50Preview() {
    ContainmentTheme {
        TextRestorationView(text = "Save Me", restoreProgress = 0.5f, revealOrder = listOf(0, 2, 5, 1, 3, 6))
    }
}

@Preview(name = "100% Restoration", showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun TextRestoration100Preview() {
    ContainmentTheme {
        TextRestorationView(text = "Save Me", restoreProgress = 1.0f, revealOrder = listOf(0, 2, 5, 1, 3, 6))
    }
}
