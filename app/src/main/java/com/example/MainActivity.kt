package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.audio.RingerModeHapticFeedback
import com.example.ui.navigation.RetCamNavHost
import com.example.ui.theme.RetCamTheme

class MainActivity : ComponentActivity() {

    private lateinit var container: RetCamContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = RetCamContainer(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val defaultHaptics = LocalHapticFeedback.current
            val ringerAwareHaptics = remember(defaultHaptics) {
                RingerModeHapticFeedback(applicationContext, defaultHaptics)
            }
            CompositionLocalProvider(LocalHapticFeedback provides ringerAwareHaptics) {
                RetCamTheme {
                    RetCamNavHost(container = container)
                }
            }
        }
    }
}
