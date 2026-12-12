package com.gozcuyol.app.domain.detector

import com.gozcuyol.app.domain.model.CrashEvaluation
import com.gozcuyol.app.domain.model.CrashStatus
import com.gozcuyol.app.domain.model.MotionSample
import kotlin.math.abs

data class CrashConfig(
    val drivingImpactThresholdG: Float = 3.8f,
    val highImpactNoGyroThresholdG: Float = 5.0f,
    val severeStoppedImpactThresholdG: Float = 8.0f,
    val tunnelFallbackThresholdG: Float = 6.0f,
    val drivingGyroThresholdRad: Float = 2.0f,
    val tunnelGyroThresholdRad: Float = 3.5f,
    val minDrivingSpeedKmh: Float = 25f,
    val maxPostCrashSpeedKmh: Float = 8f,
    val minSpeedDropRatio: Float = 0.55f,
    val preImpactSpeedWindowMs: Long = 3_000L,
    val evaluationWindowMs: Long = 2_500L,
    val tunnelStillnessDurationMs: Long = 1_500L,
    val stillnessGDeviation: Float = 0.35f,
    val stillnessMaxGyroRad: Float = 0.8f
)

/**
 * Çok aşamalı Sensör Füzyonu Kaza Sınıflandırıcı (Saf Kotlin, %100 birim test edilebilir).
 *
 * - Aşama 1: G-kuvveti + açısal darbe tespiti (dururken telefon düşmesini eler)
 * - Aşama 2: 2.5 sn darbe sonrası doğrulama (GPS hız düşüşü ile kasis/çukur yanlış alarmını eler;
 *            GPS yoksa tünel fallback hareketsizlik kontrolü devreye girer)
 */
