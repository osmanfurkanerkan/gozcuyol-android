package com.gozcuyol.app.core.benchmark

import com.gozcuyol.app.domain.model.CockpitTelemetry
import java.io.File
import java.util.Locale

data class BenchmarkSample(
    val timestampEpochMs: Long,
    val fps: Int,
    val targetFps: Int,
    val inferenceMs: Int,
    val delegate: String,
    val thermalLevel: String,
    val batteryTempC: Float,
    val batteryPercent: Int,
    val ear: Float,
    val perclosPercent: Int,
    val luma: Float,
    val gForce: Float,
    val state: String
)

data class BenchmarkSummary(
    val sampleCount: Int,
    val avgInferenceMs: Int,
    val p95InferenceMs: Int,
    val avgFps: Int
)

/**
 * Saha testi ve jüri sunumu için gerçek zamanlı FPS, çıkarım gecikmesi (ms), sıcaklık ve pil
 * ölçümlerini bellekte toplar ve tek dokunuşla CSV dosyasına aktarır.
 */
class BenchmarkLogger(private val maxSamples: Int = 3_600) {

    private val samples = ArrayDeque<BenchmarkSample>()
    private var lastRecordedMs = 0L

    @Synchronized
    fun recordIfDue(nowEpochMs: Long, telemetry: CockpitTelemetry) {
        if (lastRecordedMs != 0L && nowEpochMs - lastRecordedMs < 1_000L) return
        lastRecordedMs = nowEpochMs

        samples.addLast(
            BenchmarkSample(
                timestampEpochMs = nowEpochMs,
                fps = telemetry.fps,
                targetFps = telemetry.targetFps,
                inferenceMs = telemetry.inferenceMs,
                delegate = telemetry.delegateLabel,
                thermalLevel = telemetry.thermalLevel.name,
                batteryTempC = telemetry.batteryTempC,
                batteryPercent = telemetry.batteryPercent,
                ear = telemetry.earValue,
                perclosPercent = telemetry.perclosPercent,
                luma = telemetry.frameLuma,
                gForce = telemetry.currentGForce,
                state = telemetry.state.name
            )
        )
        while (samples.size > maxSamples) {
            samples.removeFirst()
        }
    }

    @Synchronized
    fun summary(): BenchmarkSummary {
        if (samples.isEmpty()) {
            return BenchmarkSummary(0, 0, 0, 0)
        }
        val latencies = samples.map { it.inferenceMs }.sorted()
        val avgLat = latencies.average().toInt()
        val p95Index = ((latencies.size - 1) * 0.95).toInt().coerceIn(0, latencies.lastIndex)
        val avgFps = samples.map { it.fps }.average().toInt()
        return BenchmarkSummary(
            sampleCount = samples.size,
            avgInferenceMs = avgLat,
            p95InferenceMs = latencies[p95Index],
            avgFps = avgFps
        )
    }

    @Synchronized
    fun exportCsv(rootDir: File): File {
        val dir = File(rootDir, "benchmarks").apply { if (!exists()) mkdirs() }
        val file = File(dir, "gozcuyol_benchmark_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.appendLine("timestamp_ms,fps,target_fps,inference_ms,delegate,thermal,temp_c,battery_pct,ear,perclos,luma,g_force,state")
        for (s in samples) {
            sb.appendLine(
                String.format(
                    Locale.US,
                    "%d,%d,%d,%d,%s,%s,%.1f,%d,%.3f,%d,%.1f,%.2f,%s",
                    s.timestampEpochMs,
                    s.fps,
                    s.targetFps,
                    s.inferenceMs,
                    s.delegate,
                    s.thermalLevel,
                    s.batteryTempC,
                    s.batteryPercent,
                    s.ear,
                    s.perclosPercent,
                    s.luma,
                    s.gForce,
                    s.state
                )
            )
        }
        file.writeText(sb.toString())
        return file
    }

    @Synchronized
    fun clear() {
        samples.clear()
        lastRecordedMs = 0L
    }
}
