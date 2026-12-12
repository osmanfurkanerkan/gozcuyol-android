package com.gozcuyol.app.domain.detector

import com.gozcuyol.app.domain.model.CrashStatus
import com.gozcuyol.app.domain.model.MotionSample
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CrashDetectorTest {

    private lateinit var detector: CrashDetector

    @Before
    fun setUp() {
        detector = CrashDetector()
    }

    @Test
    fun phoneDropWhileStationaryIsIgnored() {
        // Yürürken / dururken 4.6G telefon düşmesi -> kaza olmamalı
        detector.processSample(MotionSample(timestampMs = 0L, gForce = 1.0f, angularSpeedRadPerSec = 0.2f, speedKmh = 2f, hasValidGps = true))
        val drop = detector.processSample(MotionSample(timestampMs = 500L, gForce = 4.6f, angularSpeedRadPerSec = 5.0f, speedKmh = 1f, hasValidGps = true))
        val after = detector.processSample(MotionSample(timestampMs = 3000L, gForce = 1.0f, angularSpeedRadPerSec = 0.0f, speedKmh = 0f, hasValidGps = true))

        assertEquals(CrashStatus.NORMAL, drop.status)
        assertEquals(CrashStatus.NORMAL, after.status)
    }

    @Test
    fun potholeAtHighwaySpeedWithoutDecelerationIsDismissed() {
        // 55 km/sa giderken sert çukura girildi (4.2G), ama araç 52 km/sa ile devam ediyor -> kasis/çukur elenir!
        detector.processSample(MotionSample(timestampMs = 0L, gForce = 1.0f, angularSpeedRadPerSec = 0.1f, speedKmh = 55f, hasValidGps = true))
        val impact = detector.processSample(MotionSample(timestampMs = 1000L, gForce = 4.2f, angularSpeedRadPerSec = 2.6f, speedKmh = 54f, hasValidGps = true))
        assertEquals(CrashStatus.IMPACT_EVALUATING, impact.status)

        val continuing = detector.processSample(MotionSample(timestampMs = 3600L, gForce = 1.05f, angularSpeedRadPerSec = 0.2f, speedKmh = 52f, hasValidGps = true))
        assertEquals(CrashStatus.NORMAL, continuing.status)
    }

    @Test
    fun realCollisionWithSpeedDropConfirmsCrash() {
        detector.processSample(MotionSample(timestampMs = 0L, gForce = 1.0f, angularSpeedRadPerSec = 0.1f, speedKmh = 75f, hasValidGps = true))
        val impact = detector.processSample(MotionSample(timestampMs = 1000L, gForce = 4.9f, angularSpeedRadPerSec = 3.2f, speedKmh = 60f, hasValidGps = true))
        assertEquals(CrashStatus.IMPACT_EVALUATING, impact.status)

        val stopped = detector.processSample(MotionSample(timestampMs = 1800L, gForce = 1.0f, angularSpeedRadPerSec = 0.1f, speedKmh = 4f, hasValidGps = true))
        assertEquals(CrashStatus.CRASH_CONFIRMED, stopped.status)
    }

    @Test
    fun tunnelCollisionWithoutGpsConfirmsAfterStillness() {
        // Tünelde GPS yok: 6.8G + 4.2 rad/s darbe ardından 1.6 sn hareketsizlik -> CRASH_CONFIRMED
        val impact = detector.processSample(MotionSample(timestampMs = 1000L, gForce = 6.8f, angularSpeedRadPerSec = 4.2f, speedKmh = null, hasValidGps = false))
        assertEquals(CrashStatus.IMPACT_EVALUATING, impact.status)

        detector.processSample(MotionSample(timestampMs = 1400L, gForce = 1.02f, angularSpeedRadPerSec = 0.1f, speedKmh = null, hasValidGps = false))
        val confirmed = detector.processSample(MotionSample(timestampMs = 3000L, gForce = 0.98f, angularSpeedRadPerSec = 0.05f, speedKmh = null, hasValidGps = false))
        assertEquals(CrashStatus.CRASH_CONFIRMED, confirmed.status)
    }

    @Test
    fun severeRearEndImpactWhileStoppedConfirmsCrash() {
        detector.processSample(MotionSample(timestampMs = 0L, gForce = 1.0f, angularSpeedRadPerSec = 0.0f, speedKmh = 0f, hasValidGps = true))
        val impact = detector.processSample(MotionSample(timestampMs = 500L, gForce = 8.4f, angularSpeedRadPerSec = 3.0f, speedKmh = 0f, hasValidGps = true))
        assertEquals(CrashStatus.IMPACT_EVALUATING, impact.status)

        val confirmed = detector.processSample(MotionSample(timestampMs = 1600L, gForce = 1.0f, angularSpeedRadPerSec = 0.1f, speedKmh = 0f, hasValidGps = true))
        assertEquals(CrashStatus.CRASH_CONFIRMED, confirmed.status)
    }
}
