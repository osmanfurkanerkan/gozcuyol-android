package com.gozcuyol.app.core.sms

import android.content.Context
import java.util.Locale

data class SosPayload(
    val recipientName: String,
    val recipientPhone: String,
    val peakGForce: Float,
    val latitude: Double?,
    val longitude: Double?,
    val reasonTr: String,
    val isSimulated: Boolean
)

data class SosDispatchResult(
    val success: Boolean,
    val summaryTr: String
)

interface SosDispatcher {
    fun dispatch(context: Context, payload: SosPayload): SosDispatchResult
}

object SosMessageFormatter {
    fun format(payload: SosPayload): String {
        val prefix = if (payload.isSimulated) "[TEST / DEMO] " else "[ACİL KAZA ALARMI] "
        val locationText = if (payload.latitude != null && payload.longitude != null) {
            String.format(
                Locale.US,
                "Konum: https://maps.google.com/?q=%.6f,%.6f",
                payload.latitude,
                payload.longitude
            )
        } else {
            "Konum: GPS sinyali alınamadı"
        }
        return "${prefix}GözcüYol olası kaza tespit etti (${String.format(Locale.US, "%.1f", payload.peakGForce)}G). " +
            "Sebep: ${payload.reasonTr}. $locationText"
    }
}
