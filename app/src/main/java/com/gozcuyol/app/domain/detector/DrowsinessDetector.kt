package com.gozcuyol.app.domain.detector

import com.gozcuyol.app.domain.model.AlertReason
import com.gozcuyol.app.domain.model.DrowsinessEvaluation
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.domain.model.FaceFrameMetrics
import kotlin.math.abs

data class DrowsinessConfig(
    val calibrationDurationMs: Long = 3_000L,
    val microSleepDurationMs: Long = 1_500L,
    val perclosWindowMs: Long = 60_000L,
    val perclosMinWindowMs: Long = 10_000L,
    val perclosCriticalThreshold: Float = 0.38f,
    val headDropDeltaDeg: Float = 18f,
    val headDropDurationMs: Long = 1_200L,
    val sunglassesHeadDropDeltaDeg: Float = 14f,
    val sunglassesHeadDropDurationMs: Long = 900L,
    val yawnJawThreshold: Float = 0.52f,
    val yawnMinDurationMs: Long = 1_100L,
    val yawnWarningCount: Int = 3,
    val yawnWindowMs: Long = 180_000L,
    val lookingAwayYawDeg: Float = 28f,
    val lookingAwayDurationMs: Long = 2_500L,
    val noFaceDurationMs: Long = 3_000L,
    val lowLightLumaThreshold: Float = 28f,
    val recoveryOpenDurationMs: Long = 1_000L,
    // Faz 3.5: Optik gözlük parlama EMA filtresi & Otomatik güneş gözlüğü kontrast eşikleri
    val emaAlphaNormal: Float = 0.65f,
    val emaAlphaGlareSpike: Float = 0.15f,
    val glareSpikeEarJump: Float = 0.16f,
    val autoSunglassesMinDayLuma: Float = 75f,
    val autoSunglassesEnterRatio: Float = 0.48f,
    val autoSunglassesExitRatio: Float = 0.62f,
    val autoSunglassesConfirmMs: Long = 2_000L
)

/**
 * Saf Kotlin yorgunluk ve dikkat dağınıklığı durum makinesi.
 * - Optik gözlük cam parlamalarına karşı EMA + spike sönümleme
 * - Gündüz göz/yanak parlaklık oranından otomatik güneş gözlüğü algılama
 * - Park / kırmızı ışık duruşunda yanlış alarm susturma
 */
