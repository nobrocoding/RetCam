package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class RetCamPalette(
    val isDark: Boolean,
    val cameraBody: Color,
    val cameraBodyLower: Color,
    val cameraBodyBorder: Color,
    val cameraBodyText: Color,
    val cameraBodyMuted: Color,
    val cameraBase: Color,
    val viewfinderBay: Color,
    val seamShadow: Color,
    val seamHighlight: Color,
    val buttonWell: Color,
    val cameraButtonTop: Color,
    val cameraButtonBottom: Color,
    val cameraButtonDisabled: Color,
    val cameraButtonBorder: Color,
    val cameraButtonIcon: Color,
    val shutterCollarTop: Color,
    val shutterCollarBottom: Color,
    val headerSurface: Color,
    val headerText: Color,
    val headerMuted: Color,
    val headerGrip: Color,
    val accentAmber: Color,
    val settingsBackground: Color,
    val settingsHeader: Color,
    val settingsCard: Color,
    val settingsWell: Color,
    val settingsChipBg: Color,
    val settingsBorder: Color,
    val settingsDivider: Color,
    val settingsInk: Color,
    val settingsMutedInk: Color,
    val settingsAccent: Color,
    val settingsSwitchOffTrack: Color,
    val settingsSwitchOffBorder: Color,
    val settingsSwitchOffThumb: Color
)

private val DarkRetCamPalette = RetCamPalette(
    isDark = true,
    cameraBody = Color(0xFF282A2E),
    cameraBodyLower = Color(0xFF1A1B1E),
    cameraBodyBorder = Color(0xFF3A3D44),
    cameraBodyText = Color(0xFFF2F1ED),
    cameraBodyMuted = Color(0xFF9699A2),
    cameraBase = Color(0xFF121315),
    viewfinderBay = Color(0xFF121315),
    seamShadow = Color(0xFF0E0F11),
    seamHighlight = Color.White.copy(alpha = 0.09f),
    buttonWell = Color(0xFF131416),
    cameraButtonTop = Color(0xFF2B2D32),
    cameraButtonBottom = Color(0xFF191B1E),
    cameraButtonDisabled = Color(0xFF1B1C1F),
    cameraButtonBorder = Color(0xFF474A52),
    cameraButtonIcon = Color(0xFFF0EFEA),
    shutterCollarTop = Color(0xFF3B3E45),
    shutterCollarBottom = Color(0xFF17181B),
    headerSurface = Color(0xFF1C1D20),
    headerText = Color(0xFFF2F1ED),
    headerMuted = Color(0xFF9699A2),
    headerGrip = PolaroidPaper.copy(alpha = 0.22f),
    accentAmber = LedAmber,
    settingsBackground = SettingsBgDark,
    settingsHeader = SettingsHeaderDark,
    settingsCard = SettingsCardDark,
    settingsWell = SettingsWellDark,
    settingsChipBg = SettingsChipBgDark,
    settingsBorder = SettingsBorderDark,
    settingsDivider = SettingsDividerDark,
    settingsInk = SettingsInkDark,
    settingsMutedInk = SettingsMutedInkDark,
    settingsAccent = SettingsAccentOrangeDark,
    settingsSwitchOffTrack = SettingsSwitchOffTrackDark,
    settingsSwitchOffBorder = SettingsSwitchOffBorderDark,
    settingsSwitchOffThumb = SettingsSwitchOffThumbDark
)

private val LightRetCamPalette = RetCamPalette(
    isDark = false,
    cameraBody = CameraBodyCream,
    cameraBodyLower = CameraBodyCreamLower,
    cameraBodyBorder = CameraCreamBorder,
    cameraBodyText = HandwritingInk,
    cameraBodyMuted = Color(0xFF726C61),
    cameraBase = CameraBodyDark,
    viewfinderBay = CameraBodyDark,
    seamShadow = CameraCreamBorder,
    seamHighlight = Color.White.copy(alpha = 0.45f),
    buttonWell = Color.Transparent,
    cameraButtonTop = Color(0xFFFAF7F0),
    cameraButtonBottom = Color(0xFFE4DDD0),
    cameraButtonDisabled = Color(0xFFE7E2D6),
    cameraButtonBorder = Color(0xFFC4BDB0),
    cameraButtonIcon = HandwritingInk,
    shutterCollarTop = Color(0xFFFAF7F0),
    shutterCollarBottom = Color(0xFFE4DDD0),
    headerSurface = CameraHeaderCream,
    headerText = HandwritingInk,
    headerMuted = Color(0xFF726C61),
    headerGrip = HandwritingInk.copy(alpha = 0.16f),
    accentAmber = Color(0xFFC97B00),
    settingsBackground = SettingsBgLight,
    settingsHeader = SettingsHeaderLight,
    settingsCard = SettingsCardLight,
    settingsWell = SettingsWellLight,
    settingsChipBg = SettingsChipBgLight,
    settingsBorder = SettingsBorderLight,
    settingsDivider = SettingsDividerLight,
    settingsInk = SettingsInkLight,
    settingsMutedInk = SettingsMutedInkLight,
    settingsAccent = SettingsAccentOrange,
    settingsSwitchOffTrack = SettingsSwitchOffTrackLight,
    settingsSwitchOffBorder = SettingsSwitchOffBorderLight,
    settingsSwitchOffThumb = SettingsSwitchOffThumbLight
)

val LocalRetCamPalette = staticCompositionLocalOf { DarkRetCamPalette }

private val RetCamDarkColorScheme = darkColorScheme(
    primary = ShutterCoral,
    onPrimary = PureWhite,
    primaryContainer = ShutterCoralPressed,
    onPrimaryContainer = PolaroidPaper,
    secondary = AmberLed,
    onSecondary = CameraBodyDark,
    secondaryContainer = Color(0xFF2A2C31),
    onSecondaryContainer = BrushedSilver,
    tertiary = ReadyLed,
    onTertiary = CameraBodyDark,
    background = Color(0xFF141518),
    onBackground = Color(0xFFF2F1ED),
    surface = Color(0xFF202226),
    onSurface = Color(0xFFF2F1ED),
    surfaceVariant = Color(0xFF2B2D33),
    onSurfaceVariant = Color(0xFF989BA3),
    outline = Color(0xFF42454D),
    outlineVariant = Color(0xFF2E3037),
    error = WarningLed,
    onError = PureWhite
)

private val RetCamLightColorScheme = lightColorScheme(
    primary = ShutterCoral,
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFFC97B00),
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFE1DBCC),
    onSecondaryContainer = HandwritingInk,
    tertiary = ReadyLed,
    onTertiary = PureWhite,
    background = Color(0xFFEAE5D9),
    onBackground = HandwritingInk,
    surface = Color(0xFFF3EFE5),
    onSurface = HandwritingInk,
    surfaceVariant = Color(0xFFE4DED0),
    onSurfaceVariant = Color(0xFF666055),
    outline = Color(0xFFC7C0B0),
    outlineVariant = Color(0xFFD7D1C3),
    error = WarningLed,
    onError = PureWhite
)

@Composable
fun RetCamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RetCamDarkColorScheme else RetCamLightColorScheme
    val palette = if (darkTheme) DarkRetCamPalette else LightRetCamPalette

    CompositionLocalProvider(LocalRetCamPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RetCamTypography,
            content = content
        )
    }
}
