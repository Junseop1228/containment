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
import kotlin.math.sqrt

/**
 * Android SensorManager wrapper producing [SensorSample] stream for puzzle judges.
 *
 * Spec reference: docs/spec/c-sensor-judge.md section 0 & DEC-06, docs/spec/contracts.md section 3.
 */
class SensorSampler(context: Context) : SensorEventListener {

    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val linearAccelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private var isRegistered = false
    private var isFirstSampleAfterStart = false
    private var callback: ((SensorSample) -> Unit)? = null

    private var currentGravity: FloatArray? = null
    private var currentLinearAccel: Float? = null
    private var lastLogTimeMs: Long = 0L

    /**
     * Registers sensor listeners and starts sampling.
     * Idempotent: a second call while registered will not add another listener.
     */
    @Synchronized
    fun start(onSample: (SensorSample) -> Unit) {
        if (isRegistered) return

        this.callback = onSample
        isFirstSampleAfterStart = true
        currentGravity = null
        currentLinearAccel = null

        if (sensorManager == null || (gravitySensor == null && accelSensor == null)) {
            // Neither gravity nor accelerometer exists -> Unsupported
            onSample(
                SensorSample(
                    timestampMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L,
                    tiltDeg = 0.0f,
                    rotationDeg = null,
                    faceDown = false,
                    linearAccel = 0.0f,
                    validity = SensorSample.Validity.UNSUPPORTED
                )
            )
            return
        }

        isRegistered = true

        if (gravitySensor != null) {
            sensorManager.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_GAME)
        }

        if (linearAccelSensor != null) {
            sensorManager.registerListener(this, linearAccelSensor, SensorManager.SENSOR_DELAY_GAME)
        }

        // Register accelerometer ONLY when gravity sensor OR linear acceleration sensor is missing
        if (gravitySensor == null || linearAccelSensor == null) {
            accelSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    /**
     * Unregisters sensor listeners and stops sampling.
     */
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

        val timestampMs = event.timestamp / 1_000_000L

        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY -> {
                currentGravity = event.values.clone()
                // Emit sample on gravity sensor events
                processSample(timestampMs, event.values)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (gravitySensor == null) {
                    val filtered = PostureMath.lowPassFilter(currentGravity, event.values)
                    currentGravity = filtered

                    if (linearAccelSensor == null) {
                        val lax = event.values[0] - filtered[0]
                        val lay = event.values[1] - filtered[1]
                        val laz = event.values[2] - filtered[2]
                        currentLinearAccel = sqrt(lax * lax + lay * lay + laz * laz)
                    }

                    // Emit sample on accelerometer events ONLY when gravity sensor is missing
                    processSample(timestampMs, event.values)
                } else if (linearAccelSensor == null) {
                    // Gravity sensor exists, but linear acceleration sensor is missing.
                    // Accelerometer is registered only to compute linear acceleration (accel - gravity).
                    val grav = currentGravity
                    if (grav != null) {
                        val lax = event.values[0] - grav[0]
                        val lay = event.values[1] - grav[1]
                        val laz = event.values[2] - grav[2]
                        currentLinearAccel = sqrt(lax * lax + lay * lay + laz * laz)
                    }
                    // Do NOT emit sample here; samples are emitted on gravity events.
                }
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val lx = event.values[0]
                val ly = event.values[1]
                val lz = event.values[2]
                currentLinearAccel = sqrt(lx * lx + ly * ly + lz * lz)
            }
        }
    }

    private fun processSample(timestampMs: Long, rawValues: FloatArray) {
        val gravity = currentGravity ?: return
        val linearAccel = currentLinearAccel ?: 0.0f

        val tiltDeg = PostureMath.calculateTiltDeg(gravity[0], gravity[1], gravity[2])
        val rotationDeg = PostureMath.calculateRotationDeg(gravity[0], gravity[1], gravity[2])
        val faceDown = PostureMath.calculateFaceDown(gravity[0], gravity[1], gravity[2])

        val validity = if (isFirstSampleAfterStart) {
            isFirstSampleAfterStart = false
            SensorSample.Validity.RESTARTED
        } else {
            SensorSample.Validity.OK
        }

        val sample = SensorSample(
            timestampMs = timestampMs,
            tiltDeg = tiltDeg,
            rotationDeg = rotationDeg,
            faceDown = faceDown,
            linearAccel = linearAccel,
            validity = validity
        )

        if (BuildConfig.DEBUG) {
            val now = System.currentTimeMillis()
            if (now - lastLogTimeMs >= SensorConfig.LOG_THROTTLE_INTERVAL_MS) {
                lastLogTimeMs = now
                Log.d(
                    "CNT_SENSOR",
                    "raw=[${rawValues.joinToString { "%.2f".format(it) }}], tilt=%.1f, rot=%s, faceDown=%b, linAccel=%.2f"
                        .format(tiltDeg, rotationDeg?.let { "%.1f".format(it) } ?: "null", faceDown, linearAccel)
                )
            }
        }

        callback?.invoke(sample)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
