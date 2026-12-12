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
    onToggleMonitoring: () -> Unit,
    onToggleEngineerOverlay: () -> Unit,
    onRequestPermissions: () -> Unit,
    onTriggerDemoMicroSleep: () -> Unit,
    onTriggerDemoCrash: () -> Unit,
    onRecoverFromDemo: () -> Unit,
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
        DrowsinessState.WARNING_L1, DrowsinessState.CALIBRATING, DrowsinessState.NO_FACE_LOW_LIGHT -> WarningAmber
        DrowsinessState.CRITICAL_ALARM -> flashingRed
    }

    val screenModifier = if (telemetry.state == DrowsinessState.CRITICAL_ALARM && telemetry.isMonitoringActive) {
        Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .border(4.dp, flashingRed)
    } else {
        Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    }

    Column(
        modifier = screenModifier.padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        text = "Faz 2 • ${telemetry.delegateLabel} • ${telemetry.fps} FPS • ${String.format(Locale.US, "%.1fG", telemetry.currentGForce)}",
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
                border = BorderStroke(2.dp, statusColor)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (telemetry.isMonitoringActive) "CANLI DURUM" else "BEKLEMEDE",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = telemetry.state.labelTr,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = telemetry.alertReason.messageTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )

                    if (telemetry.isMonitoringActive && telemetry.state == DrowsinessState.CALIBRATING) {
                        Spacer(modifier = Modifier.height(10.dp))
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

            if (telemetry.isEngineerOverlayEnabled) {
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
                                .height(200.dp)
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
                                        text = "Takibi başlattığında CameraX + MediaPipe\nve 50 Hz kaza sensörleri aktif olacak",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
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
                            MetricTile(
                                label = "Hız",
                                value = "${telemetry.speedKmh.toInt()} km"
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile(label = "Esneme", value = "${telemetry.yawnCount}")
                            MetricTile(label = "Uyarı", value = "${telemetry.warningCount}")
                            MetricTile(label = "Kritik", value = "${telemetry.criticalAlarmCount}")
                            MetricTile(label = "Gecikme", value = "${telemetry.inferenceMs} ms")
                        }

                        // Jüri / Emülatör Test Çubuğu
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTriggerDemoMicroSleep,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Uyku", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onTriggerDemoCrash,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CriticalRed)
                            ) {
                                Text("Kaza 5G", style = MaterialTheme.typography.labelMedium, color = CriticalRed)
                            }
                            OutlinedButton(
                                onClick = onRecoverFromDemo,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Normal", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                if (!hasCameraPermission && !telemetry.isMonitoringActive) {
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
                containerColor = if (telemetry.isMonitoringActive) CriticalRed else SafeGreen,
                contentColor = AmoledBlack
            )
        ) {
            Text(
                text = if (telemetry.isMonitoringActive) "Sürüşü Bitir & Kaydet" else "Sürüş Takibini Başlat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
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
fun CockpitRoute(viewModel: CockpitViewModel = viewModel()) {
    val context = LocalContext.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val activeCrashAlert by viewModel.activeCrashAlert.collectAsStateWithLifecycle()
    val emergencyContact by viewModel.emergencyContact.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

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

    // 50 Hz ivmeölçer/jiroskop + GPS + Foreground Service yaşam döngüsü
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
            motionMonitor.stop()
            alertManager.release()
        }
    }

    // Tam ekran 15 sn Kaza SOS Geri Sayımı
    val crashAlert = activeCrashAlert
    if (crashAlert != null) {
        SosCountdownOverlay(
            alert = crashAlert,
            contact = emergencyContact,
            onCancelCrash = viewModel::cancelCrashAlert,
            onSendNow = viewModel::dispatchSosNow
        )
        return
    }

    if (telemetry.isMonitoringActive && hasCameraPermission && !telemetry.isEngineerOverlayEnabled) {
        DriverCameraView(
            showPreview = false,
            onMetricsReady = viewModel::onFaceMetrics,
            onDelegateDetected = viewModel::onDelegateDetected,
            onCameraError = viewModel::onCameraError
        )
    }

    CockpitScreen(
        telemetry = telemetry,
        hasCameraPermission = hasCameraPermission,
        errorMessage = errorMessage,
        onToggleMonitoring = viewModel::toggleMonitoring,
        onToggleEngineerOverlay = viewModel::toggleEngineerOverlay,
        onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
        onTriggerDemoMicroSleep = viewModel::triggerDemoMicroSleep,
        onTriggerDemoCrash = viewModel::triggerDemoCrash,
        onRecoverFromDemo = viewModel::recoverFromDemo,
        cameraContent = { modifier ->
            DriverCameraView(
                modifier = modifier,
                showPreview = true,
                onMetricsReady = viewModel::onFaceMetrics,
                onDelegateDetected = viewModel::onDelegateDetected,
                onCameraError = viewModel::onCameraError
            )
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "Faz 2 Kokpit")
@Composable
private fun CockpitPreviewPhase2() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(
                isEngineerOverlayEnabled = true,
                currentGForce = 1.1f,
                speedKmh = 72f
            ),
            hasCameraPermission = true,
            errorMessage = null,
            onToggleMonitoring = {},
            onToggleEngineerOverlay = {},
            onRequestPermissions = {},
            onTriggerDemoMicroSleep = {},
            onTriggerDemoCrash = {},
            onRecoverFromDemo = {},
            cameraContent = {}
        )
    }
}
