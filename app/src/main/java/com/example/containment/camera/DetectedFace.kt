package com.example.containment.camera

import com.example.containment.judge.EyeSample

/**
 * Intermediate representation of a detected face in a camera frame.
 * Pure Kotlin data model, no Android or ML Kit dependencies.
 *
 * @property area Bounding box area of the face in pixels (width * height).
 * @property leftEyeOpenProb Probability (0.0 to 1.0) that left eye is open, nullable.
 * @property rightEyeOpenProb Probability (0.0 to 1.0) that right eye is open, nullable.
 */
data class DetectedFace(
    val area: Float,
    val leftEyeOpenProb: Float?,
    val rightEyeOpenProb: Float?
)

/**
 * Maps [DetectedFace] instances into an [EyeSample] used by the SEAL gesture judge.
 * Pure Kotlin object, no Android or ML Kit dependencies.
 */
object EyeSampleMapper {
    /**
     * Maps a list of [DetectedFace]s from a camera frame into an [EyeSample].
     *
     * - An empty list gives EyeSample(timestampMs, faceDetected = false, null, null).
     * - Otherwise uses the face with the largest area (the first one wins a tie), with faceDetected = true.
     * - Normalizes each probability: null or NaN becomes null; any other value is clamped to [0f, 1f].
     */
    fun toSample(faces: List<DetectedFace>, timestampMs: Long): EyeSample {
        if (faces.isEmpty()) {
            return EyeSample(
                timestampMs = timestampMs,
                faceDetected = false,
                leftEyeOpenProb = null,
                rightEyeOpenProb = null
            )
        }

        val bestFace = faces.maxByOrNull { it.area } ?: return EyeSample(
            timestampMs = timestampMs,
            faceDetected = false,
            leftEyeOpenProb = null,
            rightEyeOpenProb = null
        )

        return EyeSample(
            timestampMs = timestampMs,
            faceDetected = true,
            leftEyeOpenProb = normalizeProb(bestFace.leftEyeOpenProb),
            rightEyeOpenProb = normalizeProb(bestFace.rightEyeOpenProb)
        )
    }

    private fun normalizeProb(prob: Float?): Float? {
        if (prob == null || prob.isNaN()) return null
        return prob.coerceIn(0f, 1f)
    }
}
