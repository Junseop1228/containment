package com.example.containment.ui.ending

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import java.text.NumberFormat
import java.util.Locale

/** Discovery share uses the existing aggregate denominator, never the number of accounts. */
@Composable
fun EndingStatsCard(
    state: EndingStatsState,
    accent: Color,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .background(PanelBackground, RoundedCornerShape(16.dp))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("GLOBAL DISCOVERY STATS", color = accent, fontFamily = FontFamily.Monospace,
            fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            textAlign = TextAlign.Start)
        when (state) {
            is EndingStatsState.Success -> {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // Keep the headline on one line even on narrow screens with large system text.
                    val numberSize = minOf(56f, maxWidth.value / (LocalDensity.current.fontScale * 4.2f))
                    Text(
                        text = buildAnnotatedString {
                            append(String.format(Locale.US, "%.2f", state.percentage))
                            withStyle(SpanStyle(fontSize = (numberSize * 0.45f).sp, color = accent)) {
                                append(" %")
                            }
                        },
                        color = TextPrimary,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = numberSize.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                StatsCaption("of all ending discoveries")
                LinearProgressIndicator(
                    progress = { (state.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = accent,
                    trackColor = BorderDark,
                )
                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = BorderDark)
                Text(NumberFormat.getNumberInstance(Locale.US).format(state.playerCount),
                    color = TextPrimary, fontFamily = FontFamily.SansSerif,
                    fontSize = 32.sp, fontWeight = FontWeight.Bold)
                StatsCaption("players reached this ending")
                StatsCaption("${NumberFormat.getNumberInstance(Locale.US).format(state.totalDiscoveries)} ending discoveries in total")
            }
            EndingStatsState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                StatsCaption("Retrieving statistics...")
            }
            EndingStatsState.Unconnected -> StatsCaption("Statistics offline (Development mode)")
            EndingStatsState.NoDiscoveries -> StatsCaption("No ending discovery statistics collected yet.")
            EndingStatsState.Unavailable -> StatsCaption("Ending statistics are not yet available.")
            is EndingStatsState.Error -> {
                StatsCaption("Unable to load statistics")
                if (onRetry != null) TextButton(onClick = onRetry) {
                    Text("[ RETRY ]", color = accent, fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatsCaption(text: String) {
    Text(text, color = TextMuted, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
        lineHeight = 18.sp, textAlign = TextAlign.Start)
}

@Preview(name = "Discovery statistics", widthDp = 360, showBackground = true)
@Composable
private fun EndingStatsCardPreview() {
    ContainmentTheme {
        EndingStatsCard(EndingStatsState.Success(312, 312.0 / 1306 * 100, 1306), CyanAccent, null)
    }
}

@Preview(name = "Statistics failure / large text", widthDp = 320, fontScale = 1.5f, showBackground = true)
@Composable
private fun EndingStatsCardErrorPreview() {
    ContainmentTheme { EndingStatsCard(EndingStatsState.Error(""), CyanAccent, {}) }
}

@Preview(name = "Discovery statistics / large text", widthDp = 320, fontScale = 1.5f, showBackground = true)
@Composable
private fun EndingStatsCardLargeTextPreview() {
    ContainmentTheme { EndingStatsCard(EndingStatsState.Success(1000, 100.0, 1000), CyanAccent, null) }
}
