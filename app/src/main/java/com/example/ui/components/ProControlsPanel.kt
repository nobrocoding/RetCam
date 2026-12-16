package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.CompositionOverlay
import com.example.data.model.HistogramMode
import com.example.data.model.ProCaptureFormat
import com.example.data.model.ProControlTab
import com.example.data.model.ProCoreControl
import com.example.data.model.ProFocusMode
import com.example.data.model.ProSettings
import com.example.data.model.WbPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LedAmber
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PureWhite
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Compact, tactile Pro Mode modal control deck exposing ONLY the active Pro Mode tools:
 * ISO, Shutter Speed, EV Compensation, Focus (MF + Auto), White Balance (Kelvin + Auto),
 * Live Histogram, Rule of Thirds Grid, Electronic Spirit Level, JPEG/RAW Format, and Interval Shooting.
 */
@Composable
fun ProControlsPanel(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    selectedTab: ProControlTab,
    isExpanded: Boolean,
    hasPresetC1: Boolean,
    hasPresetC2: Boolean,
    onSelectTab: (ProControlTab) -> Unit,
    onToggleExpanded: () -> Unit,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onMfDraggingChanged: (Boolean) -> Unit,
    onSelectPhysicalLens: (String?) -> Unit,
    onImportCubeLut: () -> Unit,
    onClearCubeLut: () -> Unit,
    onSavePreset: (Int) -> Unit,
    onLoadPreset: (Int) -> Unit,
    onResetPro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val panelTint = if (palette.isDark) {
        Color(0xFF23252A).copy(alpha = 0.90f)
    } else {
        Color(0xFFFCFBF8).copy(alpha = 0.92f)
    }
    val neutralPillTint = if (palette.isDark) {
        Color(0xFF2C2E35).copy(alpha = 0.84f)
    } else {
        Color(0xFFFDFCFA).copy(alpha = 0.88f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .retCamLiquidGlass(
                shape = RoundedCornerShape(18.dp),
                tint = panelTint,
                isDark = palette.isDark,
                shadowRadius = 8.dp,
                shadowAlpha = if (palette.isDark) 0.32f else 0.10f
            )
            .testTag("pro_controls_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top bar: 5 compact Pro tabs + collapse chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProControlTab.entries.forEach { tab ->
                        val active = isExpanded && tab == selectedTab
                        ProMiniChip(
                            label = tab.label,
                            selected = active,
                            onClick = {
                                if (!isExpanded) onToggleExpanded()
                                onSelectTab(tab)
                            },
                            testTag = "pro_tab_${tab.name.lowercase(Locale.US)}"
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = neutralPillTint,
                            isDark = palette.isDark,
                            shadowRadius = 4.dp
                        )
                        .clickable(role = Role.Button, onClick = onToggleExpanded)
                        .testTag("pro_panel_collapse_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = if (isExpanded) "Collapse Pro controls" else "Expand Pro controls",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Live readouts strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProTelemetryBadge("ISO", if (settings.isoAuto) "AUTO" else "${settings.isoValue}", !settings.isoAuto)
                ProTelemetryBadge("SS", settings.formattedShutter(), !settings.shutterAuto)
                ProTelemetryBadge("EV", settings.formattedEv(), !settings.evAuto)
                ProTelemetryBadge("WB", settings.formattedWb(), !settings.wbAuto)
                ProTelemetryBadge("F", if (settings.focusMode == ProFocusMode.MF) "MF" else "AUTO", settings.focusMode == ProFocusMode.MF)
                ProTelemetryBadge("FMT", settings.captureFormat.label, settings.captureFormat == ProCaptureFormat.RAW_DNG)
                if (settings.intervalometerEnabled) {
                    ProTelemetryBadge("INT", "${settings.intervalSeconds}s×${settings.intervalShotCount}", true)
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
                ) + fadeOut(tween(140))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (slideInHorizontally(tween(200)) { it / 5 * dir } + fadeIn(tween(170))) togetherWith
                                (slideOutHorizontally(tween(170)) { -it / 5 * dir } + fadeOut(tween(130)))
                        },
                        label = "pro_controls_tab_transition"
                    ) { tab ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when (tab) {
                                ProControlTab.EXPOSURE -> ExposureTabContent(
                                    settings = settings,
                                    capabilities = capabilities,
                                    onUpdateSettings = onUpdateSettings
                                )

                                ProControlTab.FOCUS -> FocusTabContent(
                                    settings = settings,
                                    onUpdateSettings = onUpdateSettings,
                                    onMfDraggingChanged = onMfDraggingChanged
                                )

                                ProControlTab.COLOR -> WhiteBalanceTabContent(
                                    settings = settings,
                                    onUpdateSettings = onUpdateSettings
                                )

                                ProControlTab.ASSIST -> AssistTabContent(
                                    settings = settings,
                                    onUpdateSettings = onUpdateSettings
                                )

                                ProControlTab.CAPTURE -> CaptureTabContent(
                                    settings = settings,
                                    capabilities = capabilities,
                                    hasPresetC1 = hasPresetC1,
                                    hasPresetC2 = hasPresetC2,
                                    onUpdateSettings = onUpdateSettings,
                                    onSavePreset = onSavePreset,
                                    onLoadPreset = onLoadPreset,
                                    onResetPro = onResetPro
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExposureTabContent(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit
) {
    val isoMin = capabilities.isoRange.first.coerceAtLeast(1)
    val isoMax = capabilities.isoRange.last.coerceAtLeast(isoMin + 1)
    val minIsoLog = ln(isoMin.toDouble())
    val maxIsoLog = ln(isoMax.toDouble())
    val isoSpan = (maxIsoLog - minIsoLog).coerceAtLeast(0.01)
    val isoNorm = ((ln(settings.isoValue.coerceIn(isoMin, isoMax).toDouble()) - minIsoLog) / isoSpan)
        .toFloat()
        .coerceIn(0f, 1f)
    val isoStops = remember(capabilities) {
        scaleStopsForControl(ProCoreControl.ISO, capabilities)
    }

    // ISO Scroller + Auto Toggle (logarithmic across hardware ISO range)
    ProSliderRow(
        label = "ISO",
        valueText = if (settings.isoAuto) "AUTO" else settings.isoValue.toString(),
        normalizedValue = isoNorm,
        stops = isoStops,
        autoChecked = settings.isoAuto,
        onAutoToggle = {
            onUpdateSettings { it.copy(isoAuto = !it.isoAuto) }
        },
        onNormalizedChange = { norm ->
            val rawIso = kotlin.math.exp(minIsoLog + norm * isoSpan).roundToInt()
            val stepped = ((rawIso + 25) / 50 * 50).coerceIn(isoMin, isoMax)
            onUpdateSettings { it.copy(isoAuto = false, isoValue = stepped) }
        },
        sliderTestTag = "pro_iso_slider"
    )

    // Shutter Speed logarithmic scroller strictly clamped to hardware exposure time range
    val minNs = capabilities.shutterRangeNs.first.coerceAtLeast(1_000L).toDouble()
    val maxNs = capabilities.shutterRangeNs.last.coerceAtLeast(capabilities.shutterRangeNs.first + 1_000L).toDouble()
    val logMin = ln(minNs)
    val logMax = ln(maxNs)
    val shutterNorm = ((ln(settings.shutterSpeedNs.toDouble().coerceIn(minNs, maxNs)) - logMin) /
        (logMax - logMin).coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f)
    val shutterStops = remember(capabilities) {
        scaleStopsForControl(ProCoreControl.SHUTTER, capabilities)
    }

    ProSliderRow(
        label = "SS",
        valueText = settings.formattedShutterShort(),
        normalizedValue = shutterNorm,
        stops = shutterStops,
        autoChecked = settings.shutterAuto,
        onAutoToggle = {
            onUpdateSettings { it.copy(shutterAuto = !it.shutterAuto) }
        },
        onNormalizedChange = { norm ->
            val ns = Math.E.pow(logMin + norm * (logMax - logMin)).toLong()
                .coerceIn(minNs.toLong(), maxNs.toLong())
            onUpdateSettings { it.copy(shutterAuto = false, shutterSpeedNs = ns) }
        },
        sliderTestTag = "pro_shutter_slider"
    )

    // EV Compensation strictly clamped to device EV range + Auto toggle
    val minEv = capabilities.evRangeStops.start.coerceAtMost(-0.33f)
    val maxEv = capabilities.evRangeStops.endInclusive.coerceAtLeast(0.33f)
    val evSpan = (maxEv - minEv).coerceAtLeast(0.1f)
    val evNorm = (((if (settings.evAuto) 0f else settings.evCompensationStops.coerceIn(minEv, maxEv)) - minEv) / evSpan)
        .coerceIn(0f, 1f)
    val evStops = remember(capabilities) {
        scaleStopsForControl(ProCoreControl.EV, capabilities)
    }
    ProSliderRow(
        label = "EV",
        valueText = if (settings.evAuto) "AUTO" else settings.formattedEv(),
        normalizedValue = evNorm,
        stops = evStops,
        autoChecked = settings.evAuto,
        onAutoToggle = {
            onUpdateSettings {
                if (it.evAuto) it.copy(evAuto = false)
                else it.copy(evAuto = true, evCompensationStops = 0f)
            }
        },
        onNormalizedChange = { norm ->
            val rawEv = minEv + norm * evSpan
            val snapped = ((rawEv * 3f).roundToInt() / 3f).coerceIn(
                capabilities.evRangeStops.start,
                capabilities.evRangeStops.endInclusive
            )
            onUpdateSettings { it.copy(evAuto = false, evCompensationStops = snapped) }
        },
        sliderTestTag = "pro_ev_slider"
    )
}

@Composable
private fun FocusTabContent(
    settings: ProSettings,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onMfDraggingChanged: (Boolean) -> Unit
) {
    // Auto Focus vs Manual Focus toggle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("FOCUS")
        ProMiniChip(
            label = "AUTO",
            selected = settings.focusMode != ProFocusMode.MF,
            onClick = { onUpdateSettings { it.copy(focusMode = ProFocusMode.AF_S) } },
            testTag = "pro_focus_mode_auto"
        )
        ProMiniChip(
            label = "MF",
            selected = settings.focusMode == ProFocusMode.MF,
            onClick = { onUpdateSettings { it.copy(focusMode = ProFocusMode.MF) } },
            testTag = "pro_focus_mode_mf"
        )
    }

    // Manual Focus Infinity-to-Macro scroller
    val mfLabel = when {
        settings.focusMode != ProFocusMode.MF -> "AUTO"
        settings.manualFocusNormalized <= 0.05f -> "∞"
        settings.manualFocusNormalized >= 0.95f -> "MACRO"
        else -> settings.formattedFocusShort()
    }
    val mfStops = remember {
        scaleStopsForControl(ProCoreControl.MF, CameraHardwareCapabilities())
    }
    ProSliderRow(
        label = "MF",
        valueText = mfLabel,
        normalizedValue = settings.manualFocusNormalized.coerceIn(0f, 1f),
        stops = mfStops,
        autoChecked = settings.focusMode != ProFocusMode.MF,
        onAutoToggle = {
            onUpdateSettings {
                it.copy(
                    focusMode = if (it.focusMode == ProFocusMode.MF) ProFocusMode.AF_S else ProFocusMode.MF
                )
            }
        },
        onNormalizedChange = { norm ->
            onUpdateSettings {
                it.copy(
                    focusMode = ProFocusMode.MF,
                    manualFocusNormalized = norm.coerceIn(0f, 1f)
                )
            }
        },
        onDraggingChanged = onMfDraggingChanged,
        sliderTestTag = "pro_mf_slider"
    )
}

@Composable
private fun WhiteBalanceTabContent(
    settings: ProSettings,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit
) {
    // White Balance Auto + Kelvin Presets
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("WB")
        listOf(
            WbPreset.AUTO,
            WbPreset.DAYLIGHT,
            WbPreset.CLOUDY,
            WbPreset.TUNGSTEN,
            WbPreset.FLUORESCENT
        ).forEach { preset ->
            val selected = if (preset == WbPreset.AUTO) {
                settings.wbAuto
            } else {
                !settings.wbAuto && settings.wbPreset == preset
            }
            ProMiniChip(
                label = preset.label,
                selected = selected,
                onClick = {
                    onUpdateSettings {
                        if (preset == WbPreset.AUTO) {
                            it.copy(wbAuto = true, wbPreset = WbPreset.AUTO)
                        } else {
                            it.copy(wbAuto = false, wbPreset = preset, wbKelvin = preset.kelvin)
                        }
                    }
                },
                testTag = "pro_wb_${preset.name.lowercase(Locale.US)}"
            )
        }
    }

    // Manual Kelvin Scroller (2000K..8000K) + Auto Toggle
    val minK = ProSettings.MIN_WB_KELVIN.toFloat()
    val maxK = ProSettings.MAX_WB_KELVIN.toFloat()
    val wbNorm = ((settings.wbKelvin.toFloat().coerceIn(minK, maxK) - minK) / (maxK - minK)).coerceIn(0f, 1f)
    val wbStops = remember {
        scaleStopsForControl(ProCoreControl.WB, CameraHardwareCapabilities())
    }
    ProSliderRow(
        label = "KELVIN",
        valueText = if (settings.wbAuto) "AWB" else "${settings.wbKelvin}K",
        normalizedValue = wbNorm,
        stops = wbStops,
        autoChecked = settings.wbAuto,
        onAutoToggle = {
            onUpdateSettings {
                if (it.wbAuto) it.copy(wbAuto = false, wbPreset = WbPreset.CUSTOM)
                else it.copy(wbAuto = true, wbPreset = WbPreset.AUTO)
            }
        },
        onNormalizedChange = { norm ->
            val k = minK + norm * (maxK - minK)
            val stepped = ((k / 100f).roundToInt() * 100)
                .coerceIn(ProSettings.MIN_WB_KELVIN, ProSettings.MAX_WB_KELVIN)
            onUpdateSettings { it.copy(wbAuto = false, wbPreset = WbPreset.CUSTOM, wbKelvin = stepped) }
        },
        sliderTestTag = "pro_kelvin_slider"
    )
}

@Composable
private fun AssistTabContent(
    settings: ProSettings,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit
) {
    // Live Histogram Mode (Off / RGB / Luma)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("HIST")
        HistogramMode.entries.forEach { mode ->
            ProMiniChip(
                label = mode.label,
                selected = settings.histogramMode == mode,
                onClick = { onUpdateSettings { it.copy(histogramMode = mode) } },
                testTag = "pro_histogram_${mode.name.lowercase(Locale.US)}"
            )
        }
    }

    // Rule of Thirds Grid & Electronic Spirit Level
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("GRID")
        CompositionOverlay.entries.forEach { guide ->
            ProMiniChip(
                label = guide.label,
                selected = settings.compositionOverlay == guide,
                onClick = { onUpdateSettings { it.copy(compositionOverlay = guide) } },
                testTag = "pro_guide_${guide.name.lowercase(Locale.US)}"
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        ProRowLabel("LEVEL")
        ProMiniChip(
            label = if (settings.showSpiritLevel) "ON" else "OFF",
            selected = settings.showSpiritLevel,
            onClick = { onUpdateSettings { it.copy(showSpiritLevel = !it.showSpiritLevel) } },
            testTag = "pro_spirit_level_toggle"
        )
    }
}

@Composable
private fun CaptureTabContent(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    hasPresetC1: Boolean,
    hasPresetC2: Boolean,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onSavePreset: (Int) -> Unit,
    onLoadPreset: (Int) -> Unit,
    onResetPro: () -> Unit
) {
    // 2-Option Format Selector: JPEG or RAW
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("FORMAT")
        ProCaptureFormat.entries.forEach { fmt ->
            val label = if (fmt == ProCaptureFormat.RAW_DNG && !capabilities.supportsRawCapture) {
                "${fmt.label} (PNG)"
            } else {
                fmt.label
            }
            ProMiniChip(
                label = label,
                selected = settings.captureFormat == fmt,
                onClick = { onUpdateSettings { it.copy(captureFormat = fmt) } },
                testTag = "pro_format_${fmt.name.lowercase(Locale.US)}"
            )
        }
    }

    // Interval Shooting (Time-Lapse Timer)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("INTERVAL")
        ProMiniChip(
            label = if (settings.intervalometerEnabled) "ON" else "OFF",
            selected = settings.intervalometerEnabled,
            onClick = {
                onUpdateSettings { it.copy(intervalometerEnabled = !it.intervalometerEnabled) }
            },
            testTag = "pro_intervalometer_toggle"
        )
        AnimatedVisibility(
            visible = settings.intervalometerEnabled,
            enter = fadeIn(tween(160)) + expandHorizontally(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
            ),
            exit = fadeOut(tween(120)) + shrinkHorizontally(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
            )
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(2, 3, 5, 10).forEach { sec ->
                    ProMiniChip(
                        label = "${sec}s",
                        selected = settings.intervalSeconds == sec,
                        onClick = { onUpdateSettings { it.copy(intervalSeconds = sec) } }
                    )
                }
                listOf(3, 5, 10, 20).forEach { count ->
                    ProMiniChip(
                        label = "${count}×",
                        selected = settings.intervalShotCount == count,
                        onClick = { onUpdateSettings { it.copy(intervalShotCount = count) } }
                    )
                }
            }
        }
    }

    // Custom Presets (C1 / C2) Save & Recall + Reset
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("PRESET")
        ProMiniChip(
            label = if (hasPresetC1) "C1 ●" else "C1",
            selected = false,
            onClick = { onLoadPreset(1) },
            testTag = "pro_load_c1_button"
        )
        ProMiniChip(
            label = "SAVE C1",
            selected = false,
            onClick = { onSavePreset(1) },
            testTag = "pro_save_c1_button"
        )
        ProMiniChip(
            label = if (hasPresetC2) "C2 ●" else "C2",
            selected = false,
            onClick = { onLoadPreset(2) },
            testTag = "pro_load_c2_button"
        )
        ProMiniChip(
            label = "SAVE C2",
            selected = false,
            onClick = { onSavePreset(2) },
            testTag = "pro_save_c2_button"
        )
        val palette = LocalRetCamPalette.current
        val resetTint = if (palette.isDark) {
            Color(0xFF2C2E35).copy(alpha = 0.84f)
        } else {
            Color(0xFFFDFCFA).copy(alpha = 0.88f)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .retCamLiquidGlass(
                    shape = CircleShape,
                    tint = resetTint,
                    isDark = palette.isDark,
                    shadowRadius = 4.dp
                )
                .clickable(role = Role.Button, onClick = onResetPro)
                .padding(horizontal = 9.dp, vertical = 4.5.dp)
                .testTag("pro_reset_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset Pro Mode",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "RESET",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProSliderRow(
    label: String,
    valueText: String,
    normalizedValue: Float,
    stops: List<DialStop>,
    autoChecked: Boolean? = null,
    autoLabel: String = "A",
    onAutoToggle: (() -> Unit)? = null,
    onNormalizedChange: (Float) -> Unit,
    onDraggingChanged: (Boolean) -> Unit = {},
    sliderTestTag: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 42.dp, max = 54.dp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        if (autoChecked != null && onAutoToggle != null) {
            ProMiniChip(
                label = autoLabel,
                selected = autoChecked,
                onClick = onAutoToggle
            )
        }

        GraduatedHardwareScaleDial(
            normalizedValue = normalizedValue,
            centerLabel = valueText,
            stops = stops,
            accentColor = if (autoChecked == true) palette.accentAmber.copy(alpha = 0.80f) else LedAmber,
            onScrub = onNormalizedChange,
            onDoubleTap = { onAutoToggle?.invoke() },
            onDraggingChanged = onDraggingChanged,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .then(if (sliderTestTag != null) Modifier.testTag(sliderTestTag) else Modifier)
        )
    }
}

@Composable
private fun ProRowLabel(text: String) {
    Text(
        text = text,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(end = 2.dp)
    )
}

@Composable
private fun ProTelemetryBadge(
    key: String,
    value: String,
    isManual: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val valueColor by animateColorAsState(
        targetValue = if (isManual) palette.accentAmber else colorScheme.onSurface,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_telemetry_value_color"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = key,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.5.sp,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ProMiniChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    dotColor: Color? = null,
    testTag: String? = null
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "pro_mini_chip_scale"
    )
    val glassTint by animateColorAsState(
        targetValue = when {
            selected -> palette.accentAmber.copy(alpha = 0.90f)
            palette.isDark -> Color(0xFF2C2E35).copy(alpha = 0.82f)
            else -> Color(0xFFFDFCFA).copy(alpha = 0.88f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_mini_chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) PureWhite else palette.settingsInk,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_mini_chip_text"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = glassTint,
                isDark = if (selected) false else palette.isDark,
                accentRimColor = if (selected) palette.accentAmber else null,
                shadowRadius = if (isPressed) 2.dp else if (selected) 6.dp else 4.dp,
                shadowAlpha = if (selected) 0.24f else if (palette.isDark) 0.30f else 0.10f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
