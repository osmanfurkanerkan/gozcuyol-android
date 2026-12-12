package com.gozcuyol.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "drive_sessions")
data class DriveSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAtEpochMs: Long,
    val durationSeconds: Long,
    val maxSpeedKmh: Float,
    val peakGForce: Float,
    val criticalAlarmCount: Int,
    val warningCount: Int,
    val yawnCount: Int,
    val crashDetected: Boolean,
    val safetyScore: Int
)
