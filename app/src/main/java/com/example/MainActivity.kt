package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.RingerModeHapticFeedback
import com.example.data.model.ThemeMode
import com.example.ui.components.LocalInverseLightLiquidGlass
import com.example.ui.components.LocalLiquidGlassTilt
import com.example.ui.components.rememberGyroGlassTilt
import com.example.ui.navigation.RetCamNavHost
import com.example.ui.theme.RetCamTheme
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {

    private lateinit var container: RetCamContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = RetCamContainer(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val themeModeFlow = remember {
                container.cameraPrefsStore.prefsFlow.map { it.themeMode }
            }
            val inverseLightGlassFlow = remember {
                container.cameraPrefsStore.prefsFlow.map { it.inverseLightLiquidGlass }
            }
            val themeMode by themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val inverseLightGlass by inverseLightGlassFlow.collectAsStateWithLifecycle(initialValue = false)
            val isDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            val defaultHaptics = LocalHapticFeedback.current
            val ringerAwareHaptics = remember(defaultHaptics) {
                RingerModeHapticFeedback(applicationContext, defaultHaptics)
            }
            val gyroGlassTilt = rememberGyroGlassTilt()
            CompositionLocalProvider(
                LocalHapticFeedback provides ringerAwareHaptics,
                LocalLiquidGlassTilt provides gyroGlassTilt,
                LocalInverseLightLiquidGlass provides inverseLightGlass
            ) {
                RetCamTheme(darkTheme = isDarkTheme) {
                    RetCamNavHost(container = container)
                }
            }
        }
    }
}
