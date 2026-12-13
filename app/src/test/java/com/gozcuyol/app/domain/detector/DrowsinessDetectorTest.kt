package com.gozcuyol.app.domain.detector

import com.gozcuyol.app.domain.model.AlertReason
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.domain.model.FaceFrameMetrics
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DrowsinessDetectorTest {

    private lateinit var detector: DrowsinessDetector

    @Before
    fun setUp() {
        detector = DrowsinessDetector()
        calibrateOpenEyes(detector)
    }

    private fun calibrateOpenEyes(target: DrowsinessDetector) {
        for (t in 0L..3200L step 200L) {
            target.processFrame(
                FaceFrameMetrics(
                    timestampMs = t,
                    faceDetected = true,
                    ear = 0.32f,
                    eyeBlinkScore = 0.08f,
                    headPitchDeg = 0f
                )
            )
        }
    }

    @Test
    fun normalBlinkDoesNotTriggerAlarm() {
        // 300 ms normal göz kırpma
        val midBlink = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4000L, faceDetected = true, ear = 0.12f, eyeBlinkScore = 0.80f)
        )
        val endBlink = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4300L, faceDetected = true, ear = 0.12f, eyeBlinkScore = 0.80f)
        )
        val openAgain = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4400L, faceDetected = true, ear = 0.32f, eyeBlinkScore = 0.05f)
        )

        assertEquals(DrowsinessState.ATTENTIVE, midBlink.state)
        assertEquals(DrowsinessState.ATTENTIVE, endBlink.state)
        assertEquals(DrowsinessState.ATTENTIVE, openAgain.state)
        assertEquals(0, openAgain.criticalAlarmCount)
    }

    @Test
    fun microSleepOver1500msTriggersCriticalAlarmAndRecoversAfter1sOpen() {
        var last = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4000L, faceDetected = true, ear = 0.10f, eyeBlinkScore = 0.85f)
        )
        for (t in 4200L..5600L step 200L) {
            last = detector.processFrame(
                FaceFrameMetrics(timestampMs = t, faceDetected = true, ear = 0.10f, eyeBlinkScore = 0.85f)
            )
        }

        assertEquals(DrowsinessState.CRITICAL_ALARM, last.state)
        assertEquals(AlertReason.MICRO_SLEEP, last.reason)
        assertEquals(1, last.criticalAlarmCount)

        // 1 saniye kesintisiz göz açma ile toparlanma
        var recovered = detector.processFrame(
            FaceFrameMetrics(timestampMs = 6000L, faceDetected = true, ear = 0.32f, eyeBlinkScore = 0.05f)
        )
        assertEquals(DrowsinessState.CRITICAL_ALARM, recovered.state)

        recovered = detector.processFrame(
            FaceFrameMetrics(timestampMs = 7100L, faceDetected = true, ear = 0.32f, eyeBlinkScore = 0.05f)
        )
        assertEquals(DrowsinessState.ATTENTIVE, recovered.state)
    }

    @Test
    fun smilingDoesNotTriggerFalsePositiveMicroSleep() {
        var last = detector.processFrame(
            FaceFrameMetrics(
                timestampMs = 4000L,
                faceDetected = true,
                ear = 0.21f,
                eyeBlinkScore = 0.60f,
                smileScore = 0.85f
            )
        )
        for (t in 4200L..6000L step 200L) {
            last = detector.processFrame(
                FaceFrameMetrics(
                    timestampMs = t,
                    faceDetected = true,
                    ear = 0.21f,
                    eyeBlinkScore = 0.60f,
                    smileScore = 0.85f
                )
            )
        }

        assertEquals(DrowsinessState.ATTENTIVE, last.state)
        assertEquals(0, last.criticalAlarmCount)
    }

    @Test
    fun sustainedHeadDropTriggersCriticalAlarm() {
        var last = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4000L, faceDetected = true, ear = 0.30f, headPitchDeg = -22f)
        )
        for (t in 4200L..5400L step 200L) {
            last = detector.processFrame(
                FaceFrameMetrics(timestampMs = t, faceDetected = true, ear = 0.30f, headPitchDeg = -22f)
            )
        }

        assertEquals(DrowsinessState.CRITICAL_ALARM, last.state)
        assertEquals(AlertReason.HEAD_DROP, last.reason)
    }

    @Test
    fun threeYawnsWithinThreeMinutesTriggerWarning() {
        var now = 4000L
        var eval = detector.processFrame(FaceFrameMetrics(timestampMs = now, faceDetected = true, ear = 0.31f))
        repeat(3) {
            // Her esneme 1.3 sn sürer
            eval = detector.processFrame(FaceFrameMetrics(timestampMs = now, faceDetected = true, ear = 0.31f, jawOpenScore = 0.70f))
            now += 1300L
            eval = detector.processFrame(FaceFrameMetrics(timestampMs = now, faceDetected = true, ear = 0.31f, jawOpenScore = 0.70f))
            now += 500L
            eval = detector.processFrame(FaceFrameMetrics(timestampMs = now, faceDetected = true, ear = 0.31f, jawOpenScore = 0.05f))
            now += 2000L
        }

        assertEquals(3, eval.yawnCount)
        assertEquals(DrowsinessState.WARNING_L1, eval.state)
        assertEquals(AlertReason.FREQUENT_YAWNING, eval.reason)
    }

    @Test
    fun quickMirrorGlanceIgnoredButSustainedLookingAwayWarns() {
        // 1.5 sn ayna kontrolü -> uyarı olmamalı
        detector.processFrame(FaceFrameMetrics(timestampMs = 4000L, faceDetected = true, ear = 0.31f, headYawDeg = 35f))
        val glance = detector.processFrame(FaceFrameMetrics(timestampMs = 5500L, faceDetected = true, ear = 0.31f, headYawDeg = 35f))
        assertEquals(DrowsinessState.ATTENTIVE, glance.state)

        // 2.6 sn yoldan göz ayırma -> WARNING_L1
        val distracted = detector.processFrame(FaceFrameMetrics(timestampMs = 6600L, faceDetected = true, ear = 0.31f, headYawDeg = 35f))
        assertEquals(DrowsinessState.WARNING_L1, distracted.state)
        assertEquals(AlertReason.LOOKING_AWAY, distracted.reason)
    }

    @Test
    fun lowLightFor3SecondsTriggersLowLightState() {
        detector.processFrame(FaceFrameMetrics(timestampMs = 4000L, faceDetected = false, frameLuma = 12f))
        val result = detector.processFrame(FaceFrameMetrics(timestampMs = 7200L, faceDetected = false, frameLuma = 12f))

        assertEquals(DrowsinessState.NO_FACE_LOW_LIGHT, result.state)
        assertEquals(AlertReason.NO_FACE_OR_LOW_LIGHT, result.reason)
    }

    @Test
    fun sunglassesModeIgnoresEyeClosureAndUsesSensitiveHeadDrop() {
        // Güneş gözlüğü modunda göz kapalı görünse bile yanlış alarm çalmamalı
        var last = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4000L, faceDetected = true, ear = 0.08f, eyeBlinkScore = 0.90f, headPitchDeg = 0f),
            sunglassesMode = true
        )
        for (t in 4200L..6000L step 200L) {
            last = detector.processFrame(
                FaceFrameMetrics(timestampMs = t, faceDetected = true, ear = 0.08f, eyeBlinkScore = 0.90f, headPitchDeg = 0f),
                sunglassesMode = true
            )
        }
        assertEquals(DrowsinessState.ATTENTIVE, last.state)

        // Ancak 15 derece baş düşmesi 1 saniye sürerse hassas eşik (14° / 900ms) alarmı tetiklemeli
        var headDrop = detector.processFrame(
            FaceFrameMetrics(timestampMs = 7000L, faceDetected = true, ear = 0.08f, headPitchDeg = -15.5f),
            sunglassesMode = true
        )
        headDrop = detector.processFrame(
            FaceFrameMetrics(timestampMs = 8000L, faceDetected = true, ear = 0.08f, headPitchDeg = -15.5f),
            sunglassesMode = true
        )
        assertEquals(DrowsinessState.CRITICAL_ALARM, headDrop.state)
        assertEquals(AlertReason.HEAD_DROP, headDrop.reason)
    }

    @Test
    fun autoDetectsDarkSunglassesFromEyeToCheekLumaRatio() {
        // Gündüz aydınlıkta göz bölgesi yanağa göre çok karanlıksa (ratio=0.35) 2 sn içinde otomatik aktif olur
        var eval = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4000L, faceDetected = true, ear = 0.12f, eyeBlinkScore = 0.85f, frameLuma = 140f, eyeToCheekLumaRatio = 0.35f)
        )
        for (t in 4200L..6400L step 200L) {
            eval = detector.processFrame(
                FaceFrameMetrics(timestampMs = t, faceDetected = true, ear = 0.12f, eyeBlinkScore = 0.85f, frameLuma = 140f, eyeToCheekLumaRatio = 0.35f)
            )
        }
        assertEquals(true, eval.autoSunglassesActive)

        // Gözlük çıkarılınca (ratio=0.88) 2 sn içinde normale döner
        for (t in 6600L..9000L step 200L) {
            eval = detector.processFrame(
                FaceFrameMetrics(timestampMs = t, faceDetected = true, ear = 0.31f, eyeBlinkScore = 0.08f, frameLuma = 140f, eyeToCheekLumaRatio = 0.88f)
            )
        }
        assertEquals(false, eval.autoSunglassesActive)
    }

    @Test
    fun opticalGlassesSingleFrameGlareSpikeIsDampened() {
        // Göz kırpma skoru düşükken tek karede cam parlamasıyla EAR aniden düşerse alarm vermemeli
        val glare = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4000L, faceDetected = true, ear = 0.09f, eyeBlinkScore = 0.10f)
        )
        val next = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4200L, faceDetected = true, ear = 0.31f, eyeBlinkScore = 0.08f)
        )
        assertEquals(DrowsinessState.ATTENTIVE, glare.state)
        assertEquals(DrowsinessState.ATTENTIVE, next.state)
    }

    @Test
    fun parkedVehicleSuppressesFalseAlarms() {
        val parked = detector.processFrame(
            FaceFrameMetrics(timestampMs = 4000L, faceDetected = false, frameLuma = 10f),
            isVehicleParked = true
        )
        assertEquals(DrowsinessState.PARKED_STANDBY, parked.state)
        assertEquals(AlertReason.PARKED_STANDBY, parked.reason)
    }
}