class DrowsinessDetector(
    private val config: DrowsinessConfig = DrowsinessConfig()
) {
    private data class EyeSample(val timestampMs: Long, val isClosed: Boolean)

    private var calibrationStartMs: Long? = null
    private var isCalibrated: Boolean = false
    private val calibrationEarSamples = mutableListOf<Float>()
    private val calibrationPitchSamples = mutableListOf<Float>()
    private var earBase: Float = 0.30f
    private var pitchBase: Float = 0f

    private var smoothedEar: Float? = null
    private var smoothedBlink: Float? = null

    private var darkEyesSinceMs: Long? = null
    private var clearEyesSinceMs: Long? = null
    private var autoSunglassesActive: Boolean = false

    private val perclosSamples = ArrayDeque<EyeSample>()
    private val yawnTimestamps = ArrayDeque<Long>()

    private var eyesClosedSinceMs: Long? = null
    private var headDroppedSinceMs: Long? = null
    private var lookingAwaySinceMs: Long? = null
    private var yawnStartedMs: Long? = null
    private var yawnRecordedForCurrentOpen: Boolean = false
    private var noFaceSinceMs: Long? = null
    private var recoveryOpenSinceMs: Long? = null

    private var currentState: DrowsinessState = DrowsinessState.CALIBRATING
    private var currentReason: AlertReason = AlertReason.NONE

    private var yawnCount: Int = 0
    private var warningCount: Int = 0
    private var criticalAlarmCount: Int = 0

    fun reset() {
        calibrationStartMs = null
        isCalibrated = false
        calibrationEarSamples.clear()
        calibrationPitchSamples.clear()
        earBase = 0.30f
        pitchBase = 0f
        smoothedEar = null
        smoothedBlink = null
        darkEyesSinceMs = null
        clearEyesSinceMs = null
        autoSunglassesActive = false
        perclosSamples.clear()
        yawnTimestamps.clear()
        eyesClosedSinceMs = null
        headDroppedSinceMs = null
        lookingAwaySinceMs = null
        yawnStartedMs = null
        yawnRecordedForCurrentOpen = false
        noFaceSinceMs = null
        recoveryOpenSinceMs = null
        currentState = DrowsinessState.CALIBRATING
        currentReason = AlertReason.NONE
        yawnCount = 0
        warningCount = 0
        criticalAlarmCount = 0
    }

    fun processFrame(
        metrics: FaceFrameMetrics,
        sunglassesMode: Boolean = false,
        isVehicleParked: Boolean = false
    ): DrowsinessEvaluation {
        val now = metrics.timestampMs

        // 0. Araç GPS ile kanıtlı şekilde duruyorsa (kırmızı ışık / benzinlik) yanlış alarmları sustur
        if (isVehicleParked) {
            eyesClosedSinceMs = null
            headDroppedSinceMs = null
            lookingAwaySinceMs = null
            noFaceSinceMs = null
            currentState = DrowsinessState.PARKED_STANDBY
            currentReason = AlertReason.PARKED_STANDBY
            return buildEvaluation(now)
        }

        // 1. Yüz yok veya aşırı karanlık kontrolü
        if (!metrics.faceDetected || metrics.frameLuma < config.lowLightLumaThreshold) {
            if (noFaceSinceMs == null) noFaceSinceMs = now
            val noFaceElapsed = now - (noFaceSinceMs ?: now)
            if (noFaceElapsed >= config.noFaceDurationMs) {
                transitionTo(DrowsinessState.NO_FACE_LOW_LIGHT, AlertReason.NO_FACE_OR_LOW_LIGHT)
            }
            return buildEvaluation(now)
        }
        noFaceSinceMs = null

        // 1.5 Optik gözlük far parlamasına (glare) karşı EMA + ani sıçrama sönümleme
        val prevEar = smoothedEar
        val prevBlink = smoothedBlink
        val earVal = if (prevEar == null) {
            metrics.ear
        } else {
            val earJump = abs(metrics.ear - prevEar)
            val blinkJump = abs(metrics.eyeBlinkScore - (prevBlink ?: metrics.eyeBlinkScore))
            // Göz kırpma skoru değişmezken tek karelik ani EAR sıçraması -> optik gözlük cam parlaması
            val alpha = if (earJump > config.glareSpikeEarJump && blinkJump < 0.20f) {
                config.emaAlphaGlareSpike
            } else {
                config.emaAlphaNormal
            }
            prevEar + alpha * (metrics.ear - prevEar)
        }
        val blinkVal = if (prevBlink == null) {
            metrics.eyeBlinkScore
        } else {
            prevBlink + config.emaAlphaNormal * (metrics.eyeBlinkScore - prevBlink)
        }
        smoothedEar = earVal
        smoothedBlink = blinkVal

        // 1.6 Otomatik güneş gözlüğü / koyu cam algılama (gündüz göz/yanak parlaklık oranı)
        updateAutoSunglasses(now, metrics.frameLuma, metrics.eyeToCheekLumaRatio)
        val effectiveSunglasses = sunglassesMode || autoSunglassesActive

        // 2. Kişiye özel 3 saniyelik kalibrasyon (optik gözlük çerçevesini doğal tabana oturtur)
        if (!isCalibrated) {
            if (calibrationStartMs == null) calibrationStartMs = now
            if (blinkVal < 0.35f && earVal > 0.14f) {
                calibrationEarSamples.add(earVal)
                calibrationPitchSamples.add(metrics.headPitchDeg)
            }
            val elapsed = now - (calibrationStartMs ?: now)
            if (elapsed >= config.calibrationDurationMs) {
                if (calibrationEarSamples.isNotEmpty()) {
                    earBase = calibrationEarSamples.average().toFloat().coerceIn(0.20f, 0.42f)
                }
                if (calibrationPitchSamples.isNotEmpty()) {
                    pitchBase = calibrationPitchSamples.average().toFloat().coerceIn(-20f, 20f)
                }
                isCalibrated = true
                currentState = DrowsinessState.ATTENTIVE
                currentReason = if (effectiveSunglasses) AlertReason.SUNGLASSES_AUTO else AlertReason.NONE
            } else {
                currentState = DrowsinessState.CALIBRATING
                currentReason = AlertReason.NONE
                return buildEvaluation(now, (elapsed.toFloat() / config.calibrationDurationMs).coerceIn(0f, 1f))
            }
        }

        // 3. Göz kapalılığı tespiti (Gülümseme filtresi + Manuel/Otomatik Güneş gözlüğü fallback)
        val dynamicEarThreshold = earBase * 0.68f
        val isSmiling = metrics.smileScore > 0.50f
        val eyesClosed = if (effectiveSunglasses) {
            false
        } else if (isSmiling) {
            blinkVal >= 0.72f && earVal < dynamicEarThreshold * 0.85f
        } else {
            blinkVal >= 0.55f || earVal < dynamicEarThreshold
        }

        perclosSamples.addLast(EyeSample(now, eyesClosed))
        while (perclosSamples.isNotEmpty() && now - perclosSamples.first().timestampMs > config.perclosWindowMs) {
            perclosSamples.removeFirst()
        }

        if (eyesClosed) {
            if (eyesClosedSinceMs == null) eyesClosedSinceMs = now
            recoveryOpenSinceMs = null
        } else {
            eyesClosedSinceMs = null
        }
        val eyesClosedDuration = eyesClosedSinceMs?.let { now - it } ?: 0L

        // 4. Baş düşmesi (Head Pitch) takibi — Güneş gözlüğünde daha hassas eşik (14° / 900 ms)
        val effectiveHeadDropDelta = if (effectiveSunglasses) config.sunglassesHeadDropDeltaDeg else config.headDropDeltaDeg
        val effectiveHeadDropDuration = if (effectiveSunglasses) config.sunglassesHeadDropDurationMs else config.headDropDurationMs
        val isHeadDropped = (pitchBase - metrics.headPitchDeg) >= effectiveHeadDropDelta
        if (isHeadDropped) {
            if (headDroppedSinceMs == null) headDroppedSinceMs = now
        } else {
            headDroppedSinceMs = null
        }
        val headDroppedDuration = headDroppedSinceMs?.let { now - it } ?: 0L

        // 5. Yoldan bakış ayırma (Ayna kontrolü < 2.5 sn yok sayılır)
        val isLookingAway = abs(metrics.headYawDeg) >= config.lookingAwayYawDeg
        if (isLookingAway) {
            if (lookingAwaySinceMs == null) lookingAwaySinceMs = now
        } else {
            lookingAwaySinceMs = null
        }
        val lookingAwayDuration = lookingAwaySinceMs?.let { now - it } ?: 0L

        // 6. Esneme (Yawn) takibi
        if (metrics.jawOpenScore >= config.yawnJawThreshold) {
            if (yawnStartedMs == null) {
                yawnStartedMs = now
                yawnRecordedForCurrentOpen = false
            } else if (!yawnRecordedForCurrentOpen && now - (yawnStartedMs ?: now) >= config.yawnMinDurationMs) {
                yawnRecordedForCurrentOpen = true
                yawnCount++
                yawnTimestamps.addLast(now)
            }
        } else {
            yawnStartedMs = null
            yawnRecordedForCurrentOpen = false
        }
        while (yawnTimestamps.isNotEmpty() && now - yawnTimestamps.first() > config.yawnWindowMs) {
            yawnTimestamps.removeFirst()
        }

        // 7. Durum Makinesi Kararı
        val perclosRatio = computePerclosRatio(now)
        val isMicroSleep = eyesClosedDuration >= config.microSleepDurationMs
        val isPerclosCritical = perclosRatio >= config.perclosCriticalThreshold
        val isHeadDropCritical = headDroppedDuration >= effectiveHeadDropDuration
        val isFrequentYawning = yawnTimestamps.size >= config.yawnWarningCount
        val isDistracted = lookingAwayDuration >= config.lookingAwayDurationMs

        when {
            isMicroSleep -> transitionTo(DrowsinessState.CRITICAL_ALARM, AlertReason.MICRO_SLEEP)
            isHeadDropCritical -> transitionTo(DrowsinessState.CRITICAL_ALARM, AlertReason.HEAD_DROP)
            isPerclosCritical -> transitionTo(DrowsinessState.CRITICAL_ALARM, AlertReason.PERCLOS_HIGH)
            currentState == DrowsinessState.CRITICAL_ALARM -> {
                if (!eyesClosed && !isHeadDropped) {
                    if (recoveryOpenSinceMs == null) recoveryOpenSinceMs = now
                    if (now - (recoveryOpenSinceMs ?: now) >= config.recoveryOpenDurationMs) {
                        val normalReason = if (effectiveSunglasses) AlertReason.SUNGLASSES_AUTO else AlertReason.NONE
                        transitionTo(DrowsinessState.ATTENTIVE, normalReason)
                        recoveryOpenSinceMs = null
                    }
                } else {
                    recoveryOpenSinceMs = null
                }
            }
            isDistracted -> transitionTo(DrowsinessState.WARNING_L1, AlertReason.LOOKING_AWAY)
            isFrequentYawning -> transitionTo(DrowsinessState.WARNING_L1, AlertReason.FREQUENT_YAWNING)
            else -> {
                val normalReason = if (effectiveSunglasses) AlertReason.SUNGLASSES_AUTO else AlertReason.NONE
                transitionTo(DrowsinessState.ATTENTIVE, normalReason)
            }
        }

        return buildEvaluation(now, 1f)
    }

    private fun updateAutoSunglasses(now: Long, frameLuma: Float, eyeToCheekRatio: Float) {
        if (frameLuma < config.autoSunglassesMinDayLuma) {
            // Gece/loş ortamda otomatik güneş gözlüğü tetikleme
            darkEyesSinceMs = null
            return
        }

        if (!autoSunglassesActive) {
            if (eyeToCheekRatio < config.autoSunglassesEnterRatio) {
                if (darkEyesSinceMs == null) darkEyesSinceMs = now
                if (now - (darkEyesSinceMs ?: now) >= config.autoSunglassesConfirmMs) {
                    autoSunglassesActive = true
                    clearEyesSinceMs = null
                }
            } else {
                darkEyesSinceMs = null
            }
        } else {
            if (eyeToCheekRatio > config.autoSunglassesExitRatio) {
                if (clearEyesSinceMs == null) clearEyesSinceMs = now
                if (now - (clearEyesSinceMs ?: now) >= config.autoSunglassesConfirmMs) {
                    autoSunglassesActive = false
                    darkEyesSinceMs = null
                }
            } else {
                clearEyesSinceMs = null
            }
        }
    }

    private fun transitionTo(nextState: DrowsinessState, reason: AlertReason) {
        if (nextState != currentState) {
            if (nextState == DrowsinessState.CRITICAL_ALARM) {
                criticalAlarmCount++
            } else if (nextState == DrowsinessState.WARNING_L1) {
                warningCount++
            }
        }
        currentState = nextState
        currentReason = reason
    }

    private fun computePerclosRatio(now: Long): Float {
        if (perclosSamples.size < 5) return 0f
        val spanMs = now - perclosSamples.first().timestampMs
        if (spanMs < config.perclosMinWindowMs) return 0f
        val closedCount = perclosSamples.count { it.isClosed }
        return closedCount.toFloat() / perclosSamples.size.toFloat()
    }

    private fun buildEvaluation(
        now: Long,
        calibrationProgress: Float = if (isCalibrated) 1f else 0f
    ): DrowsinessEvaluation {
        val perclosPercent = (computePerclosRatio(now) * 100f).toInt().coerceIn(0, 100)
        return DrowsinessEvaluation(
            state = currentState,
            reason = currentReason,
            perclosPercent = perclosPercent,
            calibrationProgress = calibrationProgress,
            calibratedEarBase = earBase,
            autoSunglassesActive = autoSunglassesActive,
            yawnCount = yawnCount,
            warningCount = warningCount,
            criticalAlarmCount = criticalAlarmCount
        )
    }
}
