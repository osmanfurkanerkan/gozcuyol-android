package com.gozcuyol.app.core.sensor

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.gozcuyol.app.domain.performance.ThermalLevel

data class ThermalSnapshot(
    val level: ThermalLevel,
    val batteryTempC: Float,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val isLowBatteryEco: Boolean
)

/**
 * Cihaz termal durumunu (PowerManager + pil °C), pil yüzdesini ve şarj durumunu okur.
 * Şarjda değilken pil <= %20 olduğunda otomatik Eko Koruma bayrağını üretir.
 */
class ThermalMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager

    fun readSnapshot(): ThermalSnapshot {
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempC = rawTemp / 10f

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val osThermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE,
                PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.NOMINAL
                PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
                PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
                else -> ThermalLevel.CRITICAL
            }
        } else {
            ThermalLevel.NOMINAL
        }

        val tempThermal = when {
            tempC >= 48f -> ThermalLevel.CRITICAL
            tempC >= 45f -> ThermalLevel.SEVERE
            tempC >= 42f -> ThermalLevel.MODERATE
            else -> ThermalLevel.NOMINAL
        }

        val effectiveLevel = if (tempThermal.ordinal > osThermal.ordinal) tempThermal else osThermal
        return ThermalSnapshot(
            level = effectiveLevel,
            batteryTempC = tempC,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            isLowBatteryEco = !isCharging && batteryPct <= 20
        )
    }
}
