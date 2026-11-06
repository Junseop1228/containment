package com.example.containment.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ContainmentColorScheme = darkColorScheme(
    primary = CyanAccent,
    onPrimary = DarkBackground,
    secondary = TextMuted,
    onSecondary = TextPrimary,
    background = DarkBackground,
    onBackground = TextPrimary,
    surface = PanelBackground,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceBackground,
    onSurfaceVariant = TextMuted,
    outline = BorderDark,
    outlineVariant = BorderLight,
    error = AlertRed
)

@Composable
fun ContainmentTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ContainmentColorScheme,
        typography = Typography,
        content = content
    )
}
