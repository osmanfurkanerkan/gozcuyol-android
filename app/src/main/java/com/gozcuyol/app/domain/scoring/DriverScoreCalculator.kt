package com.gozcuyol.app.domain.scoring

/**
 * Her sürüş oturumu için 0–100 arası Sürüş Güvenlik Skoru hesaplar.
 * Saf Kotlin sınıfıdır — Android SDK bağımlılığı olmadan %100 birim test edilebilir.
 */
object DriverScoreCalculator {

    private const val CRITICAL_ALARM_PENALTY = 20
    private const val WARNING_PENALTY = 7
    private const val YAWN_PENALTY = 3

    fun calculate(
        criticalAlarmCount: Int,
        warningCount: Int,
        yawnCount: Int
    ): Int {
        require(criticalAlarmCount >= 0 && warningCount >= 0 && yawnCount >= 0) {
            "Uyarı sayıları negatif olamaz."
        }
        val totalPenalty = (criticalAlarmCount * CRITICAL_ALARM_PENALTY) +
            (warningCount * WARNING_PENALTY) +
            (yawnCount * YAWN_PENALTY)
        return (100 - totalPenalty).coerceIn(0, 100)
    }
}
