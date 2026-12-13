package com.gozcuyol.app.core.camera

import android.util.Log
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gozcuyol.app.core.ml.FaceLandmarkerHelper
import com.gozcuyol.app.domain.model.FaceFrameMetrics
import java.util.concurrent.Executors

@Composable
fun DriverCameraView(
    modifier: Modifier = Modifier,
    showPreview: Boolean,
    isLowLightBoostActive: Boolean = false,
    shouldProcessFrame: (Long) -> Boolean = { true },
    shouldCaptureBlackboxFrame: (Long) -> Boolean = { false },
    onBlackboxFrameCaptured: ((Long, ByteArray) -> Unit)? = null,
    onMetricsReady: (FaceFrameMetrics) -> Unit,
    onDelegateDetected: (String) -> Unit,
    onCameraError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val landmarkerHelper = remember {
        FaceLandmarkerHelper(
            context = context,
            onMetricsReady = onMetricsReady,
            onError = onCameraError
        ).also { helper ->
            onDelegateDetected(helper.activeDelegateLabel)
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    // Düşük ışıkta nazik Exposure Compensation (+2 EV sınırı) desteği
    LaunchedEffect(boundCamera, isLowLightBoostActive) {
        val cam = boundCamera ?: return@LaunchedEffect
        try {
            val range = cam.cameraInfo.exposureState.exposureCompensationRange
            if (range.upper > 0) {
                val targetIndex = if (isLowLightBoostActive) {
                    minOf(2, range.upper)
                } else {
                    0
                }
                cam.cameraControl.setExposureCompensationIndex(targetIndex)
            }
        } catch (_: Throwable) {
        }
    }

    DisposableEffect(lifecycleOwner, showPreview) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                val selector = if (hasFront) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                // 480x360: 640x480'e göre %44 daha az piksel, MediaPipe 192x192 girişinde %0 doğruluk kaybı
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(480, 360),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            landmarkerHelper.detectLiveStream(
                                imageProxy = imageProxy,
                                isFrontCamera = hasFront,
                                shouldProcess = shouldProcessFrame,
                                shouldCaptureBlackboxFrame = shouldCaptureBlackboxFrame,
                                onBlackboxFrameCaptured = onBlackboxFrameCaptured
                            )
                        }
                    }

                cameraProvider.unbindAll()
                boundCamera = if (showPreview) {
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                } else {
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, imageAnalysis)
                }
            } catch (t: Throwable) {
                Log.e("DriverCameraView", "CameraX bind failed", t)
                onCameraError("Kamera başlatılamadı: ${t.message}")
            }
        }, mainExecutor)

        onDispose {
            boundCamera = null
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (_: Throwable) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            landmarkerHelper.close()
            analysisExecutor.shutdown()
        }
    }

    if (showPreview) {
        AndroidView(
            factory = { previewView },
            modifier = modifier
        )
    }
}
