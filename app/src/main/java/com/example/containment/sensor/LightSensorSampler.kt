package com.example.containment.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.util.Log
import com.example.containment.BuildConfig
import com.example.containment.judge.SensorSample

/**
 * Android Ambient Light Sensor (TYPE_LIGHT) wrapper producing [SensorSample] stream for P3 Darkroom puzzle.
 * Spec reference: docs/spec/c-sensor-judge.md, P3 darkroom specifications.
 */
class LightSensorSampler(context: Context) : SensorEventListener {

    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private var isRegistered = false
    private var isFirstSample = false
    private var callback: ((SensorSample) -> Unit)? = null

    @Synchronized
    fun start(onSample: (SensorSample) -> Unit) {
        if (isRegistered) return
        this.callback = onSample
        isFirstSample = true

        if (sensorManager == null || lightSensor == null) {
            onSample(
                SensorSample(
                    timestampMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L,
                    tiltDeg = 0.0f,
                    rotationDeg = null,
                    faceDown = false,
                    linearAccel = 0.0f,
                    validity = SensorSample.Validity.UNSUPPORTED,
                    lux = 0.0f
                )
            )
            return
        }

        isRegistered = true
        sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_GAME)
    }

    @Synchronized
    fun stop() {
        if (!isRegistered) return
        isRegistered = false
        sensorManager?.unregisterListener(this)
        callback = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        if (!isRegistered) return

        if (event.sensor.type == Sensor.TYPE_LIGHT) {
            val timestampMs = event.timestamp / 1_000_000L
            val lux = event.values[0]

            val validity = if (isFirstSample) {
                isFirstSample = false
                SensorSample.Validity.RESTARTED
            } else {
                SensorSample.Validity.OK
            }

            val sample = SensorSample(
                timestampMs = timestampMs,
                tiltDeg = 0.0f,
                rotationDeg = null,
                faceDown = false,
                linearAccel = 0.0f,
                validity = validity,
                lux = lux
            )

            if (BuildConfig.DEBUG) {
                Log.d("CNT_LIGHT", "lux=%.1f, validity=%s".format(lux, validity))
            }

            callback?.invoke(sample)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
