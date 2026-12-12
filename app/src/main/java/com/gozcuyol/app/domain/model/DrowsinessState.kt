package com.gozcuyol.app.domain.model

enum class DrowsinessState(val labelTr: String) {
    CALIBRATING("Kalibrasyon (3 sn)"),
    ATTENTIVE("Dikkatli Sürüş"),
    WARNING_L1("Yorgunluk Belirtisi"),
    CRITICAL_ALARM("KRİTİK UYKU ALARMI"),
    NO_FACE_LOW_LIGHT("Yüz / Işık Yetersiz")
}

data class CockpitTelemetry(
    val state: DrowsinessState = DrowsinessState.ATTENTIVE,
    val earValue: Float = 0.31f,
    val perclosPercent: Int = 6,
    val headPitchDeg: Float = -2.4f,
    val fps: Int = 12,
    val inferenceMs: Int = 28,
    val isEngineerOverlayEnabled: Boolean = true,
    val isMonitoringActive: Boolean = false
)