class CrashDetector(
    private val config: CrashConfig = CrashConfig()
) {
    private data class SpeedSample(val timestampMs: Long, val speedKmh: Float)

    private val recentSpeeds = ArrayDeque<SpeedSample>()

    private var status: CrashStatus = CrashStatus.NORMAL
    private var impactTimestampMs: Long = 0L
    private var impactPeakG: Float = 0f
    private var impactHadValidGps: Boolean = false
    private var impactWasSevereStopped: Boolean = false
    private var preImpactMaxSpeed: Float? = null
    private var stillnessSinceMs: Long? = null
    private var confirmedReason: String = ""

    fun reset() {
        recentSpeeds.clear()
        status = CrashStatus.NORMAL
        impactTimestampMs = 0L
        impactPeakG = 0f
        impactHadValidGps = false
        impactWasSevereStopped = false
        preImpactMaxSpeed = null
        stillnessSinceMs = null
        confirmedReason = ""
    }

    fun processSample(sample: MotionSample): CrashEvaluation {
        val now = sample.timestampMs

        if (sample.hasValidGps && sample.speedKmh != null) {
            recentSpeeds.addLast(SpeedSample(now, sample.speedKmh))
            while (recentSpeeds.isNotEmpty() && now - recentSpeeds.first().timestampMs > config.preImpactSpeedWindowMs) {
                recentSpeeds.removeFirst()
            }
        }

        if (status == CrashStatus.CRASH_CONFIRMED) {
            return buildEvaluation(sample, confirmedReason)
        }

        if (status == CrashStatus.NORMAL) {
            val preSpeed = recentSpeeds.maxOfOrNull { it.speedKmh }
            val isDriving = sample.hasValidGps && (preSpeed ?: 0f) >= config.minDrivingSpeedKmh

            val drivingShock = isDriving &&
                sample.gForce >= config.drivingImpactThresholdG &&
                (sample.angularSpeedRadPerSec >= config.drivingGyroThresholdRad ||
                    sample.gForce >= config.highImpactNoGyroThresholdG)

            val severeStoppedHit = sample.gForce >= config.severeStoppedImpactThresholdG

            val tunnelShock = !sample.hasValidGps &&
                sample.gForce >= config.tunnelFallbackThresholdG &&
                sample.angularSpeedRadPerSec >= config.tunnelGyroThresholdRad

            if (drivingShock || severeStoppedHit || tunnelShock) {
                status = CrashStatus.IMPACT_EVALUATING
                impactTimestampMs = now
                impactPeakG = sample.gForce
                impactHadValidGps = sample.hasValidGps && isDriving
                impactWasSevereStopped = severeStoppedHit && !isDriving
                preImpactMaxSpeed = preSpeed
                stillnessSinceMs = null
            }

            return buildEvaluation(sample, if (status == CrashStatus.IMPACT_EVALUATING) "Darbe doğrulanıyor" else "Normal")
        }

        // status == IMPACT_EVALUATING
        if (sample.gForce > impactPeakG) {
            impactPeakG = sample.gForce
        }

        val elapsed = now - impactTimestampMs

        // Aşırı sert durgun çarpışma (ör. kırmızı ışıkta arkadan 8G+ darbe)
        if (impactWasSevereStopped) {
            if (elapsed >= 1_000L) {
                status = CrashStatus.CRASH_CONFIRMED
                confirmedReason = "Çok yüksek darbe (${String.format("%.1f", impactPeakG)}G) tespit edildi!"
                return buildEvaluation(sample, confirmedReason)
            }
            return buildEvaluation(sample, "Yüksek darbe doğrulanıyor")
        }

        // GPS mevcutsa darbe sonrası ani hız düşüşü kontrolü (kasis/çukur filtresi)
        if (impactHadValidGps && sample.hasValidGps && sample.speedKmh != null) {
            val preSpeed = (preImpactMaxSpeed ?: config.minDrivingSpeedKmh).coerceAtLeast(1f)
            val dropRatio = (preSpeed - sample.speedKmh) / preSpeed
            val stoppedOrSlowed = sample.speedKmh <= config.maxPostCrashSpeedKmh ||
                dropRatio >= config.minSpeedDropRatio

            if (stoppedOrSlowed && elapsed >= 600L) {
                status = CrashStatus.CRASH_CONFIRMED
                confirmedReason = "Çarpışma (${String.format("%.1f", impactPeakG)}G) ve ani hız düşüşü (${preSpeed.toInt()}→${sample.speedKmh.toInt()} km/sa)"
                return buildEvaluation(sample, confirmedReason)
            }

            if (elapsed >= config.evaluationWindowMs) {
                // Araç normal hızda devam ediyor -> kasis / çukur olarak elendi!
                resetToNormalAfterDismissal()
                return buildEvaluation(sample, "Kasis/çukur olarak elendi")
            }
            return buildEvaluation(sample, "Hız değişimi kontrol ediliyor")
        }

        // Tünel / GPS yok fallback: darbe sonrası hareketsizlik kontrolü
        val isStill = abs(sample.gForce - 1.0f) <= config.stillnessGDeviation &&
            sample.angularSpeedRadPerSec <= config.stillnessMaxGyroRad
        if (isStill) {
            if (stillnessSinceMs == null) stillnessSinceMs = now
            if (now - (stillnessSinceMs ?: now) >= config.tunnelStillnessDurationMs) {
                status = CrashStatus.CRASH_CONFIRMED
                confirmedReason = "GPS'siz yüksek darbe (${String.format("%.1f", impactPeakG)}G) + hareketsizlik"
                return buildEvaluation(sample, confirmedReason)
            }
        } else {
            stillnessSinceMs = null
        }

        if (elapsed >= config.evaluationWindowMs + config.tunnelStillnessDurationMs) {
            resetToNormalAfterDismissal()
            return buildEvaluation(sample, "Darbe doğrulanmadı")
        }

        return buildEvaluation(sample, "Tünel/sensör doğrulaması sürüyor")
    }

    private fun resetToNormalAfterDismissal() {
        status = CrashStatus.NORMAL
        impactTimestampMs = 0L
        impactPeakG = 0f
        impactHadValidGps = false
        impactWasSevereStopped = false
        preImpactMaxSpeed = null
        stillnessSinceMs = null
    }

    private fun buildEvaluation(sample: MotionSample, reason: String): CrashEvaluation {
        return CrashEvaluation(
            status = status,
            peakGForce = impactPeakG.coerceAtLeast(sample.gForce),
            preImpactSpeedKmh = preImpactMaxSpeed,
            postImpactSpeedKmh = sample.speedKmh,
            reasonTr = reason,
            timestampMs = sample.timestampMs
        )
    }
}
