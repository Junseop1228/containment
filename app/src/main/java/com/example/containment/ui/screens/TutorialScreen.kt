package com.example.containment.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.containment.ui.components.SignalRingsView
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun TutorialScreen(
    onTutorialComplete: () -> Unit
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var completed by rememberSaveable { mutableStateOf(false) }
    val instructions = listOf(
        "Tilt the phone to align a signal.",
        "Gently shake the phone to restore damaged data.",
        "Watch for messages from the previous owner."
    )
    val alignmentProgress = (page + 1).toFloat() / instructions.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header & Target Illustration
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(text = "RECOVERY DIAGNOSTIC", color = TextMuted, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Recovery Guide", color = TextPrimary, fontSize = 20.sp)
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Static illustration; the guide does not run a sensor or judge.
            SignalRingsView(
                tiltDegrees = 0f,
                signalPercent = (alignmentProgress * 100).toInt()
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Alignment Progress Bar
            LinearProgressIndicator(
                progress = { alignmentProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = CyanAccent,
                trackColor = BorderDark
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Manual guide page
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(12.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = instructions[page],
                        color = CyanAccent,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Guide only - sensor practice is not available yet.",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                if (!completed && lifecycleState == Lifecycle.State.RESUMED) {
                    if (page < instructions.lastIndex) {
                        page++
                    } else {
                        completed = true
                        onTutorialComplete()
                    }
                }
            },
            enabled = !completed && lifecycleState == Lifecycle.State.RESUMED,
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
                text = if (page < instructions.lastIndex) "Next" else "Continue to Home",
                color = DarkBackground,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
        Text(text = "${page + 1} / ${instructions.size}", color = TextMuted, fontSize = 12.sp)
    }
}

@Preview(showBackground = true)
@Composable
fun TutorialScreenPreview() {
    ContainmentTheme {
        TutorialScreen(onTutorialComplete = {})
    }
}
