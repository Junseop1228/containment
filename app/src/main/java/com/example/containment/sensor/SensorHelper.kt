package com.example.containment.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.atan2
import kotlin.math.sqrt

data class SensorState(
    val tiltDegrees: Float = 0f,
    val shakeMagnitude: Float = 0f,
    val isAvailable: Boolean = true
)

@Composable
fun rememberSensorState(): SensorState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var tiltDegrees by remember { mutableFloatStateOf(0f) }
    var shakeMagnitude by remember { mutableFloatStateOf(0f) }
    var isAvailable by remember { mutableFloatStateOf(1f) }

    DisposableEffect(lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || accelerometer == null) {
            isAvailable = 0f
        }

        var lastX = 0f
        var lastY = 0f
        var lastZ = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event ?: return
                if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]

                    // Left/Right tilt in degrees: atan2(x, sqrt(y^2 + z^2))
                    val rad = atan2(x.toDouble(), sqrt((y * y + z * z).toDouble()))
                    val deg = Math.toDegrees(rad).toFloat()
                    // -90 to +90 degrees tilt
                    tiltDegrees = -deg

                    // Shake magnitude (derivative of acceleration)
                    val deltaX = x - lastX
                    val deltaY = y - lastY
                    val deltaZ = z - lastZ
                    shakeMagnitude = sqrt((deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ).toDouble()).toFloat()

                    lastX = x
                    lastY = y
                    lastZ = z
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val observer = LifecycleEventObserver { _, lifecycleEvent ->
            if (lifecycleEvent == Lifecycle.Event.ON_RESUME) {
                sensorManager?.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
            } else if (lifecycleEvent == Lifecycle.Event.ON_PAUSE) {
                sensorManager?.unregisterListener(listener)
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        sensorManager?.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager?.unregisterListener(listener)
        }
    }

    return SensorState(
        tiltDegrees = tiltDegrees,
        shakeMagnitude = shakeMagnitude,
        isAvailable = isAvailable > 0.5f
    )
}
