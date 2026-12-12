package com.gozcuyol.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gozcuyol.app.data.local.DriveSessionEntity
import com.gozcuyol.app.data.local.GozcuYolDatabase
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.CriticalRed
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.SafeGreen
import com.gozcuyol.app.ui.theme.TextPrimary
import com.gozcuyol.app.ui.theme.TextSecondary
import com.gozcuyol.app.ui.theme.WarningAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val dao = remember { GozcuYolDatabase.getInstance(context).driveSessionDao() }
    val sessions by dao.observeAllSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    HistoryContent(
        sessions = sessions,
        onClearHistory = {
            scope.launch(Dispatchers.IO) { dao.deleteAll() }
        }
    )
}

@Composable
fun HistoryContent(
    sessions: List<DriveSessionEntity>,
    onClearHistory: () -> Unit
) {
    val avgScore = if (sessions.isEmpty()) 100 else sessions.map { it.safetyScore }.average().toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Sürüş Raporları",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Room DB • ${sessions.size} kayıtlı yolculuk",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            if (sessions.isNotEmpty()) {
                OutlinedButton(onClick = onClearHistory) {
                    Text("Temizle", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CockpitCard)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Ortalama Güvenlik Skoru",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = if (sessions.isEmpty()) "Henüz sürüş kaydı yok" else "${sessions.size} sürüş ortalaması",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "$avgScore/100",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = scoreColor(avgScore)
                )
            }
        }

        if (sessions.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CockpitCard)
            ) {
                Text(
                    text = "Kokpit'ten sürüş başlatıp durdurduğunda (veya Uyku/Kaza simülasyonu yaptığında) gerçek raporun otomatik olarak buraya kaydedilecek.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    SessionCard(session)
                }
            }
        }
    }
}

@Composable
private fun SessionCard(session: DriveSessionEntity) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM HH:mm", Locale("tr", "TR")) }
    val dateLabel = dateFormatter.format(Date(session.startedAtEpochMs))
    val durationLabel = if (session.durationSeconds >= 60) {
        "${session.durationSeconds / 60} dk ${session.durationSeconds % 60} sn"
    } else {
        "${session.durationSeconds} sn"
    }
    val tint = scoreColor(session.safetyScore)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CockpitCard),
        border = if (session.crashDetected) BorderStroke(1.5.dp, CriticalRed) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "$dateLabel • $durationLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "${session.criticalAlarmCount} Uyku • ${session.warningCount} Uyarı • ${session.yawnCount} Esneme",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "Tepe %.1fG • Maks %.0f km/sa%s",
                        session.peakGForce,
                        session.maxSpeedKmh,
                        if (session.crashDetected) " • KAZA SOS" else ""
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (session.crashDetected) CriticalRed else TextSecondary
                )
            }

            Text(
                text = "${session.safetyScore}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = tint
            )
        }
    }
}

private fun scoreColor(score: Int) = when {
    score >= 80 -> SafeGreen
    score >= 55 -> WarningAmber
    else -> CriticalRed
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HistoryScreenPreview() {
    GozcuYolTheme {
        HistoryContent(
            sessions = listOf(
                DriveSessionEntity(
                    id = 1,
                    startedAtEpochMs = 1765540000000L,
                    durationSeconds = 1840,
                    maxSpeedKmh = 92f,
                    peakGForce = 1.4f,
                    criticalAlarmCount = 0,
                    warningCount = 1,
                    yawnCount = 2,
                    crashDetected = false,
                    safetyScore = 87
                )
            ),
            onClearHistory = {}
        )
    }
}
