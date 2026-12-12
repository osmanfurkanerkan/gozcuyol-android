package com.gozcuyol.app.ui.sos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gozcuyol.app.data.local.EmergencyContact
import com.gozcuyol.app.domain.model.ActiveCrashAlert
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.CriticalRed
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.NightRedGlow
import com.gozcuyol.app.ui.theme.SafeGreen
import com.gozcuyol.app.ui.theme.TextPrimary
import com.gozcuyol.app.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun SosCountdownOverlay(
    alert: ActiveCrashAlert,
    contact: EmergencyContact,
    onCancelCrash: () -> Unit,
    onSendNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NightRedGlow)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (alert.isSimulated) "KAZA SİMÜLASYONU" else "OLASI KAZA ALGILANDI!",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = alert.reasonTr,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!alert.isDispatched) {
                Text(
                    text = "${alert.secondsRemaining}",
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Black,
                    color = TextPrimary
                )
                Text(
                    text = "saniye içinde acil durum bildirimi gönderilecek",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            } else {
                Text(
                    text = "SOS İLETİLDİ",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CockpitCard),
                border = BorderStroke(1.dp, CriticalRed)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tepe Darbe: ${String.format(Locale.US, "%.1f", alert.peakGForce)}G",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CriticalRed
                    )
                    Text(
                        text = if (alert.latitude != null && alert.longitude != null) {
                            String.format(
                                Locale.US,
                                "GPS: %.5f, %.5f",
                                alert.latitude,
                                alert.longitude
                            )
                        } else {
                            "GPS: Sinyal bekleniyor / kapalı alan"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = if (contact.phone.isNotBlank()) {
                            "Acil Kişi: ${contact.name.ifBlank { "Kayıtlı Yakın" }} (${contact.phone})"
                        } else {
                            "Acil Kişi: Kayıtlı değil (Ayarlar'dan ekleyin)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    if (alert.dispatchStatusMessage != null) {
                        Text(
                            text = alert.dispatchStatusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SafeGreen
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCancelCrash,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SafeGreen,
                    contentColor = AmoledBlack
                )
            ) {
                Text(
                    text = if (alert.isDispatched) "KOKPİTE DÖN" else "İYİYİM — İPTAL ET",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (!alert.isDispatched) {
                OutlinedButton(
                    onClick = onSendNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, TextPrimary)
                ) {
                    Text(
                        text = "Beklemeden Şimdi Gönder",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SosCountdownPreview() {
    GozcuYolTheme {
        SosCountdownOverlay(
            alert = ActiveCrashAlert(
                timestampMs = 0L,
                peakGForce = 5.4f,
                latitude = 41.0082,
                longitude = 28.9784,
                reasonTr = "Çarpışma (5.4G) ve ani hız düşüşü (78→0 km/sa)",
                secondsRemaining = 12,
                isSimulated = true
            ),
            contact = EmergencyContact(name = "Acil Yakınım", phone = "+905551234567"),
            onCancelCrash = {},
            onSendNow = {}
        )
    }
}
