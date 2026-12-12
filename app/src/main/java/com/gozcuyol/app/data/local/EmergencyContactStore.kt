package com.gozcuyol.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EmergencyContact(
    val name: String = "",
    val phone: String = "",
    val autoSosEnabled: Boolean = true
)

class EmergencyContactStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _contact = MutableStateFlow(read())
    val contact: StateFlow<EmergencyContact> = _contact.asStateFlow()

    fun save(name: String, phone: String, autoSosEnabled: Boolean) {
        val cleaned = EmergencyContact(
            name = name.trim(),
            phone = phone.trim(),
            autoSosEnabled = autoSosEnabled
        )
        prefs.edit()
            .putString(KEY_NAME, cleaned.name)
            .putString(KEY_PHONE, cleaned.phone)
            .putBoolean(KEY_AUTO_SOS, cleaned.autoSosEnabled)
            .apply()
        _contact.value = cleaned
    }

    private fun read(): EmergencyContact {
        return EmergencyContact(
            name = prefs.getString(KEY_NAME, "") ?: "",
            phone = prefs.getString(KEY_PHONE, "") ?: "",
            autoSosEnabled = prefs.getBoolean(KEY_AUTO_SOS, true)
        )
    }

    companion object {
        private const val PREFS_NAME = "gozcuyol_ice_prefs"
        private const val KEY_NAME = "ice_name"
        private const val KEY_PHONE = "ice_phone"
        private const val KEY_AUTO_SOS = "ice_auto_sos"
    }
}
