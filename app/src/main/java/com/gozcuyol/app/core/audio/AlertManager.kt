package com.gozcuyol.app.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.gozcuyol.app.domain.model.AlertReason
import com.gozcuyol.app.domain.model.DrowsinessState
import java.util.Locale

/**
 * Kademeli uyarı motoru + Spotify/YouTube AudioFocus yöneticisi:
 * - WARNING_L1 / TTS: Arka plandaki müziği geçici kısar (MAY_DUCK), bitince serbest bırakır.
 * - CRITICAL_ALARM / Kaza: Spotify/YouTube'u anında duraklatır (GAIN_TRANSIENT), yüksek sesli siren + TTS çalar.
 */
class AlertManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var toneGenerator: ToneGenerator? = null
    private var activeFocusRequest: AudioFocusRequest? = null

    private var isCriticalLoopRunning = false
    private var lastWarningSpokenMs = 0L
    private var lastCriticalSpokenMs = 0L
    private var lastInfoSpokenMs = 0L

    private val releaseDuckRunnable = Runnable {
        if (!isCriticalLoopRunning) {
            abandonAudioFocus()
        }
    }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val sirenRunnable = object : Runnable {
        override fun run() {
            if (!isCriticalLoopRunning) return
            try {
                toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420)
            } catch (_: Throwable) {
            }
            vibrateUrgent()
            mainHandler.postDelayed(this, 680L)
        }
    }

    init {
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        } catch (_: Throwable) {
        }

        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val trResult = tts?.setLanguage(Locale("tr", "TR"))
                ttsReady = trResult != TextToSpeech.LANG_MISSING_DATA &&
                    trResult != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    fun onStateUpdate(state: DrowsinessState, reason: AlertReason, isMonitoringActive: Boolean) {
        if (!isMonitoringActive) {
            stopAlerts()
            return
        }

        val now = SystemClock.uptimeMillis()
        when (state) {
            DrowsinessState.CRITICAL_ALARM -> {
                requestAudioFocus(pauseOtherMedia = true)
                startCriticalSiren()
                if (now - lastCriticalSpokenMs >= 4_000L) {
                    lastCriticalSpokenMs = now
                    speak("Dikkat! Uyanın! ${reason.messageTr}")
                }
            }
            DrowsinessState.WARNING_L1 -> {
                stopCriticalSiren()
                if (now - lastWarningSpokenMs >= 10_000L) {
                    lastWarningSpokenMs = now
                    requestAudioFocus(pauseOtherMedia = false)
                    vibrateGentle()
                    speak(reason.messageTr)
                    scheduleDuckRelease()
                }
            }
            DrowsinessState.NO_FACE_LOW_LIGHT -> {
                stopCriticalSiren()
                if (now - lastWarningSpokenMs >= 15_000L) {
                    lastWarningSpokenMs = now
                    requestAudioFocus(pauseOtherMedia = false)
                    speak("Yüz algılanamıyor veya kabin ışığı düşük.")
                    scheduleDuckRelease()
                }
            }
            DrowsinessState.ATTENTIVE,
            DrowsinessState.CALIBRATING,
            DrowsinessState.ON_BREAK,
            DrowsinessState.PARKED_STANDBY -> {
                stopCriticalSiren()
            }
        }
    }

    fun speakInfoOnce(message: String, minCooldownMs: Long = 20_000L) {
        val now = SystemClock.uptimeMillis()
        if (now - lastInfoSpokenMs < minCooldownMs) return
        lastInfoSpokenMs = now
        requestAudioFocus(pauseOtherMedia = false)
        speak(message)
        scheduleDuckRelease()
    }

    fun triggerCrashCountdownAlert() {
        requestAudioFocus(pauseOtherMedia = true)
        startCriticalSiren()
        speak("Olası kaza algılandı! İyiyseniz iptal butonuna basın.")
    }

    private fun requestAudioFocus(pauseOtherMedia: Boolean) {
        val manager = audioManager ?: return
        try {
            mainHandler.removeCallbacks(releaseDuckRunnable)
            abandonAudioFocus()
            val gainType = if (pauseOtherMedia) {
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            } else {
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            }
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(gainType)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            activeFocusRequest = req
            manager.requestAudioFocus(req)
        } catch (_: Throwable) {
        }
    }

    private fun scheduleDuckRelease() {
        mainHandler.removeCallbacks(releaseDuckRunnable)
        mainHandler.postDelayed(releaseDuckRunnable, 4_000L)
    }

    private fun abandonAudioFocus() {
        val req = activeFocusRequest ?: return
        activeFocusRequest = null
        try {
            audioManager?.abandonAudioFocusRequest(req)
        } catch (_: Throwable) {
        }
    }

    private fun startCriticalSiren() {
        if (isCriticalLoopRunning) return
        isCriticalLoopRunning = true
        mainHandler.post(sirenRunnable)
    }

    private fun stopCriticalSiren() {
        if (!isCriticalLoopRunning) return
        isCriticalLoopRunning = false
        mainHandler.removeCallbacks(sirenRunnable)
        try {
            toneGenerator?.stopTone()
        } catch (_: Throwable) {
        }
        try {
            vibrator?.cancel()
        } catch (_: Throwable) {
        }
        abandonAudioFocus()
    }

    fun stopAlerts() {
        stopCriticalSiren()
        abandonAudioFocus()
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    private fun speak(text: String) {
        if (!ttsReady) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gozcuyol_alert")
        } catch (_: Throwable) {
        }
    }

    private fun vibrateGentle() {
        try {
            vibrator?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 140, 100, 140), -1)
            )
        } catch (_: Throwable) {
        }
    }

    private fun vibrateUrgent() {
        try {
            vibrator?.vibrate(
                VibrationEffect.createOneShot(320, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } catch (_: Throwable) {
        }
    }

    fun release() {
        stopAlerts()
        try {
            toneGenerator?.release()
        } catch (_: Throwable) {
        }
        try {
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        toneGenerator = null
        tts = null
    }
}
