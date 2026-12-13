package com.gozcuyol.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DrivingPreferences(
    val adaptiveFpsEnabled: Boolean = true,
    val nightRedGlowEnabled: Boolean = true,
    val sunglassesModeEnabled: Boolean = false,
    val blackboxEnabled: Boolean = false,
    val autoDimDrivingEnabled: Boolean = true,
    val safetyDisclaimerAccepted: Boolean = false
)

class DrivingPreferencesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(read())
    val preferences: StateFlow<DrivingPreferences> = _preferences.asStateFlow()

    fun update(transform: (DrivingPreferences) -> DrivingPreferences) {
        val next = transform(_preferences.value)
        prefs.edit()
            .putBoolean(KEY_ADAPTIVE_FPS, next.adaptiveFpsEnabled)
            .putBoolean(KEY_NIGHT_GLOW, next.nightRedGlowEnabled)
            .putBoolean(KEY_SUNGLASSES, next.sunglassesModeEnabled)
            .putBoolean(KEY_BLACKBOX, next.blackboxEnabled)
            .putBoolean(KEY_AUTO_DIM, next.autoDimDrivingEnabled)
            .putBoolean(KEY_DISCLAIMER, next.safetyDisclaimerAccepted)
            .apply()
        _preferences.value = next
    }

    private fun read(): DrivingPreferences {
        return DrivingPreferences(
            adaptiveFpsEnabled = prefs.getBoolean(KEY_ADAPTIVE_FPS, true),
            nightRedGlowEnabled = prefs.getBoolean(KEY_NIGHT_GLOW, true),
            sunglassesModeEnabled = prefs.getBoolean(KEY_SUNGLASSES, false),
            blackboxEnabled = prefs.getBoolean(KEY_BLACKBOX, false),
            autoDimDrivingEnabled = prefs.getBoolean(KEY_AUTO_DIM, true),
            safetyDisclaimerAccepted = prefs.getBoolean(KEY_DISCLAIMER, false)
        )
    }

    companion object {
        private const val PREFS_NAME = "gozcuyol_driving_prefs"
        private const val KEY_ADAPTIVE_FPS = "adaptive_fps"
        private const val KEY_NIGHT_GLOW = "night_red_glow"
        private const val KEY_SUNGLASSES = "sunglasses_mode"
        private const val KEY_BLACKBOX = "blackbox_enabled"
        private const val KEY_AUTO_DIM = "auto_dim_driving"
        private const val KEY_DISCLAIMER = "safety_disclaimer_accepted"
    }
}
