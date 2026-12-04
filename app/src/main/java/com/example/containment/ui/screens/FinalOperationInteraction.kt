package com.example.containment.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.BuildConfig
import com.example.containment.camera.CameraUnavailableReason
import com.example.containment.camera.FrontCameraEyeInput
import com.example.containment.judge.EyeSample
import com.example.containment.judge.FinalGestureJudge
import com.example.containment.judge.FinalGestureState
import com.example.containment.judge.FinalGestureStatus
import com.example.containment.judge.SensorSample
import com.example.containment.judge.releaseGestureJudge
import com.example.containment.judge.resetGestureJudge
import com.example.containment.judge.sealGestureJudge
import com.example.containment.sensor.SensorSampleEffect
import com.example.containment.story.FinalChoice
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.TextMuted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class FinalOperationInputState(
    val supported: Boolean = true,
    val started: Boolean = false,
    val gesture: FinalGestureState = FinalGestureState(FinalGestureStatus.NOT_STARTED, 0f, 0, false),
    val cameraUnavailable: CameraUnavailableReason? = null,
    val lastEye: EyeSample? = null,
)

/** UI adapter over C's judges. Only the one-shot result may be forwarded to A's request. */
class FinalOperationInputStateHolder(choice: FinalChoice) {
    private val judge: FinalGestureJudge<SensorSample>? = when (choice) {
        FinalChoice.RESET -> resetGestureJudge()
        FinalChoice.RELEASE -> releaseGestureJudge()
        FinalChoice.SEAL -> null // EyeSample production belongs to the camera integration.
    }
    private val eyeJudge = if (choice == FinalChoice.SEAL) sealGestureJudge() else null
    private val mutableState = MutableStateFlow(
        FinalOperationInputState(supported = judge != null || eyeJudge != null)
    )
    val state = mutableState.asStateFlow()
    private var completed = false

    fun start(timestampMs: Long) {
        if (completed || !mutableState.value.supported || mutableState.value.started) return
        judge?.start(timestampMs)
        eyeJudge?.start(timestampMs)
        mutableState.value = mutableState.value.copy(
            started = true,
            gesture = FinalGestureState(FinalGestureStatus.WAITING, 0f, 0, false)
        )
    }

    /** Ignores inputs before Start, including queued samples older than that start time. */
    fun onSample(sample: SensorSample): Boolean {
        if (completed || judge == null) return false
        if (sample.validity == SensorSample.Validity.UNSUPPORTED) {
            judge.reset()
            mutableState.value = FinalOperationInputState(supported = false)
            return false
        }
        val before = mutableState.value
        if (!before.supported || !before.started) return false
        val result = judge.update(sample)
        mutableState.value = before.copy(gesture = result)
        if (!result.completedEvent) return false
        completed = true
        return true
    }

    fun onEyeSample(sample: EyeSample): Boolean {
        if (completed || eyeJudge == null) return false
        val before = mutableState.value
        if (!before.supported || !before.started) return false
        val result = eyeJudge.update(sample)
        mutableState.value = before.copy(gesture = result, lastEye = sample)
        if (!result.completedEvent) return false
        completed = true
        return true
    }

    fun onCameraUnavailable(reason: CameraUnavailableReason) {
        if (completed) return
        eyeJudge?.reset()
        mutableState.value = FinalOperationInputState(
            supported = false,
            cameraUnavailable = reason
        )
    }

    fun pause() {
        if (completed) return
        judge?.reset()
        eyeJudge?.reset()
        mutableState.value = FinalOperationInputState(
            supported = mutableState.value.supported,
            cameraUnavailable = mutableState.value.cameraUnavailable
        )
    }
}

