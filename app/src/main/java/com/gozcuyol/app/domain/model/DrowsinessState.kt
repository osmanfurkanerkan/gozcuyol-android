package com.gozcuyol.app.domain.model

import com.gozcuyol.app.domain.performance.ThermalLevel

enum class DrowsinessState(val labelTr: String) {
    CALIBRATING("Kalibrasyon (3 sn)"),
    ATTENTIVE("Dikkatli Sürüş"),
    WARNING_L1("Yorgunluk Belirtisi"),
    CRITICAL_ALARM("KRİTİK UYKU ALARMI"),
    NO_FACE_LOW_LIGHT("Yüz / Işık Yetersiz"),
    ON_BREAK("Molada (Dinlenme)"),
    PARKED_STANDBY("Araç Duruyor (Beklemede)")
}

enum class AlertReason(val messageTr: String) {
    NONE("Her şey yolunda"),
    MICRO_SLEEP("Gözleriniz 1,5 saniyeden uzun süredir kapalı!"),
    PERCLOS_HIGH("Göz kapalılık oranı kritik seviyede (PERCLOS)"),
    HEAD_DROP("Başınız öne düştü — uyanın!"),
    FREQUENT_YAWNING("Sık esneme tespit edildi, mola vermeyi düşünün"),
    LOOKING_AWAY("Gözünüzü yoldan ayırdınız"),
    NO_FACE_OR_LOW_LIGHT("Yüz algılanamıyor veya kabin ışığı çok düşük"),
    SUNGLASSES_AUTO("Güneş gözlüğü algılandı — baş düşmesi ve esneme modu aktif"),
    ON_BREAK("Mola aktif — kamera ve alarmlar dinlenmede"),
    PARKED_STANDBY("Araç duruyor (GPS < 3 km/sa) — alarmlar sessiz beklemede")
}

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class FaceFrameMetrics(
    val timestampMs: Long,
    val faceDetected: Boolean,
    val ear: Float = 0f,
    val eyeBlinkScore: Float = 0f,
    val jawOpenScore: Float = 0f,
    val smileScore: Float = 0f,
    val headPitchDeg: Float = 0f,
    val headYawDeg: Float = 0f,
    val frameLuma: Float = 128f,
    val eyeToCheekLumaRatio: Float = 1.0f,
    val inferenceMs: Int = 0,
    val leftEyeContour: List<NormalizedPoint> = emptyList(),
    val rightEyeContour: List<NormalizedPoint> = emptyList(),
    val faceOvalContour: List<NormalizedPoint> = emptyList()
)

data class DrowsinessEvaluation(
    val state: DrowsinessState,
    val reason: AlertReason,
    val perclosPercent: Int,
    val calibrationProgress: Float,
    val calibratedEarBase: Float,
    val autoSunglassesActive: Boolean,
    val yawnCount: Int,
    val warningCount: Int,
    val criticalAlarmCount: Int
)

data class CockpitTelemetry(
    val state: DrowsinessState = DrowsinessState.ATTENTIVE,
    val alertReason: AlertReason = AlertReason.NONE,
    val earValue: Float = 0.31f,
    val calibratedEarBase: Float = 0.31f,
    val earHistory: List<Float> = emptyList(),
    val liveSafetyScore: Int = 100,
    val calibrationProgress: Float = 1f,
    val perclosPercent: Int = 0,
    val headPitchDeg: Float = 0f,
    val headYawDeg: Float = 0f,
    val frameLuma: Float = 128f,
    val eyeToCheekLumaRatio: Float = 1.0f,
    val fps: Int = 0,
    val targetFps: Int = 10,
    val inferenceMs: Int = 0,
    val thermalLevel: ThermalLevel = ThermalLevel.NOMINAL,
    val batteryTempC: Float = 30.0f,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isLowBatteryEco: Boolean = false,
    val isAutoDimEnabled: Boolean = true,
    val isNightRedGlowActive: Boolean = false,
    val isSunglassesMode: Boolean = false,
    val isAutoSunglassesActive: Boolean = false,
    val isOnBreak: Boolean = false,
    val isParkedStandby: Boolean = false,
    val breakElapsedSeconds: Long = 0L,
    val drivingElapsedSeconds: Long = 0L,
    val isBreakRecommended: Boolean = false,
    val breakRecommendationReason: String? = null,
    val isBlackboxActive: Boolean = false,
    val blackboxBufferedFrames: Int = 0,
    val lockedIncidentCount: Int = 0,
    val benchmarkSampleCount: Int = 0,
    val benchmarkAvgMs: Int = 0,
    val benchmarkP95Ms: Int = 0,
    val currentGForce: Float = 1.0f,
    val peakGForce: Float = 1.0f,
    val speedKmh: Float = 0f,
    val hasValidGps: Boolean = false,
    val yawnCount: Int = 0,
    val warningCount: Int = 0,
    val criticalAlarmCount: Int = 0,
    val delegateLabel: String = "CPU",
    val isEngineerOverlayEnabled: Boolean = false,
    val isMonitoringActive: Boolean = false,
    val leftEyeContour: List<NormalizedPoint> = emptyList(),
    val rightEyeContour: List<NormalizedPoint> = emptyList(),
    val faceOvalContour: List<NormalizedPoint> = emptyList()
)
