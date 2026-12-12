package com.gozcuyol.app.core.sms

import org.junit.Assert.assertTrue
import org.junit.Test

class SosMessageFormatterTest {

    @Test
    fun formatsRealCrashMessageWithGoogleMapsLink() {
        val msg = SosMessageFormatter.format(
            SosPayload(
                recipientName = "Anne",
                recipientPhone = "+905551234567",
                peakGForce = 5.4f,
                latitude = 41.0082,
                longitude = 28.9784,
                reasonTr = "Çarpışma (5.4G)",
                isSimulated = false
            )
        )
        assertTrue(msg.contains("[ACİL KAZA ALARMI]"))
        assertTrue(msg.contains("https://maps.google.com/?q=41.008200,28.978400"))
        assertTrue(msg.contains("5.4G"))
    }

    @Test
    fun formatsSimulatedCrashWithoutGpsGracefully() {
        val msg = SosMessageFormatter.format(
            SosPayload(
                recipientName = "Test",
                recipientPhone = "+905551234567",
                peakGForce = 6.2f,
                latitude = null,
                longitude = null,
                reasonTr = "Tünel darbe",
                isSimulated = true
            )
        )
        assertTrue(msg.contains("[TEST / DEMO]"))
        assertTrue(msg.contains("GPS sinyali alınamadı"))
    }
}
