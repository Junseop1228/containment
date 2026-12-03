package com.example.containment.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.containment.judge.FinalGestureJudge
import com.example.containment.judge.FinalGestureState
import com.example.containment.judge.FinalGestureStatus
import com.example.containment.judge.SensorSample
import com.example.containment.judge.releaseGestureJudge
import com.example.containment.judge.resetGestureJudge
import com.example.containment.sensor.SensorSampleEffect
import com.example.containment.story.FinalChoice
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.TextMuted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FinalOperationInputState(
    val supported: Boolean = true,
    val started: Boolean = false,
    val gesture: FinalGestureState = FinalGestureState(FinalGestureStatus.NOT_STARTED, 0f, 0, false),
)

/** UI adapter over C's judges. Only the one-shot result may be forwarded to A's request. */
class FinalOperationInputStateHolder(choice: FinalChoice) {
    private val judge: FinalGestureJudge<SensorSample>? = when (choice) {
        FinalChoice.RESET -> resetGestureJudge()
        FinalChoice.RELEASE -> releaseGestureJudge()
        FinalChoice.SEAL -> null // EyeSample production belongs to the camera integration.
    }
    private val mutableState = MutableStateFlow(FinalOperationInputState(supported = judge != null))
    val state = mutableState.asStateFlow()
    private var completed = false

    fun start(timestampMs: Long) {
        if (completed || !mutableState.value.supported || mutableState.value.started) return
        judge?.start(timestampMs)
        mutableState.value = FinalOperationInputState(started = true,
            gesture = FinalGestureState(FinalGestureStatus.WAITING, 0f, 0, false))
    }

    /** Ignores inputs before Start, including queued samples older than that start time. */
    fun onSample(sample: SensorSample): Boolean {
        if (completed) return false
        if (sample.validity == SensorSample.Validity.UNSUPPORTED) {
            judge?.reset()
            mutableState.value = FinalOperationInputState(supported = false)
            return false
        }
        val before = mutableState.value
        if (!before.supported || !before.started) return false
        val result = judge?.update(sample) ?: return false
        mutableState.value = before.copy(gesture = result)
        if (!result.completedEvent) return false
        completed = true
        return true
    }

    fun pause() {
        if (completed) return
        judge?.reset()
        mutableState.value = FinalOperationInputState(supported = mutableState.value.supported)
    }
}

/** Composed only for the active RESUMED operation; disposal stops C's sampler. */
@Composable
fun FinalOperationInteraction(choice: FinalChoice, onVerified: () -> Unit) {
    if (choice == FinalChoice.SEAL) {
        Text(
            "Eye verification is unavailable. This operation cannot be completed. Return to the final choice.",
            color = TextMuted, textAlign = TextAlign.Center,
        )
        return
    }
    val holder = remember(choice) { FinalOperationInputStateHolder(choice) }
    val state by holder.state.collectAsState()
    DisposableEffect(holder) {
        onDispose { holder.pause() }
    }
    SensorSampleEffect { sample ->
        if (holder.onSample(sample)) onVerified()
    }
    FinalOperationControls(state) { holder.start(SystemClock.elapsedRealtime()) }
}

@Composable
private fun FinalOperationControls(state: FinalOperationInputState, onStart: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(when {
            !state.supported -> "This device has no supported motion sensor. The operation cannot be completed."
            !state.started -> "Press Start when you are ready. Only movement after Start will count."
            state.gesture.status == FinalGestureStatus.COMPLETED -> "Operation verified. Saving the result..."
            state.gesture.status == FinalGestureStatus.HOLDING -> "Hold this position: ${(state.gesture.progress * 100).toInt()}%"
            else -> "Move into the required position. Leaving it resets the hold."
        }, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (state.started) {
            LinearProgressIndicator(progress = { state.gesture.progress },
                modifier = Modifier.fillMaxWidth(), color = CyanAccent)
        } else if (state.supported) {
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
        FinalOperationControls(FinalOperationInputState(started = true,
            gesture = FinalGestureState(FinalGestureStatus.HOLDING, 0.5f, 1, false)), {})
    }
}
