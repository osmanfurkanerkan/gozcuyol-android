package com.gozcuyol.app.ui.cockpit

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gozcuyol.app.core.benchmark.BenchmarkLogger
import com.gozcuyol.app.core.blackbox.BlackboxRingBuffer
import com.gozcuyol.app.core.sensor.MotionReading
import com.gozcuyol.app.core.sensor.ThermalMonitor
import com.gozcuyol.app.core.sms.PlatformSosDispatcher
import com.gozcuyol.app.core.sms.SosPayload
import com.gozcuyol.app.data.local.DriveSessionEntity
import com.gozcuyol.app.data.local.DrivingPreferencesStore
import com.gozcuyol.app.data.local.EmergencyContact
import com.gozcuyol.app.data.local.EmergencyContactStore
import com.gozcuyol.app.data.local.GozcuYolDatabase
import com.gozcuyol.app.domain.detector.BreakAdvisor
import com.gozcuyol.app.domain.detector.CrashDetector
import com.gozcuyol.app.domain.detector.DrowsinessDetector
import com.gozcuyol.app.domain.model.ActiveCrashAlert
import com.gozcuyol.app.domain.model.AlertReason
import com.gozcuyol.app.domain.model.CockpitTelemetry
import com.gozcuyol.app.domain.model.CrashStatus
import com.gozcuyol.app.domain.model.DrowsinessState
import com.gozcuyol.app.domain.model.FaceFrameMetrics
import com.gozcuyol.app.domain.model.MotionSample
import com.gozcuyol.app.domain.performance.AdaptiveFrameGovernor
import com.gozcuyol.app.domain.scoring.DriverScoreCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class CockpitViewModel(application: Application) : AndroidViewModel(application) {

    private val drowsinessDetector = DrowsinessDetector()
    private val crashDetector = CrashDetector()
    private val breakAdvisor = BreakAdvisor()
    private val frameGovernor = AdaptiveFrameGovernor()
    private val thermalMonitor = ThermalMonitor(application)
    private val benchmarkLogger = BenchmarkLogger()
    private val blackboxBuffer = BlackboxRingBuffer(application.filesDir)

    private val sessionDao = GozcuYolDatabase.getInstance(application).driveSessionDao()
    private val contactStore = EmergencyContactStore(application)
    private val preferencesStore = DrivingPreferencesStore(application)
    private val sosDispatcher = PlatformSosDispatcher()

    private val _telemetry = MutableStateFlow(
        CockpitTelemetry(
            isSunglassesMode = preferencesStore.preferences.value.sunglassesModeEnabled,
            isBlackboxActive = preferencesStore.preferences.value.blackboxEnabled,
            lockedIncidentCount = blackboxBuffer.lockedIncidentCount()
        )
    )
    val telemetry: StateFlow<CockpitTelemetry> = _telemetry.asStateFlow()

    private val _activeCrashAlert = MutableStateFlow<ActiveCrashAlert?>(null)
    val activeCrashAlert: StateFlow<ActiveCrashAlert?> = _activeCrashAlert.asStateFlow()

    val emergencyContact: StateFlow<EmergencyContact> = contactStore.contact

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var sessionStartedEpochMs = 0L
    private var sessionMaxSpeedKmh = 0f
    private var sessionPeakGForce = 1.0f
    private var sessionCrashDetected = false
    private var continuousDrivingSeconds = 0L

    private var fpsWindowStartMs = 0L
    private var framesInWindow = 0
    private var currentFps = 0
    private var demoSimulationActive = false
    private var latestLat: Double? = null
    private var latestLng: Double? = null
    private var lastBlackboxCaptureMs = 0L
    private val earHistoryBuffer = ArrayDeque<Float>()
    private var countdownJob: Job? = null
    private var thermalJob: Job? = null
    private var sessionClockJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesStore.preferences.collect { prefs ->
                _telemetry.update {
                    it.copy(
                        isSunglassesMode = prefs.sunglassesModeEnabled,
                        isBlackboxActive = prefs.blackboxEnabled,
                        isAutoDimEnabled = prefs.autoDimDrivingEnabled,
                        targetFps = frameGovernor.targetFpsFor(
                            state = it.state,
                            thermal = it.thermalLevel,
                            adaptiveEnabled = prefs.adaptiveFpsEnabled,
                            isLowBatteryEco = it.isLowBatteryEco
                        )
                    )
                }
            }
        }
    }

    fun toggleMonitoring() {
        val nextActive = !_telemetry.value.isMonitoringActive
        if (nextActive) {
            startNewSession()
        } else {
            finishCurrentSessionAndSave()
        }
    }

    fun toggleBreakMode() {
        val current = _telemetry.value
        if (!current.isMonitoringActive) return

        if (!current.isOnBreak) {
            // Molaya geç: kamera ve alarmlar durur, mola sayacı başlar, oturum kapanmaz
            demoSimulationActive = false
            _statusBanner.value = "Mola başladı — kamera ve alarmlar dinlenmede."
            _telemetry.update {
                it.copy(
                    isOnBreak = true,
                    state = DrowsinessState.ON_BREAK,
                    alertReason = AlertReason.ON_BREAK,
                    breakElapsedSeconds = 0L,
                    isBreakRecommended = false,
                    breakRecommendationReason = null,
                    isNightRedGlowActive = false,
                    fps = 0,
                    leftEyeContour = emptyList(),
                    rightEyeContour = emptyList(),
                    faceOvalContour = emptyList()
                )
            }
        } else {
            // Moladan dön: sürekli sürüş sayacı sıfırlanır (mola dinlendirdi), aynı oturum sürer
            if (current.breakElapsedSeconds >= 60L) {
                continuousDrivingSeconds = 0L
            }
            drowsinessDetector.reset()
            frameGovernor.reset()
            _statusBanner.value = "Yola devam ediliyor — 3 sn hızlı kalibrasyon."
            _telemetry.update {
                it.copy(
                    isOnBreak = false,
                    state = DrowsinessState.CALIBRATING,
                    alertReason = AlertReason.NONE,
                    calibrationProgress = 0f,
                    breakElapsedSeconds = 0L
                )
            }
        }
    }

    private fun startNewSession() {
        drowsinessDetector.reset()
        crashDetector.reset()
        breakAdvisor.reset()
        frameGovernor.reset()
        benchmarkLogger.clear()
        blackboxBuffer.clearRingBuffer()
        countdownJob?.cancel()
        thermalJob?.cancel()
        sessionClockJob?.cancel()
        _activeCrashAlert.value = null
        _statusBanner.value = null
        demoSimulationActive = false

        sessionStartedEpochMs = System.currentTimeMillis()
        sessionMaxSpeedKmh = 0f
        sessionPeakGForce = 1.0f
        sessionCrashDetected = false
        continuousDrivingSeconds = 0L
        lastBlackboxCaptureMs = 0L
        earHistoryBuffer.clear()

        fpsWindowStartMs = SystemClock.uptimeMillis()
        framesInWindow = 0
        currentFps = 0
        _errorMessage.value = null

        val snap = thermalMonitor.readSnapshot()
        val prefs = preferencesStore.preferences.value

        _telemetry.update {
            it.copy(
                isMonitoringActive = true,
                isOnBreak = false,
                isParkedStandby = false,
                isAutoSunglassesActive = false,
                breakElapsedSeconds = 0L,
                drivingElapsedSeconds = 0L,
                isBreakRecommended = false,
                breakRecommendationReason = null,
                state = DrowsinessState.CALIBRATING,
                alertReason = AlertReason.NONE,
                calibrationProgress = 0f,
                earHistory = emptyList(),
                liveSafetyScore = 100,
                thermalLevel = snap.level,
                batteryTempC = snap.batteryTempC,
                batteryPercent = snap.batteryPercent,
                isCharging = snap.isCharging,
                isLowBatteryEco = snap.isLowBatteryEco,
                isAutoDimEnabled = prefs.autoDimDrivingEnabled,
                targetFps = frameGovernor.targetFpsFor(
                    DrowsinessState.CALIBRATING,
                    snap.level,
                    prefs.adaptiveFpsEnabled,
                    snap.isLowBatteryEco
                ),
                isSunglassesMode = prefs.sunglassesModeEnabled,
                isBlackboxActive = prefs.blackboxEnabled,
                blackboxBufferedFrames = 0,
                lockedIncidentCount = blackboxBuffer.lockedIncidentCount(),
                benchmarkSampleCount = 0,
                benchmarkAvgMs = 0,
                benchmarkP95Ms = 0,
                currentGForce = 1.0f,
                peakGForce = 1.0f,
                yawnCount = 0,
                warningCount = 0,
                criticalAlarmCount = 0
            )
        }

        thermalJob = viewModelScope.launch {
            while (true) {
                val latest = thermalMonitor.readSnapshot()
                val curPrefs = preferencesStore.preferences.value
                _telemetry.update {
                    it.copy(
                        thermalLevel = latest.level,
                        batteryTempC = latest.batteryTempC,
                        batteryPercent = latest.batteryPercent,
                        isCharging = latest.isCharging,
                        isLowBatteryEco = latest.isLowBatteryEco,
                        targetFps = frameGovernor.targetFpsFor(
                            it.state,
                            latest.level,
                            curPrefs.adaptiveFpsEnabled,
                            latest.isLowBatteryEco
                        )
                    )
                }
                delay(5_000L)
            }
        }

        sessionClockJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val cur = _telemetry.value
                if (!cur.isMonitoringActive) break
                if (cur.isOnBreak) {
                    _telemetry.update { it.copy(breakElapsedSeconds = it.breakElapsedSeconds + 1L) }
                } else {
                    continuousDrivingSeconds++
                    val rec = breakAdvisor.evaluateBreakRecommendation(
                        continuousDrivingSeconds = continuousDrivingSeconds,
                        criticalAlarmCount = cur.criticalAlarmCount,
                        warningCount = cur.warningCount,
                        yawnCount = cur.yawnCount
                    )
                    _telemetry.update {
                        it.copy(
                            drivingElapsedSeconds = it.drivingElapsedSeconds + 1L,
                            isBreakRecommended = rec.isRecommended,
                            breakRecommendationReason = rec.reasonTr
                        )
                    }
                }
            }
        }
    }

    private fun finishCurrentSessionAndSave() {
        val current = _telemetry.value
        val durationSec = current.drivingElapsedSeconds.coerceAtLeast(
            ((System.currentTimeMillis() - sessionStartedEpochMs) / 1000L).coerceAtLeast(1L)
        )
        val shouldPersist = durationSec >= 3L ||
            current.criticalAlarmCount > 0 ||
            current.warningCount > 0 ||
            current.yawnCount > 0 ||
            sessionCrashDetected

        if (shouldPersist && sessionStartedEpochMs > 0L) {
            val score = DriverScoreCalculator.calculate(
                criticalAlarmCount = current.criticalAlarmCount + if (sessionCrashDetected) 1 else 0,
                warningCount = current.warningCount,
                yawnCount = current.yawnCount
            )
            val entity = DriveSessionEntity(
                startedAtEpochMs = sessionStartedEpochMs,
                durationSeconds = durationSec,
                maxSpeedKmh = sessionMaxSpeedKmh,
                peakGForce = sessionPeakGForce,
                criticalAlarmCount = current.criticalAlarmCount,
                warningCount = current.warningCount,
                yawnCount = current.yawnCount,
                crashDetected = sessionCrashDetected,
                safetyScore = score
            )
            viewModelScope.launch(Dispatchers.IO) {
                sessionDao.insertSession(entity)
            }
        }

        countdownJob?.cancel()
        thermalJob?.cancel()
        sessionClockJob?.cancel()
        _activeCrashAlert.value = null
        demoSimulationActive = false
        sessionStartedEpochMs = 0L

        _telemetry.update {
            it.copy(
                isMonitoringActive = false,
                isOnBreak = false,
                isParkedStandby = false,
                isAutoSunglassesActive = false,
                state = DrowsinessState.ATTENTIVE,
                alertReason = AlertReason.NONE,
                isNightRedGlowActive = false,
                fps = 0,
                leftEyeContour = emptyList(),
                rightEyeContour = emptyList(),
                faceOvalContour = emptyList()
            )
        }
    }

    fun shouldProcessCameraFrame(nowMs: Long): Boolean {
        val current = _telemetry.value
        if (!current.isMonitoringActive || current.isOnBreak || demoSimulationActive) return false
        val prefs = preferencesStore.preferences.value
        return frameGovernor.shouldProcessFrame(
            nowMs = nowMs,
            state = current.state,
            thermal = current.thermalLevel,
            adaptiveEnabled = prefs.adaptiveFpsEnabled,
            isLowBatteryEco = current.isLowBatteryEco
        )
    }

    fun shouldCaptureBlackboxFrame(nowMs: Long): Boolean {
        if (!preferencesStore.preferences.value.blackboxEnabled || _telemetry.value.isOnBreak || _telemetry.value.isLowBatteryEco) return false
        return lastBlackboxCaptureMs == 0L || (nowMs - lastBlackboxCaptureMs >= 1_000L)
    }

    fun onBlackboxFrameCaptured(nowMs: Long, jpegBytes: ByteArray) {
        if (blackboxBuffer.pushFrameIfDue(nowMs, jpegBytes)) {
            lastBlackboxCaptureMs = nowMs
            _telemetry.update { it.copy(blackboxBufferedFrames = blackboxBuffer.bufferedFrameCount()) }
        }
    }

    fun toggleEngineerOverlay() {
        _telemetry.update {
            it.copy(isEngineerOverlayEnabled = !it.isEngineerOverlayEnabled)
        }
    }

    fun toggleSunglassesMode() {
        preferencesStore.update { it.copy(sunglassesModeEnabled = !it.sunglassesModeEnabled) }
    }

    fun onDelegateDetected(label: String) {
        _telemetry.update { it.copy(delegateLabel = label) }
    }

    fun onCameraError(message: String) {
        _errorMessage.value = message
    }

    fun exportBenchmarkCsv() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = benchmarkLogger.exportCsv(getApplication<Application>().filesDir)
                val summary = benchmarkLogger.summary()
                _statusBanner.value = "Benchmark CSV kaydedildi (${summary.sampleCount} örnek, ort ${summary.avgInferenceMs} ms): ${file.name}"
            } catch (t: Throwable) {
                _errorMessage.value = "CSV dışa aktarma hatası: ${t.message}"
            }
        }
    }

    fun onFaceMetrics(metrics: FaceFrameMetrics) {
        val current = _telemetry.value
        if (!current.isMonitoringActive || current.isOnBreak || demoSimulationActive) return

        framesInWindow++
        val elapsedFps = metrics.timestampMs - fpsWindowStartMs
        if (elapsedFps >= 1000L) {
            currentFps = ((framesInWindow * 1000L) / elapsedFps).toInt()
            framesInWindow = 0
            fpsWindowStartMs = metrics.timestampMs
        }

        val prefs = preferencesStore.preferences.value
        val eval = drowsinessDetector.processFrame(
            metrics = metrics,
            sunglassesMode = prefs.sunglassesModeEnabled,
            isVehicleParked = current.isParkedStandby
        )

        val prevGlow = current.isNightRedGlowActive
        val nightGlow = if (!prefs.nightRedGlowEnabled) {
            false
        } else if (!prevGlow && metrics.frameLuma < 55f) {
            true
        } else if (prevGlow && metrics.frameLuma > 72f) {
            false
        } else {
            prevGlow
        }

        val targetFps = frameGovernor.targetFpsFor(
            eval.state,
            current.thermalLevel,
            prefs.adaptiveFpsEnabled,
            current.isLowBatteryEco
        )

        earHistoryBuffer.addLast(metrics.ear.coerceIn(0f, 0.45f))
        while (earHistoryBuffer.size > 40) {
            earHistoryBuffer.removeFirst()
        }
        val liveScore = DriverScoreCalculator.calculate(
            criticalAlarmCount = eval.criticalAlarmCount + if (sessionCrashDetected) 1 else 0,
            warningCount = eval.warningCount,
            yawnCount = eval.yawnCount
        )

        val updated = current.copy(
            state = eval.state,
            alertReason = eval.reason,
            earValue = metrics.ear,
            calibratedEarBase = eval.calibratedEarBase,
            earHistory = earHistoryBuffer.toList(),
            liveSafetyScore = liveScore,
            calibrationProgress = eval.calibrationProgress,
            perclosPercent = eval.perclosPercent,
            headPitchDeg = metrics.headPitchDeg,
            headYawDeg = metrics.headYawDeg,
            frameLuma = metrics.frameLuma,
            eyeToCheekLumaRatio = metrics.eyeToCheekLumaRatio,
            isAutoSunglassesActive = eval.autoSunglassesActive,
            fps = currentFps,
            targetFps = targetFps,
            inferenceMs = metrics.inferenceMs,
            isNightRedGlowActive = nightGlow,
            yawnCount = eval.yawnCount,
            warningCount = eval.warningCount,
            criticalAlarmCount = eval.criticalAlarmCount,
            leftEyeContour = metrics.leftEyeContour,
            rightEyeContour = metrics.rightEyeContour,
            faceOvalContour = metrics.faceOvalContour
        )

        benchmarkLogger.recordIfDue(System.currentTimeMillis(), updated)
        val bench = benchmarkLogger.summary()

        _telemetry.value = updated.copy(
            benchmarkSampleCount = bench.sampleCount,
            benchmarkAvgMs = bench.avgInferenceMs,
            benchmarkP95Ms = bench.p95InferenceMs
        )
    }

    fun onMotionReading(reading: MotionReading) {
        val current = _telemetry.value
        if (!current.isMonitoringActive) return

        latestLat = reading.latitude ?: latestLat
        latestLng = reading.longitude ?: latestLng
        val speed = reading.sample.speedKmh ?: current.speedKmh
        if (speed > sessionMaxSpeedKmh) sessionMaxSpeedKmh = speed
        if (reading.sample.gForce > sessionPeakGForce) sessionPeakGForce = reading.sample.gForce

        val parked = breakAdvisor.updateVehicleMotion(
            timestampMs = reading.sample.timestampMs,
            speedKmh = reading.sample.speedKmh,
            hasValidGps = reading.sample.hasValidGps
        )

        _telemetry.update {
            it.copy(
                currentGForce = reading.sample.gForce,
                peakGForce = sessionPeakGForce,
                speedKmh = speed,
                hasValidGps = reading.sample.hasValidGps,
                isParkedStandby = parked
            )
        }

        if (_activeCrashAlert.value != null || current.isOnBreak) return

        val eval = crashDetector.processSample(reading.sample)
        if (eval.status == CrashStatus.CRASH_CONFIRMED) {
            sessionCrashDetected = true
            startCrashCountdown(
                peakG = eval.peakGForce,
                reason = eval.reasonTr,
                isSimulated = false
            )
        }
    }

    fun triggerDemoCrash() {
        if (!_telemetry.value.isMonitoringActive) {
            startNewSession()
        }
        crashDetector.reset()
        crashDetector.processSample(
            MotionSample(timestampMs = 0L, gForce = 1.0f, angularSpeedRadPerSec = 0.1f, speedKmh = 76f, hasValidGps = true)
        )
        crashDetector.processSample(
            MotionSample(timestampMs = 800L, gForce = 5.2f, angularSpeedRadPerSec = 3.8f, speedKmh = 58f, hasValidGps = true)
        )
        val confirmed = crashDetector.processSample(
            MotionSample(timestampMs = 1600L, gForce = 1.0f, angularSpeedRadPerSec = 0.1f, speedKmh = 2f, hasValidGps = true)
        )
        if (confirmed.status == CrashStatus.CRASH_CONFIRMED) {
            sessionPeakGForce = confirmed.peakGForce
            sessionMaxSpeedKmh = maxOf(sessionMaxSpeedKmh, 76f)
            sessionCrashDetected = true
            _telemetry.update {
                it.copy(currentGForce = confirmed.peakGForce, peakGForce = sessionPeakGForce, speedKmh = 2f)
            }
            startCrashCountdown(
                peakG = confirmed.peakGForce,
                reason = confirmed.reasonTr,
                isSimulated = true
            )
        }
    }

    private fun startCrashCountdown(peakG: Float, reason: String, isSimulated: Boolean) {
        countdownJob?.cancel()
        val nowEpoch = System.currentTimeMillis()
        val lat = latestLat ?: if (isSimulated) 41.0082 else null
        val lng = latestLng ?: if (isSimulated) 28.9784 else null

        if (preferencesStore.preferences.value.blackboxEnabled || blackboxBuffer.bufferedFrameCount() > 0) {
            val metadataJson = String.format(
                Locale.US,
                """{"timestampMs":%d,"peakGForce":%.2f,"lat":%s,"lng":%s,"simulated":%b,"reason":"%s"}""",
                nowEpoch,
                peakG,
                lat?.toString() ?: "null",
                lng?.toString() ?: "null",
                isSimulated,
                reason.replace("\"", "'")
            )
            viewModelScope.launch(Dispatchers.IO) {
                blackboxBuffer.lockIncident(nowEpoch, metadataJson)
                _telemetry.update { it.copy(lockedIncidentCount = blackboxBuffer.lockedIncidentCount()) }
            }
        }

        _activeCrashAlert.value = ActiveCrashAlert(
            timestampMs = nowEpoch,
            peakGForce = peakG,
            latitude = lat,
            longitude = lng,
            reasonTr = reason,
            secondsRemaining = 15,
            isSimulated = isSimulated
        )

        countdownJob = viewModelScope.launch {
            for (sec in 15 downTo 1) {
                _activeCrashAlert.update { it?.copy(secondsRemaining = sec) }
                delay(1_000L)
            }
            dispatchSosNow()
        }
    }

    fun cancelCrashAlert() {
        countdownJob?.cancel()
        crashDetector.reset()
        _activeCrashAlert.value = null
    }

    fun dispatchSosNow() {
        countdownJob?.cancel()
        val currentAlert = _activeCrashAlert.value ?: return
        if (currentAlert.isDispatched) return

        val contact = contactStore.contact.value
        val result = if (!contact.autoSosEnabled && !currentAlert.isSimulated) {
            "Otomatik SOS ayarlardan kapalı olduğu için gönderilmedi."
        } else {
            sosDispatcher.dispatch(
                context = getApplication(),
                payload = SosPayload(
                    recipientName = contact.name.ifBlank { "Acil Yakınım" },
                    recipientPhone = contact.phone,
                    peakGForce = currentAlert.peakGForce,
                    latitude = currentAlert.latitude,
                    longitude = currentAlert.longitude,
                    reasonTr = currentAlert.reasonTr,
                    isSimulated = currentAlert.isSimulated
                )
            ).summaryTr
        }

        _activeCrashAlert.update {
            it?.copy(
                secondsRemaining = 0,
                isDispatched = true,
                dispatchStatusMessage = result
            )
        }
    }

    fun triggerDemoMicroSleep() {
        if (!_telemetry.value.isMonitoringActive) {
            startNewSession()
        }
        drowsinessDetector.reset()
        demoSimulationActive = true

        for (t in 0L..3200L step 200L) {
            drowsinessDetector.processFrame(
                FaceFrameMetrics(timestampMs = t, faceDetected = true, ear = 0.31f, eyeBlinkScore = 0.08f)
            )
        }
        var eval = drowsinessDetector.processFrame(
            FaceFrameMetrics(timestampMs = 3400L, faceDetected = true, ear = 0.10f, eyeBlinkScore = 0.88f)
        )
        for (t in 3600L..5200L step 200L) {
            eval = drowsinessDetector.processFrame(
                FaceFrameMetrics(
                    timestampMs = t,
                    faceDetected = true,
                    ear = 0.10f,
                    eyeBlinkScore = 0.88f,
                    headPitchDeg = -19.5f
                )
            )
        }

        earHistoryBuffer.clear()
        val demoWave = listOf(
            0.31f, 0.32f, 0.30f, 0.31f, 0.32f, 0.30f, 0.29f, 0.31f, 0.31f, 0.30f,
            0.28f, 0.31f, 0.30f, 0.29f, 0.26f, 0.23f, 0.19f, 0.15f, 0.12f, 0.10f,
            0.10f, 0.09f, 0.11f, 0.10f, 0.09f, 0.10f, 0.10f, 0.09f, 0.10f, 0.10f
        )
        demoWave.forEach { earHistoryBuffer.addLast(it) }
        val liveScore = DriverScoreCalculator.calculate(
            criticalAlarmCount = eval.criticalAlarmCount + if (sessionCrashDetected) 1 else 0,
            warningCount = eval.warningCount,
            yawnCount = eval.yawnCount
        )

        val updated = _telemetry.value.copy(
            isMonitoringActive = true,
            isOnBreak = false,
            state = eval.state,
            alertReason = eval.reason,
            earValue = 0.10f,
            calibratedEarBase = eval.calibratedEarBase,
            earHistory = earHistoryBuffer.toList(),
            liveSafetyScore = liveScore,
            calibrationProgress = 1f,
            perclosPercent = 42,
            headPitchDeg = -19.5f,
            fps = 24,
            targetFps = 24,
            inferenceMs = 26,
            yawnCount = eval.yawnCount,
            warningCount = eval.warningCount,
            criticalAlarmCount = eval.criticalAlarmCount
        )
        benchmarkLogger.recordIfDue(System.currentTimeMillis(), updated)
        val bench = benchmarkLogger.summary()
        _telemetry.value = updated.copy(
            benchmarkSampleCount = bench.sampleCount,
            benchmarkAvgMs = bench.avgInferenceMs,
            benchmarkP95Ms = bench.p95InferenceMs
        )
    }

    fun recoverFromDemo() {
        demoSimulationActive = false
        drowsinessDetector.reset()
        earHistoryBuffer.clear()
        repeat(24) { earHistoryBuffer.addLast(0.31f) }
        _telemetry.update {
            it.copy(
                isOnBreak = false,
                state = DrowsinessState.ATTENTIVE,
                alertReason = AlertReason.NONE,
                earValue = 0.31f,
                earHistory = earHistoryBuffer.toList(),
                perclosPercent = 4,
                headPitchDeg = -1.2f,
                calibrationProgress = 1f
            )
        }
    }
}
