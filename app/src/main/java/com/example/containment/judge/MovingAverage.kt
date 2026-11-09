package com.example.containment.judge

/**
 * Time-based moving average calculator for sensor values.
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-01.
 *
 * Window Inclusion Rule:
 * A sample with timestamp `t` is included in the window ending at `currentTimestampMs` if
 * `t >= currentTimestampMs - windowMs` (inclusive lower bound).
 * Therefore, a sample exactly `windowMs` old IS INCLUDED in the window calculation.
 *
 * @property windowMs Window duration in milliseconds.
 */
class MovingAverage(private val windowMs: Long) {

    private data class Sample(val timestampMs: Long, val value: Float)

    private val samples = ArrayDeque<Sample>()

    /**
     * Adds a new sample at [timestampMs] with [value] and returns the average of all samples
     * within the window ending at [timestampMs].
     */
    fun add(timestampMs: Long, value: Float): Float {
        samples.addLast(Sample(timestampMs, value))
        val minTimestampMs = timestampMs - windowMs
        while (samples.isNotEmpty() && samples.first().timestampMs < minTimestampMs) {
            samples.removeFirst()
        }
        var sum = 0.0
        for (sample in samples) {
            sum += sample.value
        }
        return (sum / samples.size).toFloat()
    }

    /**
     * Empties the sample buffer.
     */
    fun clear() {
        samples.clear()
    }
}
