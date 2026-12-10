package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RetCamColorScheme = darkColorScheme(
    primary = ShutterCoral,
    onPrimary = PureWhite,
    primaryContainer = ShutterCoralPressed,
    onPrimaryContainer = PolaroidPaper,
    secondary = AmberLed,
    onSecondary = CameraBodyDark,
    secondaryContainer = CameraSurfaceElevated,
    onSecondaryContainer = BrushedSilver,
    tertiary = ReadyLed,
    onTertiary = CameraBodyDark,
    background = CameraBodyDark,
    onBackground = PolaroidPaper,
    surface = CameraDeckSurface,
    onSurface = PolaroidPaper,
    surfaceVariant = CameraSurfaceElevated,
    onSurfaceVariant = EtchedLabel,
    outline = CameraBezel,
    outlineVariant = CameraSurfaceElevated,
    error = WarningLed,
    onError = PureWhite
)

@Composable
fun RetCamTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RetCamColorScheme,
        typography = RetCamTypography,
        content = content
    )
}
