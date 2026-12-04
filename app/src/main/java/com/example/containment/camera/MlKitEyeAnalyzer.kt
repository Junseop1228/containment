package com.example.containment.camera

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.containment.judge.EyeSample
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

/**
 * CameraX [ImageAnalysis.Analyzer] using ML Kit Face Detection to produce [EyeSample]s.
 *
 * NOTE: This is the ONLY class in the project with ML Kit dependencies. It maps ML Kit faces to
 * [DetectedFace] instances so the detection engine can be swapped without touching the judge, mapper,
 * or UI components.
 *
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 *
 * @param onSample Callback delivered when an [EyeSample] is processed.
 */
class MlKitEyeAnalyzer(
    private val onSample: (EyeSample) -> Unit
) : ImageAnalysis.Analyzer {

    private val options = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
        .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
        .setMinFaceSize(0.2f)
        .build()

    private val detector = FaceDetection.getClient(options)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val timestampMs = SystemClock.elapsedRealtime()
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                val detectedFaces = faces.map { face ->
                    val bounds = face.boundingBox
                    val area = (bounds.width() * bounds.height()).toFloat()
                    DetectedFace(
                        area = area,
                        leftEyeOpenProb = face.leftEyeOpenProbability,
                        rightEyeOpenProb = face.rightEyeOpenProbability
                    )
                }
                onSample(EyeSampleMapper.toSample(detectedFaces, timestampMs))
            }
            .addOnFailureListener {
                onSample(EyeSampleMapper.toSample(emptyList(), timestampMs))
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    /**
     * Closes the underlying ML Kit face detector resources.
     */
    fun close() {
        detector.close()
    }
}
