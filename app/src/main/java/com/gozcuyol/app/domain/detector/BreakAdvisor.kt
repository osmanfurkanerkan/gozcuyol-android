package com.gozcuyol.app.domain.detector

data class BreakRecommendation(
    val isRecommended: Boolean,
    val reasonTr: String?
)

/**
 * 3 Katmanlı Akıllı Mola & Park Durumu Yöneticisi (Saf Kotlin):
 * 1. Kesintisiz 2 saat sürüş veya çoklu yorgunluk uyarısında 15 dk mola önerisi
 * 2. Gerçek GPS fix varken 10 sn+ hareketsizlikte (< 3 km/sa) park/kırmızı ışık susturma
 */
class BreakAdvisor(
    private val maxContinuousDrivingSeconds: Long = 7_200L, // 2 saat
    private val parkedSpeedThresholdKmh: Float = 3.0f,
    private val parkedConfirmDurationMs: Long = 10_000L
) {
    private var stationarySinceMs: Long? = null
    private var isParked: Boolean = false

    fun reset() {
        stationarySinceMs = null
        isParked = false
    }

    fun updateVehicleMotion(
        timestampMs: Long,
        speedKmh: Float?,
        hasValidGps: Boolean
    ): Boolean {
        // GPS yoksa (masaüstü/emülatör/tünel) park susturmasını asla yanlışlıkla devreye alma
        if (!hasValidGps || speedKmh == null) {
            stationarySinceMs = null
            isParked = false
            return false
        }

        if (speedKmh < parkedSpeedThresholdKmh) {
            if (stationarySinceMs == null) stationarySinceMs = timestampMs
            if (timestampMs - (stationarySinceMs ?: timestampMs) >= parkedConfirmDurationMs) {
                isParked = true
            }
        } else {
            stationarySinceMs = null
            isParked = false
        }
        return isParked
    }

    fun evaluateBreakRecommendation(
        continuousDrivingSeconds: Long,
        criticalAlarmCount: Int,
        warningCount: Int,
        yawnCount: Int
    ): BreakRecommendation {
        return when {
            criticalAlarmCount >= 2 -> BreakRecommendation(
                isRecommended = true,
                reasonTr = "2+ kritik uyku alarmı! Hemen güvenli bir tesiste en az 15 dk mola verin."
            )
            continuousDrivingSeconds >= maxContinuousDrivingSeconds -> BreakRecommendation(
                isRecommended = true,
                reasonTr = "2 saattir kesintisiz sürüyorsunuz — 15 dakika dinlenme molası önerilir."
            )
            yawnCount >= 4 || warningCount >= 3 -> BreakRecommendation(
                isRecommended = true,
                reasonTr = "Yorgunluk belirtileri birikti — en yakın tesiste kısa bir mola verin."
            )
            else -> BreakRecommendation(isRecommended = false, reasonTr = null)
        }
    }
}
