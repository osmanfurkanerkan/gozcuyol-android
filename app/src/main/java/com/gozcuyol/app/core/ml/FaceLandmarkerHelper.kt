package com.gozcuyol.app.core.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import com.gozcuyol.app.domain.model.FaceFrameMetrics
import com.gozcuyol.app.domain.model.NormalizedPoint
import java.io.ByteArrayOutputStream
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * On-Device MediaPipe Face Landmarker (LIVE_STREAM) sarmalayıcısı.
 * Önce GPU delegate dener; desteklemeyen cihaz/emülatörde sessizce CPU'ya düşer.
 */
class FaceLandmarkerHelper(
    private val context: Context,
    private val onMetricsReady: (FaceFrameMetrics) -> Unit,
    private val onError: (String) -> Unit
) {
    private var faceLandmarker: FaceLandmarker? = null
    @Volatile
    private var lastFrameStartMs: Long = 0L
    @Volatile
    private var lastFrameLuma: Float = 128f
    @Volatile
    private var lastRotatedBitmap: Bitmap? = null

    var activeDelegateLabel: String = "CPU"
        private set

    init {
        setupLandmarker()
    }

    private fun setupLandmarker() {
        faceLandmarker = tryCreate(Delegate.GPU)?.also {
            activeDelegateLabel = "GPU"
        } ?: tryCreate(Delegate.CPU)?.also {
            activeDelegateLabel = "CPU"
        }

        if (faceLandmarker == null) {
            onError("MediaPipe Face Landmarker başlatılamadı (model dosyası eksik olabilir).")
        }
    }

    private fun tryCreate(delegate: Delegate): FaceLandmarker? {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET_PATH)
                .setDelegate(delegate)
                .build()

            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumFaces(1)
                .setMinFaceDetectionConfidence(0.5f)
                .setMinFacePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setOutputFaceBlendshapes(true)
                .setOutputFacialTransformationMatrixes(true)
                .setResultListener(::handleResult)
                .setErrorListener { error ->
                    Log.e(TAG, "MediaPipe runtime error", error)
                    onError(error.message ?: "MediaPipe çalışma hatası")
                }
                .build()

            FaceLandmarker.createFromOptions(context, options)
        } catch (t: Throwable) {
            Log.w(TAG, "Delegate $delegate failed, falling back if possible: ${t.message}")
            null
        }
    }

    fun detectLiveStream(
        imageProxy: ImageProxy,
        isFrontCamera: Boolean,
        shouldProcess: (Long) -> Boolean = { true },
        shouldCaptureBlackboxFrame: (Long) -> Boolean = { false },
        onBlackboxFrameCaptured: ((Long, ByteArray) -> Unit)? = null
    ) {
        val landmarker = faceLandmarker
        val frameTimeMs = SystemClock.uptimeMillis()
        if (landmarker == null || !shouldProcess(frameTimeMs)) {
            imageProxy.close()
            return
        }

        try {
            val rawBitmap = imageProxy.toBitmap()
            val rotation = imageProxy.imageInfo.rotationDegrees

            val matrix = Matrix().apply {
                if (rotation != 0) postRotate(rotation.toFloat())
                if (isFrontCamera) postScale(-1f, 1f, rawBitmap.width / 2f, rawBitmap.height / 2f)
            }

            val rotatedBitmap = Bitmap.createBitmap(
                rawBitmap,
                0,
                0,
                rawBitmap.width,
                rawBitmap.height,
                matrix,
                true
            )

            lastFrameLuma = estimateLuma(rotatedBitmap)
            lastRotatedBitmap = rotatedBitmap
            lastFrameStartMs = frameTimeMs

            if (onBlackboxFrameCaptured != null && shouldCaptureBlackboxFrame(frameTimeMs)) {
                val out = ByteArrayOutputStream()
                rotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 55, out)
                onBlackboxFrameCaptured(frameTimeMs, out.toByteArray())
            }

            val mpImage = BitmapImageBuilder(rotatedBitmap).build()
            landmarker.detectAsync(mpImage, frameTimeMs)
        } catch (t: Throwable) {
            Log.e(TAG, "Frame detection failed", t)
        } finally {
            imageProxy.close()
        }
    }

    private fun handleResult(result: FaceLandmarkerResult, @Suppress("UNUSED_PARAMETER") input: MPImage) {
        val now = SystemClock.uptimeMillis()
        val inferenceMs = (now - lastFrameStartMs).coerceIn(0L, 999L).toInt()
        val landmarksList = result.faceLandmarks()

        if (landmarksList.isEmpty()) {
            onMetricsReady(
                FaceFrameMetrics(
                    timestampMs = now,
                    faceDetected = false,
                    frameLuma = lastFrameLuma,
                    inferenceMs = inferenceMs
                )
            )
            return
        }

        val face = landmarksList[0]
        val leftEar = computeEar(face, LEFT_EYE_EAR_INDICES)
        val rightEar = computeEar(face, RIGHT_EYE_EAR_INDICES)
        val avgEar = (leftEar + rightEar) / 2f

        val blendshapes = result.faceBlendshapes()
            .takeIf { it.isPresent && it.get().isNotEmpty() }
            ?.get()
            ?.get(0)
            ?.associate { it.categoryName() to it.score() }
            .orEmpty()

        val blinkLeft = blendshapes["eyeBlinkLeft"] ?: 0f
        val blinkRight = blendshapes["eyeBlinkRight"] ?: 0f
        val avgBlink = (blinkLeft + blinkRight) / 2f
        val jawOpen = blendshapes["jawOpen"] ?: 0f
        val smileScore = ((blendshapes["mouthSmileLeft"] ?: 0f) + (blendshapes["mouthSmileRight"] ?: 0f)) / 2f

        val (pitchDeg, yawDeg) = extractPitchYawDeg(result)
        val eyeToCheekRatio = computeEyeToCheekLumaRatio(lastRotatedBitmap, face)

        val leftEyeContour = extractPoints(face, LEFT_EYE_CONTOUR_INDICES)
        val rightEyeContour = extractPoints(face, RIGHT_EYE_CONTOUR_INDICES)
        val faceOvalContour = extractPoints(face, FACE_OVAL_INDICES)

        onMetricsReady(
            FaceFrameMetrics(
                timestampMs = now,
                faceDetected = true,
                ear = avgEar,
                eyeBlinkScore = avgBlink,
                jawOpenScore = jawOpen,
                smileScore = smileScore,
                headPitchDeg = pitchDeg,
                headYawDeg = yawDeg,
                frameLuma = lastFrameLuma,
                eyeToCheekLumaRatio = eyeToCheekRatio,
                inferenceMs = inferenceMs,
                leftEyeContour = leftEyeContour,
                rightEyeContour = rightEyeContour,
                faceOvalContour = faceOvalContour
            )
        )
    }

    private fun extractPoints(
        face: List<NormalizedLandmark>,
        indices: IntArray
    ): List<NormalizedPoint> = buildList(indices.size) {
        for (idx in indices) {
            val lm = face.getOrNull(idx) ?: continue
            add(NormalizedPoint(lm.x(), lm.y()))
        }
    }

    private fun computeEar(face: List<NormalizedLandmark>, idx: IntArray): Float {
        if (face.size <= idx.max()) return 0.30f
        val p0 = face[idx[0]]
        val p1 = face[idx[1]]
        val p2 = face[idx[2]]
        val p3 = face[idx[3]]
        val p4 = face[idx[4]]
        val p5 = face[idx[5]]

        val vertical1 = dist(p1, p5)
        val vertical2 = dist(p2, p4)
        val horizontal = dist(p0, p3).coerceAtLeast(1e-4f)
        return (vertical1 + vertical2) / (2f * horizontal)
    }

    private fun dist(a: NormalizedLandmark, b: NormalizedLandmark): Float {
        return hypot(a.x() - b.x(), a.y() - b.y())
    }

    private fun extractPitchYawDeg(result: FaceLandmarkerResult): Pair<Float, Float> {
        val matricesOpt = result.facialTransformationMatrixes()
        if (!matricesOpt.isPresent || matricesOpt.get().isEmpty()) return 0f to 0f
        val m = matricesOpt.get()[0]
        if (m.size < 16) return 0f to 0f

        // 4x4 row-major dönüş matrisinden Pitch (X) ve Yaw (Y) çıkarımı
        val pitchRad = atan2(m[9].toDouble(), m[10].toDouble())
        val yawRad = asin((-m[8].toDouble()).coerceIn(-1.0, 1.0))
        return Math.toDegrees(pitchRad).toFloat() to Math.toDegrees(yawRad).toFloat()
    }

    private fun computeEyeToCheekLumaRatio(
        bitmap: Bitmap?,
        face: List<NormalizedLandmark>
    ): Float {
        if (bitmap == null || bitmap.isRecycled || face.size < 400) return 1.0f
        return try {
            val eyeLuma = averageLandmarkPatchLuma(bitmap, face, EYE_SAMPLE_INDICES)
            val cheekLuma = averageLandmarkPatchLuma(bitmap, face, CHEEK_FOREHEAD_SAMPLE_INDICES)
            (eyeLuma / cheekLuma.coerceAtLeast(15f)).coerceIn(0.05f, 2.0f)
        } catch (_: Throwable) {
            1.0f
        }
    }

    private fun averageLandmarkPatchLuma(
        bitmap: Bitmap,
        face: List<NormalizedLandmark>,
        indices: IntArray
    ): Float {
        var sum = 0.0
        var count = 0
        for (idx in indices) {
            val lm = face.getOrNull(idx) ?: continue
            val cx = (lm.x() * bitmap.width).toInt().coerceIn(2, (bitmap.width - 3).coerceAtLeast(2))
            val cy = (lm.y() * bitmap.height).toInt().coerceIn(2, (bitmap.height - 3).coerceAtLeast(2))
            for (dy in -2..2 step 2) {
                for (dx in -2..2 step 2) {
                    val pixel = bitmap.getPixel(cx + dx, cy + dy)
                    val r = (pixel shr 16) and 0xFF
                    val g = (pixel shr 8) and 0xFF
                    val b = pixel and 0xFF
                    sum += (0.299 * r + 0.587 * g + 0.114 * b)
                    count++
                }
            }
        }
        return if (count == 0) 128f else (sum / count).toFloat()
    }

    private fun estimateLuma(bitmap: Bitmap): Float {
        val stepX = (bitmap.width / 16).coerceAtLeast(1)
        val stepY = (bitmap.height / 16).coerceAtLeast(1)
        var sum = 0.0
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                sum += (0.299 * r + 0.587 * g + 0.114 * b)
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 128f else (sum / count).toFloat()
    }

    fun close() {
        try {
            faceLandmarker?.close()
        } catch (_: Throwable) {
        }
        faceLandmarker = null
        lastRotatedBitmap = null
    }

    companion object {
        private const val TAG = "FaceLandmarkerHelper"
        private const val MODEL_ASSET_PATH = "face_landmarker.task"

        private val LEFT_EYE_EAR_INDICES = intArrayOf(33, 160, 158, 133, 153, 144)
        private val RIGHT_EYE_EAR_INDICES = intArrayOf(362, 385, 387, 263, 373, 380)
        private val EYE_SAMPLE_INDICES = intArrayOf(159, 145, 386, 374)
        private val CHEEK_FOREHEAD_SAMPLE_INDICES = intArrayOf(10, 50, 280, 151)

        private val LEFT_EYE_CONTOUR_INDICES = intArrayOf(
            33, 246, 161, 160, 159, 158, 157, 173, 133, 155, 154, 153, 145, 144, 163, 7
        )
        private val RIGHT_EYE_CONTOUR_INDICES = intArrayOf(
            362, 398, 384, 385, 386, 387, 388, 466, 263, 249, 390, 373, 374, 380, 381, 382
        )
        private val FACE_OVAL_INDICES = intArrayOf(
            10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288,
            397, 365, 379, 378, 400, 377, 152, 148, 176, 149, 150, 136,
            172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67, 109
        )
    }
}
