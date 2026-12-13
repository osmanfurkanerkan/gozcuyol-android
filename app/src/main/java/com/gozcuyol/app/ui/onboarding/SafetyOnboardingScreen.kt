package com.gozcuyol.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.SafeGreen
import com.gozcuyol.app.ui.theme.TextPrimary
import com.gozcuyol.app.ui.theme.TextSecondary
import com.gozcuyol.app.ui.theme.WarningAmber

@Composable
fun SafetyOnboardingScreen(
    onAccept: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "GözcüYol'a Hoş Geldin",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary
            )
            Text(
                text = "Yola çıkmadan önce güvenlik ve gizlilik ilkelerimizi tek seferlik onaylayın.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            InfoCard(
                title = "1. Yardımcı Sürüş Sistemi (Yasal Uyarı)",
                body = "GözcüYol bir sürücü destek (ADAS) asistanıdır; sürücünün dikkat, dinlenme ve trafik kurallarına uyma sorumluluğunun yerini almaz. Yorgun hissettiğinizde mutlaka mola verin.",
                borderColor = WarningAmber
            )

            InfoCard(
                title = "2. %100 Cihaz İçi Gizlilik (KVKK)",
                body = "Ön kamera görüntüleri yalnızca telefonun RAM belleğinde anlık işlenir ve yok edilir. Hiçbir yüz görüntüsü veya biyometrik veri sunucuya gönderilmez.",
                borderColor = SafeGreen
            )

            InfoCard(
                title = "3. Güvenli Montaj & Arka Plan",
                body = "Telefonu görüş açınızı kapatmayacak bir ön cam/konsol tutucusuna sabitleyin. Sürüş sırasında Google Maps veya Spotify'a geçerseniz GözcüYol Mini Mod (PiP) ile köşede çalışmaya devam eder.",
                borderColor = SafeGreen
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onAccept,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SafeGreen,
                contentColor = AmoledBlack
            )
        ) {
            Text(
                text = "Okudum, Anladım — Kokpite Geç",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    body: String,
    borderColor: androidx.compose.ui.graphics.Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CockpitCard),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = borderColor
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SafetyOnboardingPreview() {
    GozcuYolTheme {
        SafetyOnboardingScreen(onAccept = {})
    }
}
