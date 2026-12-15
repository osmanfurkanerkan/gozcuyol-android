package com.gozcuyol.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.CockpitCardElevated
import com.gozcuyol.app.ui.theme.CriticalRed
import com.gozcuyol.app.ui.theme.GlassBorder
import com.gozcuyol.app.ui.theme.SafeGreen
import com.gozcuyol.app.ui.theme.TextPrimary
import com.gozcuyol.app.ui.theme.TextSecondary
import com.gozcuyol.app.ui.theme.WarningAmber
import java.util.Locale

@Composable
fun GlassSurfaceCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GlassBorder,
    cornerRadius: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(CockpitCardElevated, CockpitCard)
                )
            )
            .border(1.dp, borderColor, shape)
            .padding(16.dp),
        content = content
    )
}

/**
 * Nefes alan (pulsing) otomotiv tarzı Dairesel Güvenlik Radarı.
 */
@Composable
fun SafetyRadarGauge(
    progress: Float,
    accentColor: Color,
    centerHeadline: String,
    centerSubtitle: String,
    isPulsing: Boolean,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 216.dp
) {
    val animatedColor by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(350),
        label = "radar_color"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "radar_progress"
    )

    val infinite = rememberInfiniteTransition(label = "radar_pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension / 2f - 18.dp.toPx()

            // Arka radyal parıltı
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedColor.copy(alpha = if (isPulsing) 0.22f else 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension / 2f
                ),
                radius = size.minDimension / 2f,
                center = center
            )

            // Nefes alan dış halka
            if (isPulsing) {
                drawCircle(
                    color = animatedColor.copy(alpha = pulseAlpha),
                    radius = baseRadius * pulseScale,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            // 270 derece arka iz (track)
            val arcInset = 18.dp.toPx()
            val arcSize = Size(size.width - arcInset * 2, size.height - arcInset * 2)
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            )

            // Aktif ilerleme yayı
            drawArc(
                color = animatedColor,
                startAngle = 135f,
                sweepAngle = 270f * animatedProgress,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = centerHeadline,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                color = animatedColor,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

/**
 * Son 40 karenin canlı akan EAR (Göz Açıklığı) Osiloskop Grafiği + dinamik kırmızı eşik çizgisi.
 */
@Composable
fun LiveEarOscilloscope(
    samples: List<Float>,
    dynamicThreshold: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CANLI EAR OSİLOSKOP (Son 40 Kare)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = TextSecondary
            )
            Text(
                text = String.format(Locale.US, "Eşik %.2f", dynamicThreshold),
                style = MaterialTheme.typography.labelSmall,
                color = CriticalRed
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF070A0F))
                .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            val minVal = 0.05f
            val maxVal = 0.42f
            fun yFor(v: Float): Float {
                val norm = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
                return size.height * (1f - norm)
            }

            // Arka ızgara çizgileri
            listOf(0.25f, 0.5f, 0.75f).forEach { ratio ->
                val y = size.height * ratio
                drawLine(
                    color = Color.White.copy(alpha = 0.06f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Kesikli kırmızı dinamik uyku eşiği
            val thresholdY = yFor(dynamicThreshold)
            drawLine(
                color = CriticalRed.copy(alpha = 0.85f),
                start = Offset(0f, thresholdY),
                end = Offset(size.width, thresholdY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )

            if (samples.size >= 2) {
                val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
                val linePath = Path()
                val fillPath = Path()

                samples.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val y = yFor(value)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(size.width, size.height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent)
                    )
                )
                drawPath(
                    path = linePath,
                    color = accentColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )

                val lastY = yFor(samples.last())
                drawCircle(
                    color = accentColor,
                    radius = 4.dp.toPx(),
                    center = Offset(size.width, lastY)
                )
            }
        }
    }
}

/**
 * Raporlar ekranı için son 7 sürüşün 0–100 Güvenlik Skoru çubuk trend grafiği.
 */
@Composable
fun DriverScoreTrendChart(
    scoresOldestFirst: List<Int>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SON ${scoresOldestFirst.size} SÜRÜŞ TRENDİ",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = TextSecondary
            )
            Text(
                text = "Hedef: 80+",
                style = MaterialTheme.typography.labelSmall,
                color = SafeGreen
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val goalY = size.height * (1f - 0.80f)
            drawLine(
                color = SafeGreen.copy(alpha = 0.35f),
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )

            if (scoresOldestFirst.isEmpty()) return@Canvas

            val count = scoresOldestFirst.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.52f).coerceAtMost(32.dp.toPx())

            scoresOldestFirst.forEachIndexed { idx, score ->
                val clamped = score.coerceIn(5, 100) / 100f
                val barHeight = size.height * clamped
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                val barColor = when {
                    score >= 80 -> SafeGreen
                    score >= 55 -> WarningAmber
                    else -> CriticalRed
                }

                // Arka çubuk izi
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.06f),
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            scoresOldestFirst.forEach { score ->
                Text(
                    text = "$score",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
        }
    }
}
