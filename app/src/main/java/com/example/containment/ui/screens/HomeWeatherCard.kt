package com.example.containment.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import java.util.Locale

/**
 * Stateless Composable rendering a One UI style Weather Card for the Home screen.
 *
 * @param state Current UI state of the weather card.
 * @param onRefresh Callback triggered when user clicks Refresh or Retry.
 * @param modifier Optional layout modifier.
 */
@Composable
fun HomeWeatherCard(
    state: HomeWeatherUiState,
    onRefresh: () -> Unit,
    onOpenWeatherTask: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cardModifier = if (onOpenWeatherTask != null) {
        modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenWeatherTask() }
    } else {
        modifier
    }

    Box(
        modifier = cardModifier
            .fillMaxWidth()
            .background(PanelBackground, shape = RoundedCornerShape(20.dp))
            .border(1.dp, BorderDark, shape = RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        when (state) {
            HomeWeatherUiState.Initial,
            HomeWeatherUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = CyanAccent,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Loading weather data...",
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp
                    )
                }
            }

            is HomeWeatherUiState.Error -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Seoul",
                            color = TextPrimary,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        TextButton(onClick = onRefresh) {
                            Text(
                                text = "Retry",
                                color = CyanAccent,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.message,
                        color = AlertRed,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp
                    )
                }
            }

            is HomeWeatherUiState.Success -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header Row: Location & Refresh Action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.locationName,
                                color = TextPrimary,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            if (state.isRefreshing) {
                                Spacer(modifier = Modifier.width(8.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = CyanAccent,
                                    strokeWidth = 2.dp
                                )
                            }
                        }

                        TextButton(
                            onClick = onRefresh,
                            enabled = !state.isRefreshing
                        ) {
                            Text(
                                text = if (state.isRefreshing) "Updating..." else "Refresh",
                                color = if (state.isRefreshing) TextMuted else CyanAccent,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Temperature Display
                    val formattedTemp = String.format(Locale.US, "%.1f°C", state.temperatureC)
                    Text(
                        text = formattedTemp,
                        color = TextPrimary,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Observation Time & Refresh Error Notice
                    val formattedTime = state.observedAt.replace('T', ' ')
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Observed: $formattedTime",
                            color = TextMuted,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp
                        )
                        if (state.refreshError != null) {
                            Text(
                                text = "Update failed: ${state.refreshError}",
                                color = AlertRed,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeWeatherCardLoadingPreview() {
    ContainmentTheme {
        HomeWeatherCard(
            state = HomeWeatherUiState.Loading,
            onRefresh = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeWeatherCardSuccessPreview() {
    ContainmentTheme {
        HomeWeatherCard(
            state = HomeWeatherUiState.Success(
                temperatureC = 18.5,
                observedAt = "2026-11-04T03:00",
                locationName = "Seoul"
            ),
            onRefresh = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeWeatherCardErrorPreview() {
    ContainmentTheme {
        HomeWeatherCard(
            state = HomeWeatherUiState.Error(
                message = "No network connection."
            ),
            onRefresh = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeWeatherCardRefreshingPreview() {
    ContainmentTheme {
        HomeWeatherCard(
            state = HomeWeatherUiState.Success(
                temperatureC = 18.5,
                observedAt = "2026-11-04T03:00",
                locationName = "Seoul",
                isRefreshing = true
            ),
            onRefresh = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeWeatherCardRefreshErrorPreview() {
    ContainmentTheme {
        HomeWeatherCard(
            state = HomeWeatherUiState.Success(
                temperatureC = 18.5,
                observedAt = "2026-11-04T03:00",
                locationName = "Seoul",
                isRefreshing = false,
                refreshError = "No network connection."
            ),
            onRefresh = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 280, fontScale = 1.5f)
@Composable
fun HomeWeatherCardRefreshErrorSmallScreenPreview() {
    ContainmentTheme {
        HomeWeatherCard(
            state = HomeWeatherUiState.Success(
                temperatureC = 18.5,
                observedAt = "2026-11-04T03:00",
                locationName = "Seoul",
                isRefreshing = false,
                refreshError = "No network connection."
            ),
            onRefresh = {}
        )
    }
}
