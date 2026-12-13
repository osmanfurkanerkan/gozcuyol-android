package com.gozcuyol.app

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gozcuyol.app.ui.GozcuYolApp
import com.gozcuyol.app.ui.theme.GozcuYolTheme

class MainActivity : ComponentActivity() {

    private var isInPipMode by mutableStateOf(false)
    private var shouldAutoEnterPip: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GozcuYolTheme {
                GozcuYolApp(
                    isInPipMode = isInPipMode,
                    onAutoPipEligibleChanged = { eligible ->
                        shouldAutoEnterPip = eligible
                        updateAutoEnterPipHint(eligible)
                    },
                    onEnterPipRequested = { enterMiniPipMode() }
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (shouldAutoEnterPip && !isInPipMode) {
            enterMiniPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(3, 4))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
        }
        return builder.build()
    }

    private fun updateAutoEnterPipHint(eligible: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                setPictureInPictureParams(buildPipParams(autoEnter = eligible))
            } catch (_: Throwable) {
            }
        }
    }

    private fun enterMiniPipMode() {
        try {
            enterPictureInPictureMode(buildPipParams(autoEnter = shouldAutoEnterPip))
        } catch (_: Throwable) {
        }
    }
}
