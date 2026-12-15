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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.CompositionOverlay
import com.example.data.model.HistogramMode
import com.example.data.model.ProCaptureFormat
import com.example.data.model.ProControlTab
import com.example.data.model.ProFocusMode
import com.example.data.model.ProSettings
import com.example.data.model.WbPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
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

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp))
            .testTag("pro_controls_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top bar: 5 compact Pro tabs + collapse chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant)
                        .clickable(onClick = onToggleExpanded)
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
    val isoMin = capabilities.isoRange.first.coerceAtLeast(1).toFloat()
    val isoMax = capabilities.isoRange.last.coerceAtLeast(capabilities.isoRange.first + 1).toFloat()

    // ISO Slider + Auto Toggle (strictly clamped to hardware ISO range)
    ProSliderRow(
        label = "ISO",
        valueText = if (settings.isoAuto) "AUTO" else settings.isoValue.toString(),
        value = settings.isoValue.toFloat().coerceIn(isoMin, isoMax),
        range = isoMin..isoMax,
        autoChecked = settings.isoAuto,
        onAutoToggle = {
            onUpdateSettings { it.copy(isoAuto = !it.isoAuto) }
        },
        onValueChange = { v ->
            val stepped = ((v / 25f).roundToInt() * 25).coerceIn(isoMin.toInt(), isoMax.toInt())
            onUpdateSettings { it.copy(isoAuto = false, isoValue = stepped) }
        },
        sliderTestTag = "pro_iso_slider"
    )

    // Shutter Speed logarithmic slider strictly clamped to hardware exposure time range
    val minNs = capabilities.shutterRangeNs.first.coerceAtLeast(1_000L).toDouble()
    val maxNs = capabilities.shutterRangeNs.last.coerceAtLeast(capabilities.shutterRangeNs.first + 1_000L).toDouble()
    val logMin = ln(minNs)
    val logMax = ln(maxNs)
    val shutterNorm = ((ln(settings.shutterSpeedNs.toDouble().coerceIn(minNs, maxNs)) - logMin) /
        (logMax - logMin).coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f)

    ProSliderRow(
        label = "SS",
        valueText = settings.formattedShutter(),
        value = shutterNorm,
        range = 0f..1f,
        autoChecked = settings.shutterAuto,
        onAutoToggle = {
            onUpdateSettings { it.copy(shutterAuto = !it.shutterAuto) }
        },
        onValueChange = { norm ->
            val ns = Math.E.pow(logMin + norm * (logMax - logMin)).toLong()
                .coerceIn(minNs.toLong(), maxNs.toLong())
            onUpdateSettings { it.copy(shutterAuto = false, shutterSpeedNs = ns) }
        },
        sliderTestTag = "pro_shutter_slider"
    )

    // EV Compensation strictly clamped to device EV range + Auto toggle
    val minEv = capabilities.evRangeStops.start.coerceAtMost(-0.33f)
    val maxEv = capabilities.evRangeStops.endInclusive.coerceAtLeast(0.33f)
    ProSliderRow(
        label = "EV",
        valueText = if (settings.evAuto) "AUTO" else "${settings.formattedEv()} EV",
        value = if (settings.evAuto) 0f else settings.evCompensationStops.coerceIn(minEv, maxEv),
        range = minEv..maxEv,
        autoChecked = settings.evAuto,
        onAutoToggle = {
            onUpdateSettings {
                if (it.evAuto) it.copy(evAuto = false)
                else it.copy(evAuto = true, evCompensationStops = 0f)
            }
        },
        onValueChange = { ev ->
            val snapped = ((ev * 3f).roundToInt() / 3f).coerceIn(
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

    // Manual Focus Infinity-to-Macro slider
    val mfLabel = when {
        settings.focusMode != ProFocusMode.MF -> "AUTO"
        settings.manualFocusNormalized <= 0.05f -> "∞"
        settings.manualFocusNormalized >= 0.95f -> "MACRO"
        else -> "${(settings.manualFocusNormalized * 100).roundToInt()}%"
    }
    ProSliderRow(
        label = "MF",
        valueText = mfLabel,
        value = settings.manualFocusNormalized.coerceIn(0f, 1f),
        range = 0f..1f,
        autoChecked = settings.focusMode != ProFocusMode.MF,
        onAutoToggle = {
            onUpdateSettings {
                it.copy(
                    focusMode = if (it.focusMode == ProFocusMode.MF) ProFocusMode.AF_S else ProFocusMode.MF
                )
            }
        },
        onValueChange = { norm ->
            onMfDraggingChanged(true)
            onUpdateSettings {
                it.copy(
                    focusMode = ProFocusMode.MF,
                    manualFocusNormalized = norm.coerceIn(0f, 1f)
                )
            }
        },
        onValueChangeFinished = {
            onMfDraggingChanged(false)
        },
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

    // Manual Kelvin Slider (2000K..8000K) + Auto Toggle
    ProSliderRow(
        label = "KELVIN",
        valueText = if (settings.wbAuto) "AWB" else "${settings.wbKelvin}K",
        value = settings.wbKelvin.toFloat().coerceIn(
            ProSettings.MIN_WB_KELVIN.toFloat(),
            ProSettings.MAX_WB_KELVIN.toFloat()
        ),
        range = ProSettings.MIN_WB_KELVIN.toFloat()..ProSettings.MAX_WB_KELVIN.toFloat(),
        autoChecked = settings.wbAuto,
        onAutoToggle = {
            onUpdateSettings {
                if (it.wbAuto) it.copy(wbAuto = false, wbPreset = WbPreset.CUSTOM)
                else it.copy(wbAuto = true, wbPreset = WbPreset.AUTO)
            }
        },
        onValueChange = { k ->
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
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onResetPro)
                .testTag("pro_reset_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    autoChecked: Boolean? = null,
    autoLabel: String = "A",
    onAutoToggle: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    sliderTestTag: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 42.dp, max = 56.dp),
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

        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = palette.accentAmber,
                activeTrackColor = palette.accentAmber,
                inactiveTrackColor = colorScheme.surfaceVariant
            ),
            modifier = Modifier
                .weight(1f)
                .then(if (sliderTestTag != null) Modifier.testTag(sliderTestTag) else Modifier)
        )

        Text(
            text = valueText,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            modifier = Modifier.widthIn(min = 46.dp, max = 64.dp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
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
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "pro_mini_chip_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) palette.accentAmber else colorScheme.surfaceVariant,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_mini_chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onSecondary else colorScheme.onSurface,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_mini_chip_text"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
