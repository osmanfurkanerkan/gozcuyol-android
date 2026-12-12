package com.gozcuyol.app.ui.cockpit

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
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
import com.gozcuyol.app.domain.model.AlertReason
import com.gozcuyol.app.domain.model.CockpitTelemetry
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.domain.model.FaceFrameMetrics
import com.gozcuyol.app.domain.model.NormalizedPoint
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
    onRequestCameraPermission: () -> Unit,
    onTriggerDemoMicroSleep: () -> Unit,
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
                        text = "Faz 1 MVP • ${telemetry.delegateLabel} • ${telemetry.fps} FPS",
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

            // Durum Kartı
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

            // Canlı Kamera + 478 Landmark Overlay (Demo Overlay açıkken)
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
                                .height(220.dp)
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
                                            text = "Canlı yüz takibi için kamera izni gerekli",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        OutlinedButton(onClick = onRequestCameraPermission) {
                                            Text("Kamera İzni Ver")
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
                                        text = "Takibi başlattığında CameraX + MediaPipe\n478 yüz noktası burada canlı çizilecek",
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
                                label = "Pitch",
                                value = String.format(Locale.US, "%.0f°", telemetry.headPitchDeg)
                            )
                            MetricTile(label = "Gecikme", value = "${telemetry.inferenceMs} ms")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile(label = "Esneme", value = "${telemetry.yawnCount}")
                            MetricTile(label = "Uyarı", value = "${telemetry.warningCount}")
                            MetricTile(label = "Kritik", value = "${telemetry.criticalAlarmCount}")
                            MetricTile(
                                label = "Işık",
                                value = "${telemetry.frameLuma.toInt()}"
                            )
                        }

                        // Jüri / Emülatör Test Çubuğu
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTriggerDemoMicroSleep,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Uyku Simüle Et", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onRecoverFromDemo,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Normal'e Dön", style = MaterialTheme.typography.labelMedium)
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
                    onRequestCameraPermission()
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
                text = if (telemetry.isMonitoringActive) "Sürüş Takibini Durdur" else "Sürüş Takibini Başlat",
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted && !telemetry.isMonitoringActive) {
            viewModel.toggleMonitoring()
        }
    }

    val alertManager = remember { AlertManager(context) }

    LaunchedEffect(telemetry.state, telemetry.alertReason, telemetry.isMonitoringActive) {
        alertManager.onStateUpdate(
            state = telemetry.state,
            reason = telemetry.alertReason,
            isMonitoringActive = telemetry.isMonitoringActive
        )
    }

    // Sürüş aktifken ekran uykuya geçmesin
    DisposableEffect(telemetry.isMonitoringActive) {
        val window = (context as? Activity)?.window
        if (telemetry.isMonitoringActive) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(Unit) {
        onDispose { alertManager.release() }
    }

    // Sürüş Modunda (Demo Overlay kapalıyken) kamera analizini gizli olarak çalıştır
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
        onRequestCameraPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onTriggerDemoMicroSleep = viewModel::triggerDemoMicroSleep,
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

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "Faz 1 Kokpit - Demo")
@Composable
private fun CockpitPreviewDemo() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(isEngineerOverlayEnabled = true),
            hasCameraPermission = true,
            errorMessage = null,
            onToggleMonitoring = {},
            onToggleEngineerOverlay = {},
            onRequestCameraPermission = {},
            onTriggerDemoMicroSleep = {},
            onRecoverFromDemo = {},
            cameraContent = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, name = "Faz 1 Kokpit - Kritik Alarm")
@Composable
private fun CockpitPreviewCritical() {
    GozcuYolTheme {
        CockpitScreen(
            telemetry = CockpitTelemetry(
                state = DrowsinessState.CRITICAL_ALARM,
                alertReason = AlertReason.MICRO_SLEEP,
                earValue = 0.10f,
                perclosPercent = 45,
                headPitchDeg = -19.5f,
                fps = 24,
                inferenceMs = 26,
                criticalAlarmCount = 1,
                isMonitoringActive = true,
                isEngineerOverlayEnabled = true
            ),
            hasCameraPermission = true,
            errorMessage = null,
            onToggleMonitoring = {},
            onToggleEngineerOverlay = {},
            onRequestCameraPermission = {},
            onTriggerDemoMicroSleep = {},
            onRecoverFromDemo = {},
            cameraContent = {}
        )
    }
}
