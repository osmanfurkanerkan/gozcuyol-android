package com.gozcuyol.app.ui.cockpit

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.gozcuyol.app.domain.model.AlertReason
import com.gozcuyol.app.domain.model.CockpitTelemetry
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.domain.model.NormalizedPoint
import com.gozcuyol.app.service.DrivingMonitorService
import com.gozcuyol.app.ui.components.GlassSurfaceCard
import com.gozcuyol.app.ui.components.LiveEarOscilloscope
import com.gozcuyol.app.ui.components.SafetyRadarGauge
import com.gozcuyol.app.ui.sos.SosCountdownOverlay
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.CriticalRed
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.NightRedGlow
import com.gozcuyol.app.ui.theme.SafeCyan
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
    val haptic = LocalHapticFeedback.current
    val infiniteTransition = rememberInfiniteTransition(label = "alarm_flash")
    val flashingRed by infiniteTransition.animateColor(
        initialValue = CriticalRed,
        targetValue = NightRedGlow,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alarm_color"
    )

    val statusColor = when (telemetry.state) {
        DrowsinessState.ATTENTIVE -> SafeGreen
        DrowsinessState.ON_BREAK -> SafeCyan
        DrowsinessState.PARKED_STANDBY -> TextSecondary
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
        modifier = screenModifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Üst Başlık & Mod Geçişi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "GözcüYol",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (telemetry.isEngineerOverlayEnabled) {
                            "${telemetry.delegateLabel} • ${telemetry.fps}/${telemetry.targetFps} FPS • ${String.format(Locale.US, "%.1f°C", telemetry.batteryTempC)}"
                        } else if (telemetry.isMonitoringActive) {
                            "Aktif Koruma • %${telemetry.batteryPercent} Pil"
                        } else {
                            "Akıllı Sürüş Asistanı • Hazır"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (telemetry.isMonitoringActive && !telemetry.isOnBreak) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEnterPipRequested()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Filled.PictureInPictureAlt,
                                contentDescription = "Mini Mod",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mini", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    FilterChip(
                        selected = telemetry.isEngineerOverlayEnabled,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleEngineerOverlay()
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Science,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                if (telemetry.isEngineerOverlayEnabled) "Mühendis" else "Sürücü",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            // Akıllı Durum Rozetleri
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sunglassesEffective = telemetry.isSunglassesMode || telemetry.isAutoSunglassesActive
                FilterChip(
                    selected = sunglassesEffective,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSunglassesMode()
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.RemoveRedEye, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            when {
                                telemetry.isAutoSunglassesActive && !telemetry.isSunglassesMode -> "Oto Gözlük"
                                telemetry.isSunglassesMode -> "Gözlük AÇIK"
                                else -> "Gözlük"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                if (telemetry.isNightRedGlowActive) {
                    StatusMiniBadge(
                        text = "Gece 620nm",
                        icon = Icons.Filled.NightlightRound,
                        bg = NightRedGlow,
                        fg = TextPrimary
                    )
                }
                if (telemetry.isLowBatteryEco) {
                    StatusMiniBadge(
                        text = "Eko Pil",
                        icon = Icons.Filled.BatterySaver,
                        bg = WarningAmber,
                        fg = AmoledBlack
                    )
                }
                if (telemetry.isBlackboxActive) {
                    StatusMiniBadge(
                        text = "${telemetry.blackboxBufferedFrames}/30",
                        icon = Icons.Filled.Videocam,
                        bg = CockpitCard,
                        fg = SafeGreen
                    )
                }
            }

            // Akıllı Mola Önerisi Kartı
            AnimatedVisibility(
                visible = telemetry.isBreakRecommended && !telemetry.isOnBreak && telemetry.breakRecommendationReason != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                GlassSurfaceCard(borderColor = WarningAmber) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "MOLA ZAMANI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = WarningAmber
                            )
                            Text(
                                text = telemetry.breakRecommendationReason.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleBreakMode()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarningAmber,
                                contentColor = AmoledBlack
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Mola", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (errorMessage != null) {
                GlassSurfaceCard(borderColor = CriticalRed) {
                    Text(text = errorMessage, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                }
            }

            if (statusBanner != null) {
                GlassSurfaceCard(borderColor = SafeGreen.copy(alpha = 0.6f)) {
                    Text(text = statusBanner, style = MaterialTheme.typography.bodySmall, color = SafeGreen)
                }
            }

            // ANA İÇERİK: Mola Modu / Sürücü Modu / Mühendis Modu
            when {
                telemetry.isOnBreak -> {
                    GlassSurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = SafeCyan.copy(alpha = 0.6f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SafetyRadarGauge(
                                progress = (telemetry.breakElapsedSeconds / 900f).coerceIn(0.05f, 1f),
                                accentColor = SafeCyan,
                                centerHeadline = formatDurationMmSs(telemetry.breakElapsedSeconds),
                                centerSubtitle = "Mola • 15 dk hedef",
                                isPulsing = true,
                                sizeDp = 210.dp
                            )
                            Text(
                                text = "Kamera ve alarmlar pil tasarrufu için duraklatıldı.\nYola çıkmaya hazır olduğunda devam edebilirsin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                !telemetry.isEngineerOverlayEnabled -> {
                    // SÜRÜCÜ MODU — Sıfır teknik jargon, tek bakışta nefes alan Dairesel Güvenlik Radarı!
                    val gaugeProgress = when {
                        !telemetry.isMonitoringActive -> 0.12f
                        telemetry.state == DrowsinessState.CALIBRATING -> telemetry.calibrationProgress.coerceIn(0.08f, 1f)
                        telemetry.state == DrowsinessState.CRITICAL_ALARM -> 1f
                        else -> (telemetry.liveSafetyScore / 100f).coerceIn(0.15f, 1f)
                    }
                    val radarHeadline = when {
                        !telemetry.isMonitoringActive -> "HAZIR"
                        telemetry.state == DrowsinessState.CALIBRATING -> "%${(telemetry.calibrationProgress * 100).toInt()}"
                        telemetry.state == DrowsinessState.CRITICAL_ALARM -> "UYAN!"
                        telemetry.state == DrowsinessState.WARNING_L1 -> "DİKKAT"
                        telemetry.state == DrowsinessState.PARKED_STANDBY -> "PARK"
                        else -> "GÜVENLİ"
                    }
                    val radarSubtitle = when {
                        !telemetry.isMonitoringActive -> "Başlatmak için dokun"
                        telemetry.state == DrowsinessState.CALIBRATING -> "Göz kalibrasyonu..."
                        else -> telemetry.alertReason.messageTr
                    }

                    GlassSurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = statusColor.copy(alpha = 0.55f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SafetyRadarGauge(
                                progress = gaugeProgress,
                                accentColor = statusColor,
                                centerHeadline = radarHeadline,
                                centerSubtitle = radarSubtitle,
                                isPulsing = telemetry.isMonitoringActive,
                                sizeDp = 224.dp
                            )

                            // Sürücü için 3 sade gösterge: Hız • Süre • Canlı Puan
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                DriverStatColumn(
                                    value = "${telemetry.speedKmh.toInt()}",
                                    unit = "km/sa",
                                    label = "Hız"
                                )
                                DriverStatColumn(
                                    value = formatDurationMmSs(telemetry.drivingElapsedSeconds),
                                    unit = "dk:sn",
                                    label = "Sürüş"
                                )
                                DriverStatColumn(
                                    value = "${telemetry.liveSafetyScore}",
                                    unit = "/100",
                                    label = "Puan",
                                    highlightColor = if (telemetry.liveSafetyScore >= 80) SafeGreen else WarningAmber
                                )
                            }
                        }
                    }

                    // Sürücü Modunda hızlı tek dokunuş bilgi kartı
                    GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (telemetry.isMonitoringActive) "Canlı Kamera & 50 Hz Kaza Koruması Aktif" else "İnternetsiz On-Device Koruma",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Spotify veya Google Maps açarsan Mini Mod köşede seni izlemeye devam eder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                else -> {
                    // MÜHENDİS / DEMO MODU — 478 Landmark Kamera + Canlı EAR Osiloskop + Simülasyon
                    GlassSurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = statusColor.copy(alpha = 0.7f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = telemetry.state.labelTr,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = statusColor
                                    )
                                    Text(
                                        text = telemetry.alertReason.messageTr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AmoledBlack
                                ) {
                                    Text(
                                        text = "${telemetry.liveSafetyScore}/100",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Black,
                                        color = statusColor
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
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
                                            text = "CameraX 480×360 + MediaPipe 478 Yüz Noktası\nBaşlat'a bastığında canlı akış başlar",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            // CANLI EAR OSİLOSKOP GRAFİĞİ
                            LiveEarOscilloscope(
                                samples = telemetry.earHistory,
                                dynamicThreshold = telemetry.calibratedEarBase * 0.68f,
                                accentColor = statusColor
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricTile("EAR", String.format(Locale.US, "%.2f", telemetry.earValue))
                                MetricTile("PERCLOS", "%${telemetry.perclosPercent}")
                                MetricTile("G-Kuvveti", String.format(Locale.US, "%.1fG", telemetry.currentGForce))
                                MetricTile("Gecikme", "${telemetry.inferenceMs} ms")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricTile("Ort/P95", "${telemetry.benchmarkAvgMs}/${telemetry.benchmarkP95Ms}")
                                MetricTile("Göz/Yanak", String.format(Locale.US, "%.2f", telemetry.eyeToCheekLumaRatio))
                                MetricTile("Uyarı", "${telemetry.warningCount}/${telemetry.criticalAlarmCount}")
                                MetricTile("Kilitli", "${telemetry.lockedIncidentCount}")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onTriggerDemoMicroSleep()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Uyku", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onTriggerDemoCrash()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CriticalRed)
                                ) {
                                    Text("Kaza 5G", style = MaterialTheme.typography.labelSmall, color = CriticalRed)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRecoverFromDemo()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Normal", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onExportBenchmarkCsv()
                                    },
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
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Alt Ana Aksiyon Butonları (Büyük, Eldiven/Tek El Dostu + Haptik)
        if (telemetry.isMonitoringActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleBreakMode()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.isOnBreak) SafeGreen else WarningAmber,
                        contentColor = AmoledBlack
                    )
                ) {
                    Icon(
                        imageVector = if (telemetry.isOnBreak) Icons.Filled.PlayArrow else Icons.Filled.Coffee,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (telemetry.isOnBreak) "Devam Et" else "Mola Ver",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleMonitoring()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CriticalRed,
                        contentColor = AmoledBlack
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Bitir & Kaydet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        } else {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (!hasCameraPermission) {
                        onRequestPermissions()
                    } else {
                        onToggleMonitoring()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SafeGreen,
                    contentColor = AmoledBlack
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sürüş Korumasını Başlat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun DriverStatColumn(
    value: String,
    unit: String,
    label: String,
    highlightColor: Color = TextPrimary
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = highlightColor
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun StatusMiniBadge(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color
) {
    Surface(shape = RoundedCornerShape(10.dp), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

@Composable
private fun PipMiniCockpit(telemetry: CockpitTelemetry) {
    val accent = when (telemetry.state) {
        DrowsinessState.ATTENTIVE -> SafeGreen
        DrowsinessState.CRITICAL_ALARM -> CriticalRed
        DrowsinessState.ON_BREAK -> SafeCyan
        DrowsinessState.PARKED_STANDBY -> TextSecondary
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
                text = "${telemetry.liveSafetyScore}/100 • ${telemetry.speedKmh.toInt()} km/sa",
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

    LaunchedEffect(telemetry.isMonitoringActive, telemetry.isOnBreak) {
        onAutoPipEligibleChanged(telemetry.isMonitoringActive && !telemetry.isOnBreak)
    }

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

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "v1.1 Sürücü Modu")
@Composable
private fun CockpitPreviewDriverMode() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(
                isMonitoringActive = true,
                isEngineerOverlayEnabled = false,
                speedKmh = 88f,
                drivingElapsedSeconds = 1842L,
                liveSafetyScore = 96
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

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "v1.1 Mühendis Osiloskop")
@Composable
private fun CockpitPreviewEngineerMode() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(
                isMonitoringActive = true,
                isEngineerOverlayEnabled = true,
                state = DrowsinessState.CRITICAL_ALARM,
                alertReason = AlertReason.MICRO_SLEEP,
                earValue = 0.10f,
                earHistory = listOf(0.31f, 0.30f, 0.31f, 0.28f, 0.22f, 0.15f, 0.11f, 0.10f, 0.09f, 0.10f),
                liveSafetyScore = 80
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
