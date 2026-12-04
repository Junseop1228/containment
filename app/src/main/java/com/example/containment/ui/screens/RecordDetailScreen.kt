package com.example.containment.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.example.containment.ui.screens.recordBodyVisibility
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RecordId
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.launch

@Composable
fun RecordDetailScreen(
    repository: ProgressRepository?,
    recordId: String = "CR-9092-B",
    onRestoreVoice: (() -> Unit)? = null,
    onClose: () -> Unit,
    saves: AccountLocalSaves? = null,
    ready: AccountSaveState.Ready? = null,
    runId: String = repository?.runProgress?.value?.currentFacts?.runId.orEmpty(),
    canRestoreVoice: Boolean = false,
) {
    val bodyVisible = remember { mutableStateOf(false) }
    val recordTarget = if (recordId == "CR-9093-C") RecordId.THIRD_WORKSHOP_RECORD else RecordId.FIRST_WORKSHOP_RECORD
    val progressAction = rememberDisplayedRecord(repository, runId, ProgressEvent.RecordViewed(recordTarget), saves, ready, enabled = bodyVisible.value)
    val status by progressAction.status.collectAsState()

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
        // Record Content Panel
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (recordId == "CR-9093-C") "SUBJECT-03 REMEMBRANCE RECORD" else "SUBJECT-03 RECORD",
                color = CyanAccent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "FILE REF: $recordId",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(16.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Text(
                    modifier = recordBodyVisibility(bodyVisible),
                    text = if (recordId == "CR-9093-C") "Memory fragment synchronization complete in sector 07." else "Containment breach detected in secure sector 07.",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (recordId == "CR-9093-C") "Archived remembrance logs indicate previous operator interaction prior to system isolation." else "Security team initiated automatic isolation protocol. SIB interface corrupted at primary layer.",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row {
                    Text(
                        text = "Subject action: ",
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "███████████",
                        color = AlertRed,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Casualties: NONE CONFIRMED",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp
                )
                Text(
                    text = "External spread: UNKNOWN / CORRELATED",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp
                )
                Text(
                    text = "Containment status: STABLE REMEMBRANCE THRESHOLD.",
                    color = CyanAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "NOTE: Manual validation required. System Bios exhibits non-standard loop vectors.",
                color = TextMuted,
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        ProgressSaveError(progressAction)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (recordId == "CR-9093-C" && onRestoreVoice != null) {
                OutlinedButton(
                    onClick = { onRestoreVoice() },
                    enabled = canRestoreVoice && status is ProgressActionStatus.Saved,
                    border = BorderStroke(1.dp, CyanAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Restore Voice Fragment",
                        color = CyanAccent,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            Button(
                onClick = onClose,
                enabled = status is ProgressActionStatus.Saved,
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
                    text = "Close Record & Return to Home",
                    color = DarkBackground,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun RecordDetailScreenPreview() {
    ContainmentTheme {
        RecordDetailScreen(repository = null, onClose = {})
    }
}
