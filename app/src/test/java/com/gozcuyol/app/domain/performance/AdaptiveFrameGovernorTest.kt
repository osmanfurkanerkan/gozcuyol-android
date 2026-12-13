package com.gozcuyol.app.domain.performance

import com.gozcuyol.app.domain.model.DrowsinessState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveFrameGovernorTest {

    @Test
    fun attentiveRunsAt10FpsAndCriticalBoostsTo24Fps() {
        val governor = AdaptiveFrameGovernor()
        assertEquals(10, governor.targetFpsFor(DrowsinessState.ATTENTIVE, ThermalLevel.NOMINAL, true))
        assertEquals(24, governor.targetFpsFor(DrowsinessState.CRITICAL_ALARM, ThermalLevel.NOMINAL, true))
        assertEquals(24, governor.targetFpsFor(DrowsinessState.WARNING_L1, ThermalLevel.NOMINAL, true))
    }

    @Test
    fun thermalStressThrottlesTargetFpsDown() {
        val governor = AdaptiveFrameGovernor()
        assertEquals(8, governor.targetFpsFor(DrowsinessState.ATTENTIVE, ThermalLevel.MODERATE, true))
        assertEquals(5, governor.targetFpsFor(DrowsinessState.ATTENTIVE, ThermalLevel.SEVERE, true))
        assertEquals(6, governor.targetFpsFor(DrowsinessState.CRITICAL_ALARM, ThermalLevel.CRITICAL, true))
    }

    @Test
    fun skipsIntermediateFramesToEnforce10FpsBudget() {
        val governor = AdaptiveFrameGovernor()
        assertTrue(governor.shouldProcessFrame(1000L, DrowsinessState.ATTENTIVE, ThermalLevel.NOMINAL, true))
        // 50 ms sonra (< 100 ms) atlanmalı
        assertFalse(governor.shouldProcessFrame(1050L, DrowsinessState.ATTENTIVE, ThermalLevel.NOMINAL, true))
        // 105 ms sonra işlenmeli
        assertTrue(governor.shouldProcessFrame(1105L, DrowsinessState.ATTENTIVE, ThermalLevel.NOMINAL, true))
    }

    @Test
    fun lowBatteryEcoModeReducesFpsFurtherToExtendBatteryLife() {
        val governor = AdaptiveFrameGovernor()
        assertEquals(6, governor.targetFpsFor(DrowsinessState.ATTENTIVE, ThermalLevel.NOMINAL, true, isLowBatteryEco = true))
        assertEquals(15, governor.targetFpsFor(DrowsinessState.CRITICAL_ALARM, ThermalLevel.NOMINAL, true, isLowBatteryEco = true))
    }
}
