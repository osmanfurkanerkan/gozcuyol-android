package com.gozcuyol.app.core.blackbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BlackboxRingBufferTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun enforcesRateLimitAndCircularMaxFrameCount() {
        val buffer = BlackboxRingBuffer(rootDir = tempFolder.root, maxFrames = 5, minIntervalMs = 1_000L)
        val dummyJpeg = byteArrayOf(1, 2, 3, 4)

        assertTrue(buffer.pushFrameIfDue(1_000L, dummyJpeg))
        // 400 ms sonra hız sınırına takılmalı
        assertFalse(buffer.pushFrameIfDue(1_400L, dummyJpeg))

        for (i in 2..8) {
            assertTrue(buffer.pushFrameIfDue(i * 1_000L, dummyJpeg))
        }

        // Döngüsel tampon en fazla 5 kare tutmalı
        assertEquals(5, buffer.bufferedFrameCount())
    }

    @Test
    fun locksFramesAndTelemetryJsonAtomicallyOnCrash() {
        val buffer = BlackboxRingBuffer(rootDir = tempFolder.root, maxFrames = 5, minIntervalMs = 1_000L)
        repeat(3) { idx ->
            buffer.pushFrameIfDue((idx + 1) * 1_000L, byteArrayOf(idx.toByte(), 9, 9))
        }

        val locked = buffer.lockIncident(
            incidentTimestampMs = 99999L,
            telemetryJson = """{"peakG":5.2,"speedDrop":"75->0"}"""
        )

        assertTrue(locked.exists())
        assertEquals(1, buffer.lockedIncidentCount())
        assertTrue(File(locked, "telemetry.json").exists())
        assertEquals(3, locked.listFiles()?.count { it.name.endsWith(".jpg") })
    }
}
