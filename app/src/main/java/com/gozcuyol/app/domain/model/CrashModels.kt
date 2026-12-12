package com.gozcuyol.app.domain.model

enum class CrashStatus {
    NORMAL,
    IMPACT_EVALUATING,
    CRASH_CONFIRMED
}

data class MotionSample(
    val timestampMs: Long,
    val gForce: Float,
    val angularSpeedRadPerSec: Float,
    val speedKmh: Float? = null,
    val hasValidGps: Boolean = false
)

data class CrashEvaluation(
    val status: CrashStatus,
    val peakGForce: Float,
    val preImpactSpeedKmh: Float?,
    val postImpactSpeedKmh: Float?,
    val reasonTr: String,
    val timestampMs: Long
)

data class ActiveCrashAlert(
    val timestampMs: Long,
    val peakGForce: Float,
    val latitude: Double?,
    val longitude: Double?,
    val reasonTr: String,
    val secondsRemaining: Int = 15,
    val isSimulated: Boolean = false,
    val dispatchStatusMessage: String? = null,
    val isDispatched: Boolean = false
)
