package com.gozcuyol.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gozcuyol.app.data.local.DriveSessionEntity
import com.gozcuyol.app.data.local.GozcuYolDatabase
import com.gozcuyol.app.ui.components.DriverScoreTrendChart
import com.gozcuyol.app.ui.components.GlassSurfaceCard
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CriticalRed
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.SafeCyan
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
    val haptic = LocalHapticFeedback.current
    val avgScore = if (sessions.isEmpty()) 100 else sessions.map { it.safetyScore }.average().toInt()
    val totalMinutes = (sessions.sumOf { it.durationSeconds } / 60L).coerceAtLeast(0L)
    val totalPreventedSleeps = sessions.sumOf { it.criticalAlarmCount }
    val driverRank = when {
        sessions.isEmpty() -> "İlk Sürüş Bekleniyor"
        avgScore >= 92 && sessions.size >= 3 -> "Demir İrade Pilotu"
        avgScore >= 85 -> "Güvenli Sürücü"
        avgScore >= 65 -> "Dikkatli Aday"
        else -> "Mola Dostu"
    }
    val rankColor = when {
        sessions.isEmpty() -> SafeCyan
        avgScore >= 85 -> SafeGreen
        avgScore >= 65 -> WarningAmber
        else -> CriticalRed
    }

    val last7OldestFirst = remember(sessions) {
        sessions.take(7).reversed().map { it.safetyScore }
    }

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
                    text = "Sürüş Analitiği",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                Text(
                    text = "${sessions.size} kayıtlı yolculuk • Room Yerel Veri",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            if (sessions.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClearHistory()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Temizle", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Sürücü Rozeti & Özet İstatistik Kartı
        GlassSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = rankColor.copy(alpha = 0.55f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = rankColor.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = rankColor,
                            modifier = Modifier.padding(10.dp).size(26.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "SÜRÜCÜ ROZETİ",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = driverRank,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = rankColor
                        )
                    }
                }
                Text(
                    text = "$avgScore",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = scoreColor(avgScore)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryMiniStat("Toplam Süre", "$totalMinutes dk")
                SummaryMiniStat("Engellenen Uyku", "$totalPreventedSleeps")
                SummaryMiniStat("Ortalama", "$avgScore/100")
            }
        }

        // Son 7 Sürüş Trend Çubuk Grafiği
        if (last7OldestFirst.isNotEmpty()) {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                DriverScoreTrendChart(scoresOldestFirst = last7OldestFirst)
            }
        }

        if (sessions.isEmpty()) {
            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Kokpit'ten sürüş başlatıp 'Bitir & Kaydet' dediğinde (veya Mühendis Modu'ndan simülasyon yaptığında) trend grafiğin ve sürücü rozetin otomatik burada oluşacak.",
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
private fun SummaryMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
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

    GlassSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (session.crashDetected) CriticalRed else tint.copy(alpha = 0.35f),
        cornerRadius = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "${session.safetyScore}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = tint
                )
            }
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
                DriveSessionEntity(1, 1765540000000L, 1840, 92f, 1.4f, 0, 1, 2, false, 87),
                DriveSessionEntity(2, 1765450000000L, 2400, 108f, 1.2f, 0, 0, 1, false, 97),
                DriveSessionEntity(3, 1765360000000L, 1200, 74f, 1.6f, 1, 1, 2, false, 67)
            ),
            onClearHistory = {}
        )
    }
}
