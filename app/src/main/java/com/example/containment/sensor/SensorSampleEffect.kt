package com.example.containment.sensor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.containment.judge.SensorSample

/**
 * Composable effect tying [SensorSampler] start/stop strictly to the hosting screen's lifecycle.
 *
 * Spec reference: docs/spec/c-sensor-judge.md section 0, AC-C1-01.
 *
 * @param onSample Callback invoked on each emitted [SensorSample].
 */
@Composable
fun SensorSampleEffect(
    onSample: (SensorSample) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentOnSample by rememberUpdatedState(onSample)
    val sampler = remember(context) { SensorSampler(context) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sampler.start { currentOnSample(it) }
                Lifecycle.Event.ON_PAUSE -> sampler.stop()
                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sampler.stop()
        }
    }
}
