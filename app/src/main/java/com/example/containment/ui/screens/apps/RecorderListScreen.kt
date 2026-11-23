package com.example.containment.ui.screens.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.*

data class RecordingItem(
    val id: String,
    val title: String,
    val duration: String,
    val date: String
)

@Composable
fun RecorderListScreen(
    isP2Completed: Boolean,
    onSelectRecording: (String) -> Unit,
    onOpenPuzzleP2: () -> Unit,
    onNavigateToHome: () -> Unit
) {
    val recordings = listOf(
        RecordingItem("rec_01", "Transmission_Signal_07.wav", "01:24", "Nov 3, 2024"),
        RecordingItem("rec_02", "System_Diagnostic_Backup.m4a", "00:45", "Nov 2, 2024"),
        RecordingItem("rec_03", "Unknown_Interference_Log.wav", "02:12", "Nov 1, 2024")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // App Bar with Home Button (excluded from list click area)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onNavigateToHome() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "⌂", color = TextPrimary, fontSize = 22.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Voice Recorder",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "SAVED RECORDINGS (${recordings.size})",
            color = TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isP2Completed) {
                        Modifier.clickable { onOpenPuzzleP2() }
                    } else {
                        Modifier
                    }
                )
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(recordings) { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelBackground, RoundedCornerShape(16.dp))
                            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                            .then(
                                if (isP2Completed) {
                                    Modifier.clickable { onSelectRecording(rec.id) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.title,
                                color = TextPrimary,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = rec.date,
                                color = TextMuted,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = rec.duration,
                            color = CyanAccent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
