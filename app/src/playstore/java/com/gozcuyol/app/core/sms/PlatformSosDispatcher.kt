package com.gozcuyol.app.core.sms

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Play Store Build Flavor SOS Göndericisi:
 * Google Play SEND_SMS kısıtına tam uyumludur; hazır acil mesajla SMS uygulamasını açar.
 */
class PlatformSosDispatcher : SosDispatcher {

    override fun dispatch(context: Context, payload: SosPayload): SosDispatchResult {
        val phone = payload.recipientPhone.trim()
        if (phone.isEmpty()) {
            return SosDispatchResult(
                success = false,
                summaryTr = "Acil kişi numarası kayıtlı değil. Ayarlar'dan numara ekleyin."
            )
        }

        if (payload.isSimulated) {
            return SosDispatchResult(
                success = true,
                summaryTr = "Play Store simülasyonu tamamlandı. Hedef: $phone (${payload.recipientName})"
            )
        }

        val message = SosMessageFormatter.format(payload)
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$phone")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            SosDispatchResult(
                success = true,
                summaryTr = "Hazır acil durum SMS ekranı açıldı → $phone"
            )
        } catch (t: Throwable) {
            SosDispatchResult(
                success = false,
                summaryTr = "SMS uygulaması açılamadı: ${t.message}"
            )
        }
    }
}
