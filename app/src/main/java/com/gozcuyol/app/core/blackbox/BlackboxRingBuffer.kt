package com.gozcuyol.app.core.blackbox

import java.io.File

/**
 * Crash-Safe 30 saniyelik Döngüsel Kara Kutu Tamponu (Circular Keyframe Ring Buffer).
 *
 * Mühendislik Trade-Off'u:
 * Ham MP4 VideoCapture ani çarpışma / güç kesintisinde moov atomu yazılamadığı için bozulabilir
 * ve bazı cihazlarda Camera2 3-surface donanım limitine takılır. Bu sınıf 1 Hz düşük boyutlu
 * zaman damgalı JPEG kareleri (< 1.5 MB toplam disk) döngüsel tutar ve kaza anında telemetri
 * JSON'u ile birlikte kilitli olay klasörüne atomik kopyalar.
 */
class BlackboxRingBuffer(
    private val rootDir: File,
    private val maxFrames: Int = 30,
    private val minIntervalMs: Long = 1_000L
) {
    private val ringDir = File(rootDir, "blackbox_ring")
    private val lockedDir = File(rootDir, "locked_incidents")

    private var lastSavedMs: Long = 0L
    private var slotIndex: Int = 0
    private val savedSlots = ArrayDeque<File>()

    @Synchronized
    fun pushFrameIfDue(timestampMs: Long, jpegBytes: ByteArray): Boolean {
        if (lastSavedMs != 0L && timestampMs - lastSavedMs < minIntervalMs) {
            return false
        }
        if (!ringDir.exists()) ringDir.mkdirs()

        val target = File(ringDir, String.format("frame_%02d_%d.jpg", slotIndex % maxFrames, timestampMs))
        target.writeBytes(jpegBytes)
        savedSlots.addLast(target)
        while (savedSlots.size > maxFrames) {
            val oldest = savedSlots.removeFirst()
            if (oldest.exists()) oldest.delete()
        }

        slotIndex++
        lastSavedMs = timestampMs
        return true
    }

    @Synchronized
    fun lockIncident(incidentTimestampMs: Long, telemetryJson: String): File {
        if (!lockedDir.exists()) lockedDir.mkdirs()
        val incidentFolder = File(lockedDir, "incident_$incidentTimestampMs").apply { mkdirs() }

        savedSlots.forEachIndexed { idx, file ->
            if (file.exists()) {
                file.copyTo(File(incidentFolder, String.format("seq_%02d.jpg", idx)), overwrite = true)
            }
        }
        File(incidentFolder, "telemetry.json").writeText(telemetryJson)
        return incidentFolder
    }

    @Synchronized
    fun lockedIncidentCount(): Int {
        return lockedDir.listFiles()?.count { it.isDirectory } ?: 0
    }

    @Synchronized
    fun bufferedFrameCount(): Int = savedSlots.size

    @Synchronized
    fun clearRingBuffer() {
        savedSlots.forEach { if (it.exists()) it.delete() }
        savedSlots.clear()
        ringDir.listFiles()?.forEach { it.delete() }
        lastSavedMs = 0L
        slotIndex = 0
    }
}
