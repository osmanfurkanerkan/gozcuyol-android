package com.gozcuyol.app.ui.cockpit

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import com.gozcuyol.app.domain.detector.DrowsinessDetector
import com.gozcuyol.app.domain.model.AlertReason
import com.gozcuyol.app.domain.model.CockpitTelemetry
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.domain.model.FaceFrameMetrics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CockpitViewModel : ViewModel() {

    private val detector = DrowsinessDetector()

    private val _telemetry = MutableStateFlow(CockpitTelemetry())
    val telemetry: StateFlow<CockpitTelemetry> = _telemetry.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var fpsWindowStartMs = 0L
    private var framesInWindow = 0
    private var currentFps = 0
    private var demoSimulationActive = false

    fun toggleMonitoring() {
        val nextActive = !_telemetry.value.isMonitoringActive
        if (nextActive) {
            detector.reset()
            demoSimulationActive = false
            fpsWindowStartMs = SystemClock.uptimeMillis()
            framesInWindow = 0
            currentFps = 0
            _errorMessage.value = null
            _telemetry.update {
                it.copy(
                    isMonitoringActive = true,
                    state = DrowsinessState.CALIBRATING,
                    alertReason = AlertReason.NONE,
                    calibrationProgress = 0f,
                    yawnCount = 0,
                    warningCount = 0,
                    criticalAlarmCount = 0
                )
            }
        } else {
            demoSimulationActive = false
            _telemetry.update {
                it.copy(
                    isMonitoringActive = false,
                    state = DrowsinessState.ATTENTIVE,
                    alertReason = AlertReason.NONE,
                    fps = 0,
                    leftEyeContour = emptyList(),
                    rightEyeContour = emptyList(),
                    faceOvalContour = emptyList()
                )
            }
        }
    }

    fun toggleEngineerOverlay() {
        _telemetry.update {
            it.copy(isEngineerOverlayEnabled = !it.isEngineerOverlayEnabled)
        }
    }

    fun onDelegateDetected(label: String) {
        _telemetry.update { it.copy(delegateLabel = label) }
    }

    fun onCameraError(message: String) {
        _errorMessage.value = message
    }

    fun onFaceMetrics(metrics: FaceFrameMetrics) {
        if (!_telemetry.value.isMonitoringActive || demoSimulationActive) return

        framesInWindow++
        val elapsedFps = metrics.timestampMs - fpsWindowStartMs
        if (elapsedFps >= 1000L) {
            currentFps = ((framesInWindow * 1000L) / elapsedFps).toInt()
            framesInWindow = 0
            fpsWindowStartMs = metrics.timestampMs
        }

        val eval = detector.processFrame(metrics)
        _telemetry.update {
            it.copy(
                state = eval.state,
                alertReason = eval.reason,
                earValue = metrics.ear,
                calibratedEarBase = eval.calibratedEarBase,
                calibrationProgress = eval.calibrationProgress,
                perclosPercent = eval.perclosPercent,
                headPitchDeg = metrics.headPitchDeg,
                headYawDeg = metrics.headYawDeg,
                frameLuma = metrics.frameLuma,
                fps = currentFps,
                inferenceMs = metrics.inferenceMs,
                yawnCount = eval.yawnCount,
                warningCount = eval.warningCount,
                criticalAlarmCount = eval.criticalAlarmCount,
                leftEyeContour = metrics.leftEyeContour,
                rightEyeContour = metrics.rightEyeContour,
                faceOvalContour = metrics.faceOvalContour
            )
        }
    }

    /**
     * Jüri masasında veya kamerasız emülatörde gerçek DrowsinessDetector durum makinesini
     * 1.6 saniyelik kapalı göz senaryosuyla tetikler.
     */
    fun triggerDemoMicroSleep() {
        detector.reset()
        demoSimulationActive = true

        // 3 sn kalibrasyon enjeksiyonu
        for (t in 0L..3200L step 200L) {
            detector.processFrame(
                FaceFrameMetrics(timestampMs = t, faceDetected = true, ear = 0.31f, eyeBlinkScore = 0.08f)
            )
        }
        // 1.6 sn mikro-uyku enjeksiyonu
        var eval = detector.processFrame(
            FaceFrameMetrics(timestampMs = 3400L, faceDetected = true, ear = 0.10f, eyeBlinkScore = 0.88f)
        )
        for (t in 3600L..5200L step 200L) {
            eval = detector.processFrame(
                FaceFrameMetrics(
                    timestampMs = t,
                    faceDetected = true,
                    ear = 0.10f,
                    eyeBlinkScore = 0.88f,
                    headPitchDeg = -19.5f
                )
            )
        }

        _telemetry.update {
            it.copy(
                isMonitoringActive = true,
                state = eval.state,
                alertReason = eval.reason,
                earValue = 0.10f,
                calibratedEarBase = eval.calibratedEarBase,
                calibrationProgress = 1f,
                perclosPercent = 42,
                headPitchDeg = -19.5f,
                fps = 24,
                inferenceMs = 26,
                yawnCount = eval.yawnCount,
                warningCount = eval.warningCount,
                criticalAlarmCount = eval.criticalAlarmCount
            )
        }
    }

    fun recoverFromDemo() {
        demoSimulationActive = false
        detector.reset()
        _telemetry.update {
            it.copy(
                state = DrowsinessState.ATTENTIVE,
                alertReason = AlertReason.NONE,
                earValue = 0.31f,
                perclosPercent = 4,
                headPitchDeg = -1.2f,
                calibrationProgress = 1f
            )
        }
    }
}
