package com.example.containment.judge

/**
 * Camera/ML Kit face eye openness sample passed to seal gesture judge.
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 *
 * @property timestampMs Monotonic timestamp in milliseconds.
 * @property faceDetected True if a face was detected in front camera frame.
 * @property leftEyeOpenProb Probability (0.0 to 1.0) that left eye is open, nullable if not detected.
 * @property rightEyeOpenProb Probability (0.0 to 1.0) that right eye is open, nullable if not detected.
 */
data class EyeSample(
    val timestampMs: Long,
    val faceDetected: Boolean,
    val leftEyeOpenProb: Float?,
    val rightEyeOpenProb: Float?
)
