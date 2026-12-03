package com.example.containment.ui.screens.apps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.example.containment.ui.screens.recordBodyVisibility
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RecordId
import com.example.containment.ui.screens.ProgressActionStatus
import com.example.containment.ui.screens.ProgressSaveError
import com.example.containment.ui.screens.rememberProgressAction
import com.example.containment.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.sin

@Composable
fun RecorderDetailScreen(
    repository: ProgressRepository?,
    recordingId: String,
    onBack: () -> Unit,
    onNavigateToHome: () -> Unit,
    saves: com.example.containment.save.AccountLocalSaves? = null,
    ready: com.example.containment.save.AccountSaveState.Ready? = null,
    runId: String = repository?.runProgress?.value?.currentFacts?.runId.orEmpty(),
) {
    val bodyVisible = remember { mutableStateOf(false) }
    val progressAction = com.example.containment.ui.screens.rememberDisplayedRecord(
        repository, runId, ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD),
        saves, ready, enabled = recordingId == "rec_01" && bodyVisible.value,
    )
    val status by progressAction.status.collectAsState()
    val isSaving = status is ProgressActionStatus.Saving

    val recording = sampleRecordings.firstOrNull { it.id == recordingId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top App Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "←", color = TextPrimary, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Player",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onNavigateToHome() },
                contentAlignment = Alignment.Center
            ) {
                Text(text = "⌂", color = TextPrimary, fontSize = 22.sp)
            }
        }

        // Recording Info Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelBackground, RoundedCornerShape(16.dp))
                .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                modifier = recordBodyVisibility(bodyVisible),
                text = recording?.title ?: "Recording unavailable",
                color = TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "ID: $recordingId | Format: WAV / PCM",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Static Waveform Visualizer
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
            ) {
                val w = size.width
                val h = size.height
                val midY = h / 2f
                val points = 30
                val step = w / points
                for (i in 0 until points) {
                    val x = i * step + step / 2f
                    val lineHeight = (sin(i.toDouble() * 0.5) * 25f + 30f).toFloat()
                    drawLine(
                        color = CyanAccent,
                        start = Offset(x, midY - lineHeight / 2f),
                        end = Offset(x, midY + lineHeight / 2f),
                        strokeWidth = 3f
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (recording != null) RecordingPlaybackControls(recording)
        }

        if (recordingId == "rec_01") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ProgressSaveError(progressAction)
                Button(
                    onClick = {
                        if (isSaving) return@Button
                        onBack()
                    },
                    enabled = !isSaving && progressAction.isCurrentRun(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent,
                        contentColor = DarkBackground
                    )
                ) {
                    Text(
                        text = if (isSaving) "SAVING..." else "BACK TO RECORDINGS",
                        color = DarkBackground,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RecorderDetailPreview() {
    ContainmentTheme {
        RecorderDetailScreen(null, "rec_02", {}, {})
    }
}
