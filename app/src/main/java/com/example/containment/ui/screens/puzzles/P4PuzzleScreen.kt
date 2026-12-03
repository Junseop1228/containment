package com.example.containment.ui.screens.puzzles

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.ui.components.PuzzleFrame
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun P4PuzzleScreen(
    saves: AccountLocalSaves,
    ready: AccountSaveState.Ready,
    runId: String,
    onAbort: () -> Unit,
    onPuzzleSuccess: () -> Unit,
    viewModel: P4VoiceViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val completion = remember(viewModel, saves, ready, runId) { viewModel.completionFor(saves, ready, runId) }
    val completionState by completion.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    var delivered by remember(completion) { mutableStateOf(false) }
    var startAfterPermission by remember(completion) { mutableStateOf(false) }

    fun startListening() {
        if (lifecycleOwner.lifecycle.currentState == Lifecycle.State.RESUMED && completion.beginAttempt()) {
            viewModel.stateHolder.startListening(true)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val activity = context as? androidx.activity.ComponentActivity
        val shouldShowRationale = activity?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
        } ?: true
        if (isGranted) startAfterPermission = true
        else viewModel.stateHolder.onPermissionResult(false, shouldShowRationale)
    }

    LaunchedEffect(startAfterPermission, lifecycleState) {
        if (startAfterPermission && lifecycleState == Lifecycle.State.RESUMED) {
            startAfterPermission = false
            startListening()
        }
    }

    LaunchedEffect(state) {
        val currentState = state
        if (currentState is P4VoiceUiState.Solved) {
            completion.submit(currentState.match)
        }
    }

    LaunchedEffect(completion, lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) completion.refreshSaved()
    }
    LaunchedEffect(completionState, lifecycleState) {
        if (!delivered && completionState is P4CompletionUiState.Saved &&
            lifecycleOwner.lifecycle.currentState == Lifecycle.State.RESUMED
        ) {
            delivered = true
            onPuzzleSuccess()
        }
    }

    DisposableEffect(lifecycleOwner, completion, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                completion.pause()
                viewModel.stateHolder.cancel(preserveSolved = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            completion.pause()
            viewModel.stateHolder.cancel(preserveSolved = false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    P4PuzzleContent(
        state = state,
        saveError = {
            when (val saving = completionState) {
                P4CompletionUiState.Saving -> Text("Saving voice restoration…", color = TextMuted)
                is P4CompletionUiState.Failed -> {
                    Text(saving.message, color = AlertRed)
                    if (completion.canRetrySave) {
                        Button(onClick = completion::retry) { Text("Retry Save") }
                    }
                }
                else -> Unit
            }
        },
        canSpeak = completionState !is P4CompletionUiState.Saving && completionState !is P4CompletionUiState.Saved,
        onAbort = {
            completion.pause()
            viewModel.stateHolder.cancel(preserveSolved = false)
            onAbort()
        },
        onSpeakClicked = {
            val hasPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (hasPermission) {
                startListening()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onOpenSettingsClicked = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {}
        }
    )
}

@Composable
private fun P4PuzzleContent(
    state: P4VoiceUiState,
    saveError: @Composable () -> Unit,
    onAbort: () -> Unit,
    onSpeakClicked: () -> Unit,
    onOpenSettingsClicked: () -> Unit,
    canSpeak: Boolean = true,
) {
    PuzzleFrame(
        title = "VOICE RESTORATION",
        onAbort = onAbort
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            saveError()

            // Instruction Panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Speak the three words recovered from the darkroom record, in English.",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Status Display Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = getStatusText(state),
                    color = getStatusTextColor(state),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button Area
            if (state is P4VoiceUiState.PermissionPermanentlyDenied) {
                Button(
                    onClick = onOpenSettingsClicked,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent,
                        contentColor = DarkBackground
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("OPEN SETTINGS", fontWeight = FontWeight.Bold, color = DarkBackground)
                }
            } else {
                val isButtonEnabled = canSpeak && state !is P4VoiceUiState.Listening && state !is P4VoiceUiState.Solved
                Button(
                    onClick = onSpeakClicked,
                    enabled = isButtonEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent,
                        contentColor = DarkBackground,
                        disabledContainerColor = BorderDark,
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (state is P4VoiceUiState.Listening) "LISTENING..." else "SPEAK",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun getStatusText(state: P4VoiceUiState): String {
    return when (state) {
        P4VoiceUiState.Idle -> "Ready to listen."
        P4VoiceUiState.Listening -> "Listening…"
        is P4VoiceUiState.Close -> "Almost. Heard: \"${state.heard}\""
        is P4VoiceUiState.NoMatch -> "Not it. Heard: \"${state.heard}\""
        P4VoiceUiState.NoSpeech -> "No voice detected. Try again."
        is P4VoiceUiState.Failed -> "Recognition failed: ${state.message}"
        P4VoiceUiState.PermissionRequired -> "Microphone permission is needed."
        P4VoiceUiState.PermissionPermanentlyDenied -> "Microphone permission is needed."
        is P4VoiceUiState.Solved -> "Voice restored."
    }
}

private fun getStatusTextColor(state: P4VoiceUiState) = when (state) {
    is P4VoiceUiState.Solved -> CyanAccent
    is P4VoiceUiState.Close -> CyanAccent
    is P4VoiceUiState.NoMatch,
    P4VoiceUiState.PermissionRequired,
    P4VoiceUiState.PermissionPermanentlyDenied,
    is P4VoiceUiState.Failed -> AlertRed
    else -> TextPrimary
}

@Preview(showBackground = true)
@Composable
private fun P4PuzzleScreenPreview() {
    ContainmentTheme {
        P4PuzzleContent(
            state = P4VoiceUiState.Idle,
            saveError = {},
            onAbort = {},
            onSpeakClicked = {},
            onOpenSettingsClicked = {}
        )
    }
}
