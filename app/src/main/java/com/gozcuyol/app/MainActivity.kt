package com.gozcuyol.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.gozcuyol.app.ui.GozcuYolApp
import com.gozcuyol.app.ui.theme.GozcuYolTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GozcuYolTheme {
                GozcuYolApp()
            }
        }
    }
}
