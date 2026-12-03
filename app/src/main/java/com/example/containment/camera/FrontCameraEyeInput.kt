package com.example.containment.camera

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.containment.judge.EyeSample
import java.util.concurrent.Executors

/**
 * Camera unavailable reason reported to [FrontCameraEyeInput] callback.
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 */
enum class CameraUnavailableReason {
    NO_PERMISSION,
    NO_FRONT_CAMERA,
    BIND_FAILED
}

/**
 * CameraX front camera eye gesture input component.
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 *
 * @param showPreview Whether to render a visible camera preview on screen.
 * @param onSample Callback invoked with every processed [EyeSample].
 * @param onUnavailable Callback invoked when camera setup fails or is unsupported.
 * @param modifier Modifier applied to the camera preview when visible.
 */
@Composable
fun FrontCameraEyeInput(
    showPreview: Boolean,
    onSample: (EyeSample) -> Unit,
    onUnavailable: (CameraUnavailableReason) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnSample by rememberUpdatedState(onSample)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val hasPermission = remember(context) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) {
            currentOnUnavailable(CameraUnavailableReason.NO_PERMISSION)
        }
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    if (showPreview) {
        AndroidView(
            factory = { previewView },
            modifier = modifier
        )
    }

    DisposableEffect(lifecycleOwner, hasPermission, showPreview) {
        if (!hasPermission) {
            return@DisposableEffect onDispose {}
        }

        var disposed = false
        val executor = Executors.newSingleThreadExecutor()
        val analyzer = MlKitEyeAnalyzer { sample ->
            currentOnSample(sample)
        }

        var cameraProvider: ProcessCameraProvider? = null
        var boundImageAnalysis: ImageAnalysis? = null
        var boundPreview: Preview? = null

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener({
            if (disposed) return@addListener
            try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider

                if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    currentOnUnavailable(CameraUnavailableReason.NO_FRONT_CAMERA)
                    return@addListener
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(640, 480),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        )
                    )
                    .build()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(resolutionSelector)
                    .build()

                imageAnalysis.setAnalyzer(executor, analyzer)
                boundImageAnalysis = imageAnalysis

                val useCases = mutableListOf<UseCase>(imageAnalysis)

                if (showPreview) {
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    boundPreview = preview
                    useCases.add(preview)
                }

                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    *useCases.toTypedArray()
                )
            } catch (t: Throwable) {
                currentOnUnavailable(CameraUnavailableReason.BIND_FAILED)
            }
        }, mainExecutor)

        onDispose {
            disposed = true
            val provider = cameraProvider
            val analysis = boundImageAnalysis
            val preview = boundPreview

            analysis?.clearAnalyzer()
            analyzer.close()
            executor.shutdown()

            if (provider != null) {
                val useCasesToUnbind = mutableListOf<UseCase>()
                analysis?.let { useCasesToUnbind.add(it) }
                preview?.let { useCasesToUnbind.add(it) }
                if (useCasesToUnbind.isNotEmpty()) {
                    provider.unbind(*useCasesToUnbind.toTypedArray())
                }
            }
        }
    }
}
