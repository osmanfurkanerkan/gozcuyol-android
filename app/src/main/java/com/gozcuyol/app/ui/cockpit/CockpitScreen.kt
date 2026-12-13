package com.gozcuyol.app.ui.cockpit

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gozcuyol.app.core.audio.AlertManager
import com.gozcuyol.app.core.camera.DriverCameraView
import com.gozcuyol.app.core.sensor.VehicleMotionMonitor
import com.gozcuyol.app.domain.model.CockpitTelemetry
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.domain.model.NormalizedPoint
import com.gozcuyol.app.service.DrivingMonitorService
import com.gozcuyol.app.ui.sos.SosCountdownOverlay
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.CriticalRed
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.NightRedGlow
import com.gozcuyol.app.ui.theme.SafeGreen
import com.gozcuyol.app.ui.theme.TextPrimary
import com.gozcuyol.app.ui.theme.TextSecondary
import com.gozcuyol.app.ui.theme.WarningAmber
import java.util.Locale

@Composable
fun CockpitScreen(
    telemetry: CockpitTelemetry,
    hasCameraPermission: Boolean,
    errorMessage: String?,
    statusBanner: String?,
    onToggleMonitoring: () -> Unit,
    onToggleBreakMode: () -> Unit,
    onToggleEngineerOverlay: () -> Unit,
    onToggleSunglassesMode: () -> Unit,
    onEnterPipRequested: () -> Unit,
    onRequestPermissions: () -> Unit,
    onTriggerDemoMicroSleep: () -> Unit,
    onTriggerDemoCrash: () -> Unit,
    onRecoverFromDemo: () -> Unit,
    onExportBenchmarkCsv: () -> Unit,
    cameraContent: @Composable (Modifier) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "alarm_flash")
    val flashingRed by infiniteTransition.animateColor(
        initialValue = CriticalRed,
        targetValue = NightRedGlow,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 380),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alarm_color"
    )

    val statusColor = when (telemetry.state) {
        DrowsinessState.ATTENTIVE -> SafeGreen
        DrowsinessState.ON_BREAK, DrowsinessState.PARKED_STANDBY -> TextSecondary
        DrowsinessState.WARNING_L1, DrowsinessState.CALIBRATING, DrowsinessState.NO_FACE_LOW_LIGHT -> WarningAmber
        DrowsinessState.CRITICAL_ALARM -> flashingRed
    }

    val screenModifier = when {
        telemetry.state == DrowsinessState.CRITICAL_ALARM && telemetry.isMonitoringActive -> {
            Modifier
                .fillMaxSize()
                .background(AmoledBlack)
                .border(5.dp, flashingRed)
        }
        telemetry.isNightRedGlowActive && telemetry.isMonitoringActive && !telemetry.isOnBreak -> {
            Modifier
                .fillMaxSize()
                .background(AmoledBlack)
                .border(10.dp, NightRedGlow.copy(alpha = 0.85f))
        }
        else -> {
            Modifier
                .fillMaxSize()
                .background(AmoledBlack)
        }
    }

    Column(
        modifier = screenModifier.padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        text = "${telemetry.delegateLabel} • ${telemetry.fps}/${telemetry.targetFps} FPS • ${String.format(Locale.US, "%.1f°C", telemetry.batteryTempC)} • %${telemetry.batteryPercent}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (telemetry.isMonitoringActive && !telemetry.isOnBreak) {
                        OutlinedButton(
                            onClick = onEnterPipRequested,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Mini", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FilterChip(
                        selected = telemetry.isEngineerOverlayEnabled,
                        onClick = onToggleEngineerOverlay,
                        label = {
                            Text(if (telemetry.isEngineerOverlayEnabled) "Demo" else "Sürüş")
                        }
                    )
                }
            }

            // Akıllı Durum Etiketleri
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val sunglassesEffective = telemetry.isSunglassesMode || telemetry.isAutoSunglassesActive
                FilterChip(
                    selected = sunglassesEffective,
                    onClick = onToggleSunglassesMode,
                    label = {
                        Text(
                            when {
                                telemetry.isAutoSunglassesActive && !telemetry.isSunglassesMode -> "Oto Gözlük ✓"
                                telemetry.isSunglassesMode -> "Gözlük: AÇIK"
                                else -> "Gözlük"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                if (telemetry.isNightRedGlowActive) {
                    Surface(shape = RoundedCornerShape(8.dp), color = NightRedGlow) {
                        Text(
                            text = "Gece 620nm",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }
                }
                if (telemetry.isLowBatteryEco) {
                    Surface(shape = RoundedCornerShape(8.dp), color = WarningAmber) {
                        Text(
                            text = "Eko Pil (%${telemetry.batteryPercent})",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AmoledBlack
                        )
                    }
                }
                if (telemetry.isBlackboxActive) {
                    Surface(shape = RoundedCornerShape(8.dp), color = CockpitCard) {
                        Text(
                            text = "Kutu ${telemetry.blackboxBufferedFrames}/30",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = SafeGreen
                        )
                    }
                }
            }

            // Akıllı Yorgunluk / 2 Saat Mola Önerisi Kartı
            if (telemetry.isBreakRecommended && !telemetry.isOnBreak && telemetry.breakRecommendationReason != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CockpitCard),
                    border = BorderStroke(1.5.dp, WarningAmber)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "MOLA ÖNERİSİ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarningAmber
                            )
                            Text(
                                text = telemetry.breakRecommendationReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                        Button(
                            onClick = onToggleBreakMode,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarningAmber,
                                contentColor = AmoledBlack
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Mola", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Durum Kartı
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CockpitCard),
                border = BorderStroke(2.dp, statusColor)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (telemetry.isMonitoringActive) {
                                "SÜRÜŞ ${formatDurationMmSs(telemetry.drivingElapsedSeconds)}"
                            } else {
                                "BEKLEMEDE"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = "Termal: ${telemetry.thermalLevel.labelTr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = telemetry.state.labelTr,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = telemetry.alertReason.messageTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )

                    if (telemetry.isMonitoringActive && telemetry.state == DrowsinessState.CALIBRATING) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { telemetry.calibrationProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = WarningAmber,
                            trackColor = AmoledBlack
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = NightRedGlow
                ) {
                    Text(
                        text = errorMessage,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }

            if (statusBanner != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = CockpitCard
                ) {
                    Text(
                        text = statusBanner,
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = SafeGreen
                    )
                }
            }

            // Mola Modu Ekranı (Kamera ve alarmlar dinlenmede)
            if (telemetry.isOnBreak) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CockpitCard)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "MOLA SÜRESİ",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = formatDurationMmSs(telemetry.breakElapsedSeconds),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = SafeGreen
                        )
                        LinearProgressIndicator(
                            progress = { (telemetry.breakElapsedSeconds / 900f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = SafeGreen,
                            trackColor = AmoledBlack
                        )
                        Text(
                            text = "Güvenli sürüş için en az 15 dakika dinlenme önerilir.\nKamera ve alarmlar pil tasarrufu için duraklatıldı.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (telemetry.isEngineerOverlayEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CockpitCard)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmoledBlack),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                !hasCameraPermission -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Kamera ve konum izni gerekli",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        OutlinedButton(onClick = onRequestPermissions) {
                                            Text("İzinleri Ver")
                                        }
                                    }
                                }
                                telemetry.isMonitoringActive -> {
                                    cameraContent(Modifier.fillMaxSize())
                                    LandmarkOverlayCanvas(
                                        leftEye = telemetry.leftEyeContour,
                                        rightEye = telemetry.rightEyeContour,
                                        faceOval = telemetry.faceOvalContour,
                                        accentColor = statusColor,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "PiP Mini Mod: Spotify/YouTube/Maps açıkken\nköşede canlı göz & kaza takibi sürer",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile(
                                label = "EAR",
                                value = String.format(Locale.US, "%.2f", telemetry.earValue)
                            )
                            MetricTile(label = "PERCLOS", value = "%${telemetry.perclosPercent}")
                            MetricTile(
                                label = "G-Kuvveti",
                                value = String.format(Locale.US, "%.1fG", telemetry.currentGForce)
                            )
                            MetricTile(label = "Gecikme", value = "${telemetry.inferenceMs} ms")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile(label = "Ort/P95", value = "${telemetry.benchmarkAvgMs}/${telemetry.benchmarkP95Ms}")
                            MetricTile(
                                label = "Göz/Yanak",
                                value = String.format(Locale.US, "%.2f", telemetry.eyeToCheekLumaRatio)
                            )
                            MetricTile(label = "Uyarı", value = "${telemetry.warningCount}/${telemetry.criticalAlarmCount}")
                            MetricTile(label = "Kilitli", value = "${telemetry.lockedIncidentCount}")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTriggerDemoMicroSleep,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Uyku", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = onTriggerDemoCrash,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CriticalRed)
                            ) {
                                Text("Kaza 5G", style = MaterialTheme.typography.labelSmall, color = CriticalRed)
                            }
                            OutlinedButton(
                                onClick = onRecoverFromDemo,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Normal", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = onExportBenchmarkCsv,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("CSV", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (telemetry.isMonitoringActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleBreakMode,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.isOnBreak) SafeGreen else WarningAmber,
                        contentColor = AmoledBlack
                    )
                ) {
                    Text(
                        text = if (telemetry.isOnBreak) "Yola Devam" else "Mola Ver",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onToggleMonitoring,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CriticalRed,
                        contentColor = AmoledBlack
                    )
                ) {
                    Text(
                        text = "Bitir & Kaydet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            Button(
                onClick = {
                    if (!hasCameraPermission) {
                        onRequestPermissions()
                    } else {
                        onToggleMonitoring()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SafeGreen,
                    contentColor = AmoledBlack
                )
            ) {
                Text(
                    text = "Sürüş Takibini Başlat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PipMiniCockpit(telemetry: CockpitTelemetry) {
    val accent = when (telemetry.state) {
        DrowsinessState.ATTENTIVE -> SafeGreen
        DrowsinessState.CRITICAL_ALARM -> CriticalRed
        DrowsinessState.ON_BREAK, DrowsinessState.PARKED_STANDBY -> TextSecondary
        else -> WarningAmber
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .border(4.dp, accent)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "GÖZCÜYOL",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = telemetry.state.labelTr,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = accent,
                textAlign = TextAlign.Center
            )
            Text(
                text = String.format(
                    Locale.US,
                    "EAR %.2f • %.1fG",
                    telemetry.earValue,
                    telemetry.currentGForce
                ),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
        }
    }
}

private fun formatDurationMmSs(seconds: Long): String {
    val m = seconds / 60L
    val s = seconds % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
private fun LandmarkOverlayCanvas(
    leftEye: List<NormalizedPoint>,
    rightEye: List<NormalizedPoint>,
    faceOval: List<NormalizedPoint>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (faceOval.size > 2) {
            val ovalPath = Path().apply {
                moveTo(faceOval[0].x * size.width, faceOval[0].y * size.height)
                for (i in 1 until faceOval.size) {
                    lineTo(faceOval[i].x * size.width, faceOval[i].y * size.height)
                }
                close()
            }
            drawPath(
                path = ovalPath,
                color = accentColor.copy(alpha = 0.45f),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        drawEyeContour(leftEye, accentColor)
        drawEyeContour(rightEye, accentColor)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawEyeContour(
    points: List<NormalizedPoint>,
    color: Color
) {
    if (points.size < 3) return
    val path = Path().apply {
        moveTo(points[0].x * size.width, points[0].y * size.height)
        for (i in 1 until points.size) {
            lineTo(points[i].x * size.width, points[i].y * size.height)
        }
        close()
    }
    drawPath(path = path, color = color, style = Stroke(width = 2.5.dp.toPx()))
    points.forEach { pt ->
        drawCircle(
            color = color,
            radius = 2.dp.toPx(),
            center = Offset(pt.x * size.width, pt.y * size.height)
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = AmoledBlack
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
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
fun CockpitRoute(
    isInPipMode: Boolean = false,
    onAutoPipEligibleChanged: (Boolean) -> Unit = {},
    onEnterPipRequested: () -> Unit = {},
    viewModel: CockpitViewModel = viewModel()
) {
    val context = LocalContext.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val activeCrashAlert by viewModel.activeCrashAlert.collectAsStateWithLifecycle()
    val emergencyContact by viewModel.emergencyContact.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val cameraGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasCameraPermission = cameraGranted
        if (cameraGranted && !telemetry.isMonitoringActive) {
            viewModel.toggleMonitoring()
        }
    }

    val alertManager = remember { AlertManager(context) }
    val motionMonitor = remember {
        VehicleMotionMonitor(
            context = context,
            onReading = viewModel::onMotionReading
        )
    }

    // Sürüş aktifken (mola hariç) başka uygulamaya (Spotify/Maps/YouTube) geçince otomatik PiP
    LaunchedEffect(telemetry.isMonitoringActive, telemetry.isOnBreak) {
        onAutoPipEligibleChanged(telemetry.isMonitoringActive && !telemetry.isOnBreak)
    }

    // Otomatik güneş gözlüğü veya mola önerisi devreye girince tek seferlik sesli bilgilendirme
    LaunchedEffect(telemetry.isAutoSunglassesActive) {
        if (telemetry.isAutoSunglassesActive && telemetry.isMonitoringActive && !telemetry.isOnBreak) {
            alertManager.speakInfoOnce("Güneş gözlüğü algılandı. Baş düşmesi ve esneme modu aktif.")
        }
    }

    LaunchedEffect(telemetry.isBreakRecommended) {
        if (telemetry.isBreakRecommended && telemetry.isMonitoringActive && !telemetry.isOnBreak) {
            alertManager.speakInfoOnce(
                telemetry.breakRecommendationReason ?: "15 dakika dinlenme molası önerilir.",
                minCooldownMs = 120_000L
            )
        }
    }

    // Sürüş Modunda Otomatik Ekran Karartma (Auto-Dim %10 parlaklık -> AMOLED'de ~%75 ekran tasarrufu)
    DisposableEffect(
        telemetry.isMonitoringActive,
        telemetry.isEngineerOverlayEnabled,
        telemetry.isNightRedGlowActive,
        telemetry.isOnBreak,
        telemetry.isAutoDimEnabled,
        telemetry.state,
        activeCrashAlert
    ) {
        val window = (context as? Activity)?.window
        val attrs = window?.attributes
        if (window != null && attrs != null) {
            val isAlarmOrCrash = telemetry.state == DrowsinessState.CRITICAL_ALARM || activeCrashAlert != null
            val shouldDim = telemetry.isMonitoringActive &&
                telemetry.isAutoDimEnabled &&
                !telemetry.isEngineerOverlayEnabled &&
                !telemetry.isNightRedGlowActive &&
                !telemetry.isOnBreak &&
                !isAlarmOrCrash

            attrs.screenBrightness = when {
                isAlarmOrCrash -> 0.85f
                shouldDim -> 0.10f
                else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = attrs
        }
        onDispose {
            val w = (context as? Activity)?.window
            val a = w?.attributes
            if (w != null && a != null) {
                a.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = a
            }
        }
    }

    DisposableEffect(telemetry.isMonitoringActive) {
        val window = (context as? Activity)?.window
        if (telemetry.isMonitoringActive) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            motionMonitor.start()
            DrivingMonitorService.startSafely(context)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            motionMonitor.stop()
            DrivingMonitorService.stopSafely(context)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            motionMonitor.stop()
            DrivingMonitorService.stopSafely(context)
        }
    }

    LaunchedEffect(telemetry.state, telemetry.alertReason, telemetry.isMonitoringActive, activeCrashAlert) {
        if (activeCrashAlert != null && !activeCrashAlert!!.isDispatched) {
            alertManager.triggerCrashCountdownAlert()
        } else if (activeCrashAlert != null && activeCrashAlert!!.isDispatched) {
            alertManager.stopAlerts()
        } else {
            alertManager.onStateUpdate(
                state = telemetry.state,
                reason = telemetry.alertReason,
                isMonitoringActive = telemetry.isMonitoringActive
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onAutoPipEligibleChanged(false)
            motionMonitor.stop()
            alertManager.release()
        }
    }

    val crashAlert = activeCrashAlert
    if (crashAlert != null && !isInPipMode) {
        SosCountdownOverlay(
            alert = crashAlert,
            contact = emergencyContact,
            onCancelCrash = viewModel::cancelCrashAlert,
            onSendNow = viewModel::dispatchSosNow
        )
        return
    }

    // PiP modundayken (Spotify/YouTube/Maps üstünde) kamera önizlemesiz canlı takibe devam eder!
    if (isInPipMode) {
        if (telemetry.isMonitoringActive && hasCameraPermission && !telemetry.isOnBreak) {
            DriverCameraView(
                showPreview = false,
                isLowLightBoostActive = telemetry.isNightRedGlowActive,
                shouldProcessFrame = viewModel::shouldProcessCameraFrame,
                shouldCaptureBlackboxFrame = viewModel::shouldCaptureBlackboxFrame,
                onBlackboxFrameCaptured = viewModel::onBlackboxFrameCaptured,
                onMetricsReady = viewModel::onFaceMetrics,
                onDelegateDetected = viewModel::onDelegateDetected,
                onCameraError = viewModel::onCameraError
            )
        }
        PipMiniCockpit(telemetry = telemetry)
        return
    }

    if (telemetry.isMonitoringActive && hasCameraPermission && !telemetry.isOnBreak && !telemetry.isEngineerOverlayEnabled) {
        DriverCameraView(
            showPreview = false,
            isLowLightBoostActive = telemetry.isNightRedGlowActive,
            shouldProcessFrame = viewModel::shouldProcessCameraFrame,
            shouldCaptureBlackboxFrame = viewModel::shouldCaptureBlackboxFrame,
            onBlackboxFrameCaptured = viewModel::onBlackboxFrameCaptured,
            onMetricsReady = viewModel::onFaceMetrics,
            onDelegateDetected = viewModel::onDelegateDetected,
            onCameraError = viewModel::onCameraError
        )
    }

    CockpitScreen(
        telemetry = telemetry,
        hasCameraPermission = hasCameraPermission,
        errorMessage = errorMessage,
        statusBanner = statusBanner,
        onToggleMonitoring = viewModel::toggleMonitoring,
        onToggleBreakMode = viewModel::toggleBreakMode,
        onToggleEngineerOverlay = viewModel::toggleEngineerOverlay,
        onToggleSunglassesMode = viewModel::toggleSunglassesMode,
        onEnterPipRequested = onEnterPipRequested,
        onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
        onTriggerDemoMicroSleep = viewModel::triggerDemoMicroSleep,
        onTriggerDemoCrash = viewModel::triggerDemoCrash,
        onRecoverFromDemo = viewModel::recoverFromDemo,
        onExportBenchmarkCsv = viewModel::exportBenchmarkCsv,
        cameraContent = { modifier ->
            DriverCameraView(
                modifier = modifier,
                showPreview = true,
                isLowLightBoostActive = telemetry.isNightRedGlowActive,
                shouldProcessFrame = viewModel::shouldProcessCameraFrame,
                shouldCaptureBlackboxFrame = viewModel::shouldCaptureBlackboxFrame,
                onBlackboxFrameCaptured = viewModel::onBlackboxFrameCaptured,
                onMetricsReady = viewModel::onFaceMetrics,
                onDelegateDetected = viewModel::onDelegateDetected,
                onCameraError = viewModel::onCameraError
            )
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "Faz 3.5 - Mola & PiP")
@Composable
private fun CockpitPreviewBreak() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(
                isMonitoringActive = true,
                isOnBreak = true,
                state = DrowsinessState.ON_BREAK,
                breakElapsedSeconds = 264L,
                drivingElapsedSeconds = 3600L
            ),
            hasCameraPermission = true,
            errorMessage = null,
            statusBanner = null,
            onToggleMonitoring = {},
            onToggleBreakMode = {},
            onToggleEngineerOverlay = {},
            onToggleSunglassesMode = {},
            onEnterPipRequested = {},
            onRequestPermissions = {},
            onTriggerDemoMicroSleep = {},
            onTriggerDemoCrash = {},
            onRecoverFromDemo = {},
            onExportBenchmarkCsv = {},
            cameraContent = {}
        )
    }
}
