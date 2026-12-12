package com.gozcuyol.app.domain.scoring

import org.junit.Assert.assertEquals
import org.junit.Test

class DriverScoreCalculatorTest {

    @Test
    fun perfectDriveReturns100() {
        val score = DriverScoreCalculator.calculate(
            criticalAlarmCount = 0,
            warningCount = 0,
            yawnCount = 0
        )
        assertEquals(100, score)
    }

    @Test
    fun warningsAndAlarmsReduceScoreProportionally() {
        val score = DriverScoreCalculator.calculate(
            criticalAlarmCount = 1,
            warningCount = 2,
            yawnCount = 3
        )
        // 100 - (20 + 14 + 9) = 57
        assertEquals(57, score)
    }

    @Test
    fun excessivePenaltiesClampAtZero() {
        val score = DriverScoreCalculator.calculate(
            criticalAlarmCount = 10,
            warningCount = 5,
            yawnCount = 5
        )
        assertEquals(0, score)
    }
}
