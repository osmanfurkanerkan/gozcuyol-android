package com.gozcuyol.app.ui.cockpit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gozcuyol.app.domain.model.CockpitTelemetry
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.CriticalRed
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.SafeGreen
import com.gozcuyol.app.ui.theme.TextPrimary
import com.gozcuyol.app.ui.theme.TextSecondary
import com.gozcuyol.app.ui.theme.WarningAmber

@Composable
fun CockpitScreen(
    telemetry: CockpitTelemetry,
    onToggleMonitoring: () -> Unit,
    onToggleEngineerOverlay: () -> Unit
) {
    val statusColor = when (telemetry.state) {
        DrowsinessState.ATTENTIVE -> SafeGreen
        DrowsinessState.WARNING_L1, DrowsinessState.CALIBRATING, DrowsinessState.NO_FACE_LOW_LIGHT -> WarningAmber
        DrowsinessState.CRITICAL_ALARM -> CriticalRed
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "GözcüYol Kokpit",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Faz 0 İskelet • On-Device Edge AI",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                FilterChip(
                    selected = telemetry.isEngineerOverlayEnabled,
                    onClick = onToggleEngineerOverlay,
                    label = {
                        Text(
                            if (telemetry.isEngineerOverlayEnabled) "Demo Overlay" else "Sürüş Modu"
                        )
                    }
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CockpitCard),
                border = BorderStroke(1.5.dp, statusColor)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "DURUM",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = telemetry.state.labelTr,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                }
            }

            if (telemetry.isEngineerOverlayEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CockpitCard)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .background(AmoledBlack, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "CameraX + MediaPipe 478-Landmark\n(Faz 1'de buraya canlı akış bağlanacak)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile(label = "EAR", value = String.format("%.2f", telemetry.earValue))
                            MetricTile(label = "PERCLOS", value = "%${telemetry.perclosPercent}")
                            MetricTile(label = "Pitch", value = "${telemetry.headPitchDeg}°")
                            MetricTile(label = "Gecikme", value = "${telemetry.inferenceMs} ms")
                        }
                    }
                }
            }
        }

        Button(
            onClick = onToggleMonitoring,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (telemetry.isMonitoringActive) CriticalRed else SafeGreen,
                contentColor = AmoledBlack
            )
        ) {
            Text(
                text = if (telemetry.isMonitoringActive) "Sürüş Takibini Durdur" else "Sürüş Takibini Başlat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = AmoledBlack
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun CockpitRoute() {
    var telemetry by remember { mutableStateOf(CockpitTelemetry()) }

    CockpitScreen(
        telemetry = telemetry,
        onToggleMonitoring = {
            telemetry = telemetry.copy(
                isMonitoringActive = !telemetry.isMonitoringActive,
                state = if (!telemetry.isMonitoringActive) DrowsinessState.CALIBRATING else DrowsinessState.ATTENTIVE
            )
        },
        onToggleEngineerOverlay = {
            telemetry = telemetry.copy(isEngineerOverlayEnabled = !telemetry.isEngineerOverlayEnabled)
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "Kokpit - Demo Overlay")
@Composable
private fun CockpitPreviewDemo() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(isEngineerOverlayEnabled = true),
            onToggleMonitoring = {},
            onToggleEngineerOverlay = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "Kokpit - Kritik Alarm")
@Composable
private fun CockpitPreviewCritical() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(
                state = DrowsinessState.CRITICAL_ALARM,
                earValue = 0.11f,
                perclosPercent = 48,
                headPitchDeg = -18.5f,
                isMonitoringActive = true,
                isEngineerOverlayEnabled = true
            ),
            onToggleMonitoring = {},
            onToggleEngineerOverlay = {}
        )
    }
}
