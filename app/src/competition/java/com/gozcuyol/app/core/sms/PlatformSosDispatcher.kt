package com.gozcuyol.app.core.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

/**
 * Competition (Yarışma / APK) Build Flavor SOS Göndericisi:
 * İnternet olmadan, dokunuş gerektirmeden doğrudan SmsManager ile koordinatlı SMS yollar.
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

        val message = SosMessageFormatter.format(payload)

        if (payload.isSimulated) {
            return SosDispatchResult(
                success = true,
                summaryTr = "Simülasyon tamamlandı (gerçek SMS atılmadı). Mesaj hazır: $phone (${payload.recipientName})"
            )
        }

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasSmsPermission) {
            return SosDispatchResult(
                success = false,
                summaryTr = "SEND_SMS izni verilmemiş; offline SMS gönderilemedi."
            )
        }

        return try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(message)
            smsManager.sendMultipartTextMessage(phone, null, parts, null, null)
            SosDispatchResult(
                success = true,
                summaryTr = "İnternetsiz acil SMS gönderildi → $phone (${payload.recipientName})"
            )
        } catch (t: Throwable) {
            SosDispatchResult(
                success = false,
                summaryTr = "SMS gönderim hatası: ${t.message}"
            )
        }
    }
}