/** Composed only for the active RESUMED operation; disposal stops C's sampler. */
@Composable
fun FinalOperationInteraction(choice: FinalChoice, onVerified: () -> Unit) {
    val holder = remember(choice) { FinalOperationInputStateHolder(choice) }
    val state by holder.state.collectAsState()
    DisposableEffect(holder) {
        onDispose { holder.pause() }
    }
    if (choice != FinalChoice.SEAL) {
        SensorSampleEffect { sample ->
            if (holder.onSample(sample)) onVerified()
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (choice == FinalChoice.SEAL && state.cameraUnavailable == null) {
            FrontCameraEyeInput(
                showPreview = true,
                modifier = Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(12.dp)),
                onSample = { sample ->
                    if (holder.onEyeSample(sample)) onVerified()
                },
                onUnavailable = holder::onCameraUnavailable
            )
            Text(
                "Camera frames are processed on this device only and are never stored.",
                color = TextMuted,
                textAlign = TextAlign.Center,
                fontSize = 12.sp
            )
        }
        FinalOperationControls(choice = choice, state = state) {
            holder.start(SystemClock.elapsedRealtime())
        }
    }
}

@Composable
private fun FinalOperationControls(
    choice: FinalChoice,
    state: FinalOperationInputState,
    onStart: () -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val descriptionText = when {
            choice == FinalChoice.SEAL -> {
                when (state.cameraUnavailable) {
                    CameraUnavailableReason.NO_PERMISSION ->
                        "Camera permission is required. Allow it in Settings, then return."
                    CameraUnavailableReason.NO_FRONT_CAMERA ->
                        "This device has no front camera."
                    CameraUnavailableReason.BIND_FAILED ->
                        "The camera could not start. Leave this screen and return to try again."
                    null -> when {
                        !state.started -> "Face the front camera, then press Start. Only eye closure after Start counts."
                        state.gesture.status == FinalGestureStatus.COMPLETED -> "Operation verified. Saving the result..."
                        state.gesture.status == FinalGestureStatus.HOLDING -> "Keep your eyes closed: ${(state.gesture.progress * 100).toInt()}%"
                        else -> "Close both eyes and keep your face in view. Opening them resets the hold."
                    }
                }
            }
            else -> {
                when {
                    !state.supported -> "This device has no supported motion sensor. The operation cannot be completed."
                    !state.started -> "Press Start when you are ready. Only movement after Start will count."
                    state.gesture.status == FinalGestureStatus.COMPLETED -> "Operation verified. Saving the result..."
                    state.gesture.status == FinalGestureStatus.HOLDING -> "Hold this position: ${(state.gesture.progress * 100).toInt()}%"
                    else -> "Move into the required position. Leaving it resets the hold."
                }
            }
        }

        Text(
            text = descriptionText,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (BuildConfig.DEBUG && choice == FinalChoice.SEAL) {
            val faceStr = if (state.lastEye?.faceDetected == true) "true" else if (state.lastEye != null) "false" else "-"
            val leftStr = state.lastEye?.leftEyeOpenProb?.let { String.format(Locale.US, "%.2f", it) } ?: "-"
            val rightStr = state.lastEye?.rightEyeOpenProb?.let { String.format(Locale.US, "%.2f", it) } ?: "-"
            Text(
                text = "face=$faceStr, L=$leftStr, R=$rightStr",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.started) {
            LinearProgressIndicator(
                progress = { state.gesture.progress },
                modifier = Modifier.fillMaxWidth(),
                color = CyanAccent
            )
        } else if (state.cameraUnavailable == CameraUnavailableReason.NO_PERMISSION) {
            Button(
                onClick = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("OPEN SETTINGS")
            }
        } else if (state.supported && state.cameraUnavailable == null) {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Text("START DEVICE OPERATION")
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080A)
@Composable
private fun FinalOperationControlsPreview() {
    ContainmentTheme {
        FinalOperationControls(
            choice = FinalChoice.RESET,
            state = FinalOperationInputState(
                started = true,
                gesture = FinalGestureState(FinalGestureStatus.HOLDING, 0.5f, 1, false)
            ),
            onStart = {}
        )
    }
}
