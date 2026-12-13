package com.gozcuyol.app.domain.detector

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BreakAdvisorTest {

    @Test
    fun recommendsBreakAfterTwoHoursOrRepeatedFatigue() {
        val advisor = BreakAdvisor()

        assertFalse(advisor.evaluateBreakRecommendation(1200, 0, 1, 1).isRecommended)

        val twoHours = advisor.evaluateBreakRecommendation(7200, 0, 0, 0)
        assertTrue(twoHours.isRecommended)
        assertNotNull(twoHours.reasonTr)

        val criticalAlarms = advisor.evaluateBreakRecommendation(900, 2, 0, 0)
        assertTrue(criticalAlarms.isRecommended)

        val frequentYawns = advisor.evaluateBreakRecommendation(1800, 0, 0, 4)
        assertTrue(frequentYawns.isRecommended)
    }

    @Test
    fun detectsParkedStandbyOnlyWithValidGpsFor10Seconds() {
        val advisor = BreakAdvisor()

        // GPS yoksa park algılanmamalı (masaüstü demo güvenliği)
        assertFalse(advisor.updateVehicleMotion(0L, 0f, hasValidGps = false))
        assertFalse(advisor.updateVehicleMotion(15_000L, 0f, hasValidGps = false))

        // Gerçek GPS ile 10 sn hareketsizlik -> park bekleme modu aktif
        assertFalse(advisor.updateVehicleMotion(20_000L, 1.0f, hasValidGps = true))
        assertFalse(advisor.updateVehicleMotion(25_000L, 0.5f, hasValidGps = true))
        assertTrue(advisor.updateVehicleMotion(31_000L, 0.0f, hasValidGps = true))

        // Araç tekrar hareket edince anında normal moda dönmeli
        assertFalse(advisor.updateVehicleMotion(32_000L, 18.0f, hasValidGps = true))
    }
}
