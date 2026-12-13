package com.gozcuyol.app.domain.performance

import com.gozcuyol.app.domain.model.DrowsinessState

enum class ThermalLevel(val labelTr: String) {
    NOMINAL("Normal"),
    MODERATE("Ilık (FPS Kısıldı)"),
    SEVERE("Sıcak (Güvenli Mod)"),
    CRITICAL("Aşırı Sıcak")
}

/**
 * Pil ve ısınma (thermal throttling) koruması için Adaptif FPS yöneticisi.
 * Sürücü dikkatliyken 10 FPS'te çalışır (~%55 daha az CPU/GPU yükü),
 * yorgunluk veya kalibrasyon anında 24 FPS'e yükselir; cihaz ısınırsa otomatik kısar.
 */
class AdaptiveFrameGovernor {

    @Volatile
    private var lastProcessedMs: Long = 0L

    fun reset() {
        lastProcessedMs = 0L
    }

    fun targetFpsFor(
        state: DrowsinessState,
        thermal: ThermalLevel,
        adaptiveEnabled: Boolean,
        isLowBatteryEco: Boolean = false
    ): Int {
        if (!adaptiveEnabled) {
            val base = when (thermal) {
                ThermalLevel.NOMINAL -> 24
                ThermalLevel.MODERATE -> 15
                ThermalLevel.SEVERE -> 10
                ThermalLevel.CRITICAL -> 6
            }
            return if (isLowBatteryEco) base.coerceAtMost(12) else base
        }

        val baseFps = when (state) {
            DrowsinessState.CRITICAL_ALARM,
            DrowsinessState.WARNING_L1,
            DrowsinessState.CALIBRATING -> if (isLowBatteryEco) 15 else 24
            DrowsinessState.ATTENTIVE -> if (isLowBatteryEco) 6 else 10
            DrowsinessState.NO_FACE_LOW_LIGHT -> 6
            DrowsinessState.PARKED_STANDBY -> 4
            DrowsinessState.ON_BREAK -> 1
        }

        return when (thermal) {
            ThermalLevel.NOMINAL -> baseFps
            ThermalLevel.MODERATE -> baseFps.coerceAtMost(15).let { if (state == DrowsinessState.ATTENTIVE) minOf(it, 8) else it }
            ThermalLevel.SEVERE -> baseFps.coerceAtMost(10).let { if (state == DrowsinessState.ATTENTIVE) 5 else it }
            ThermalLevel.CRITICAL -> baseFps.coerceAtMost(6)
        }
    }

    fun shouldProcessFrame(
        nowMs: Long,
        state: DrowsinessState,
        thermal: ThermalLevel,
        adaptiveEnabled: Boolean,
        isLowBatteryEco: Boolean = false
    ): Boolean {
        val targetFps = targetFpsFor(state, thermal, adaptiveEnabled, isLowBatteryEco).coerceAtLeast(1)
        val minIntervalMs = 1000L / targetFps
        if (lastProcessedMs == 0L || nowMs - lastProcessedMs >= minIntervalMs) {
            lastProcessedMs = nowMs
            return true
        }
        return false
    }
}
