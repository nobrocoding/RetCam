package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.CompositionOverlay
import com.example.data.model.FocusPeakingColor
import com.example.data.model.HistogramMode
import com.example.data.model.ProCaptureFormat
import com.example.data.model.ProColorProfile
import com.example.data.model.ProControlTab
import com.example.data.model.ProFocusMode
import com.example.data.model.ProMeteringMode
import com.example.data.model.ProSettings
import com.example.data.model.WbPreset
import com.example.data.model.ZebraMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.ReadyLed
import com.example.ui.theme.ShutterRed
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Compact, tactile Pro Mode manual control deck integrated directly inside the camera body
 * so the live viewfinder stays visible while adjusting Camera2Interop hardware controls.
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

            // Live readouts strip (visible even when collapsed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProTelemetryBadge("ISO", if (settings.isoAuto) "AUTO" else "${settings.isoValue}", !settings.isoAuto)
                ProTelemetryBadge("SS", settings.formattedShutter(), !settings.shutterAuto)
                ProTelemetryBadge("EV", settings.formattedEv(), kotlin.math.abs(settings.evCompensationStops) > 0.05f)
                ProTelemetryBadge("WB", settings.formattedWb(), !settings.wbAuto)
                ProTelemetryBadge("F", settings.focusMode.shortLabel, settings.focusMode == ProFocusMode.MF)
                if (settings.captureFormat != ProCaptureFormat.JPEG) {
                    ProTelemetryBadge("FMT", settings.captureFormat.label, true)
                }
                if (settings.aebEnabled) ProTelemetryBadge("AEB", "±${settings.aebStepEv}", true)
                if (settings.intervalometerEnabled) {
                    ProTelemetryBadge("INT", "${settings.intervalSeconds}s×${settings.intervalShotCount}", true)
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (selectedTab) {
                        ProControlTab.EXPOSURE -> ExposureTabContent(
                            settings = settings,
                            capabilities = capabilities,
                            onUpdateSettings = onUpdateSettings
                        )

                        ProControlTab.FOCUS -> FocusTabContent(
                            settings = settings,
                            capabilities = capabilities,
                            onUpdateSettings = onUpdateSettings,
                            onMfDraggingChanged = onMfDraggingChanged,
                            onSelectPhysicalLens = onSelectPhysicalLens
                        )

                        ProControlTab.COLOR -> ColorTabContent(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onImportCubeLut = onImportCubeLut,
                            onClearCubeLut = onClearCubeLut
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

@Composable
private fun ExposureTabContent(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit
) {
    val isoMin = capabilities.isoRange.first.coerceAtMost(50).toFloat()
    val isoMax = capabilities.isoRange.last.coerceAtLeast(6400).toFloat()

    // ISO Slider + Auto Toggle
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

    // Shutter Speed logarithmic slider (1/8000s .. 30s) + Auto Toggle
    val minNs = capabilities.shutterRangeNs.first.coerceAtLeast(125_000L).toDouble()
    val maxNs = capabilities.shutterRangeNs.last.coerceAtLeast(30_000_000_000L).toDouble()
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

    // EV Compensation (-3.0 .. +3.0 in 1/3-stop steps)
    ProSliderRow(
        label = "EV",
        valueText = "${settings.formattedEv()} EV",
        value = settings.evCompensationStops.coerceIn(-3f, 3f),
        range = -3f..3f,
        steps = 17, // 18 intervals of 1/3 stop
        autoChecked = kotlin.math.abs(settings.evCompensationStops) < 0.05f,
        autoLabel = "0.0",
        onAutoToggle = {
            onUpdateSettings { it.copy(evCompensationStops = 0f) }
        },
        onValueChange = { ev ->
            val snapped = (ev * 3f).roundToInt() / 3f
            onUpdateSettings { it.copy(evCompensationStops = snapped.coerceIn(-3f, 3f)) }
        },
        sliderTestTag = "pro_ev_slider"
    )

    // Physical Aperture control if supported by device hardware
    if (capabilities.availableApertures.size > 1) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProRowLabel("APERTURE")
            ProMiniChip(
                label = "AUTO",
                selected = settings.selectedAperture == null,
                onClick = { onUpdateSettings { it.copy(selectedAperture = null) } }
            )
            capabilities.availableApertures.forEach { fStop ->
                ProMiniChip(
                    label = String.format(Locale.US, "f/%.1f", fStop),
                    selected = settings.selectedAperture == fStop,
                    onClick = { onUpdateSettings { it.copy(selectedAperture = fStop) } }
                )
            }
        }
    } else if (capabilities.availableApertures.size == 1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ProRowLabel("APERTURE")
            Text(
                text = String.format(Locale.US, "f/%.1f (Fixed Hardware)", capabilities.availableApertures.first()),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FocusTabContent(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onMfDraggingChanged: (Boolean) -> Unit,
    onSelectPhysicalLens: (String?) -> Unit
) {
    // Focus Mode (AF-C / AF-S / MF) + Loupe Assist Toggle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("MODE")
        ProFocusMode.entries.forEach { mode ->
            ProMiniChip(
                label = mode.shortLabel,
                selected = settings.focusMode == mode,
                onClick = { onUpdateSettings { it.copy(focusMode = mode) } },
                testTag = "pro_focus_mode_${mode.name.lowercase(Locale.US)}"
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        ProMiniChip(
            label = if (settings.focusLoupeEnabled) {
                String.format(Locale.US, "LOUPE %.0f×", settings.focusLoupeZoom)
            } else {
                "LOUPE OFF"
            },
            selected = settings.focusLoupeEnabled,
            onClick = {
                onUpdateSettings { s ->
                    when {
                        !s.focusLoupeEnabled -> s.copy(focusLoupeEnabled = true, focusLoupeZoom = 2f)
                        s.focusLoupeZoom < 2.8f -> s.copy(focusLoupeZoom = 3f)
                        s.focusLoupeZoom < 3.8f -> s.copy(focusLoupeZoom = 4f)
                        else -> s.copy(focusLoupeEnabled = false)
                    }
                }
            },
            testTag = "pro_focus_loupe_toggle"
        )
    }

    // Manual Focus Macro-to-Infinity slider (activates loupe while dragging!)
    val mfLabel = when {
        settings.focusMode != ProFocusMode.MF -> settings.focusMode.shortLabel
        settings.manualFocusNormalized <= 0.05f -> "∞"
        settings.manualFocusNormalized >= 0.95f -> "MACRO"
        else -> "${(settings.manualFocusNormalized * 100).roundToInt()}%"
    }
    ProSliderRow(
        label = "MF",
        valueText = mfLabel,
        value = settings.manualFocusNormalized,
        range = 0f..1f,
        onValueChange = { norm ->
            onMfDraggingChanged(true)
            onUpdateSettings {
                it.copy(
                    focusMode = ProFocusMode.MF,
                    manualFocusNormalized = norm
                )
            }
        },
        onValueChangeFinished = {
            onMfDraggingChanged(false)
        },
        sliderTestTag = "pro_mf_slider"
    )

    // Focus Peaking Color Selector
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("PEAK")
        FocusPeakingColor.entries.forEach { peaking ->
            val dotColor = when (peaking) {
                FocusPeakingColor.OFF -> null
                FocusPeakingColor.RED -> ShutterRed
                FocusPeakingColor.YELLOW -> Color(0xFFFACC15)
                FocusPeakingColor.GREEN -> ReadyLed
            }
            ProMiniChip(
                label = peaking.label,
                selected = settings.focusPeakingColor == peaking,
                dotColor = dotColor,
                onClick = { onUpdateSettings { it.copy(focusPeakingColor = peaking) } },
                testTag = "pro_peaking_${peaking.name.lowercase(Locale.US)}"
            )
        }
    }

    // Explicit Physical Lens Switcher (UW / Wide / Tele)
    if (capabilities.physicalLenses.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProRowLabel("LENS")
            capabilities.physicalLenses.forEach { lens ->
                val isSelected = settings.selectedPhysicalLensId == lens.cameraId ||
                    (settings.selectedPhysicalLensId == null && capabilities.activeCameraId == lens.cameraId)
                ProMiniChip(
                    label = lens.label,
                    selected = isSelected,
                    onClick = { onSelectPhysicalLens(lens.cameraId) },
                    testTag = "pro_lens_${lens.cameraId}"
                )
            }
        }
    }
}

@Composable
private fun ColorTabContent(
    settings: ProSettings,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onImportCubeLut: () -> Unit,
    onClearCubeLut: () -> Unit
) {
    // White Balance Presets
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

    // Kelvin Slider (2000K..8000K)
    ProSliderRow(
        label = "KELVIN",
        valueText = if (settings.wbAuto) "AWB" else "${settings.wbKelvin}K",
        value = settings.wbKelvin.toFloat().coerceIn(2000f, 8000f),
        range = 2000f..8000f,
        onValueChange = { k ->
            val stepped = ((k / 100f).roundToInt() * 100).coerceIn(2000, 8000)
            onUpdateSettings { it.copy(wbAuto = false, wbPreset = WbPreset.CUSTOM, wbKelvin = stepped) }
        },
        sliderTestTag = "pro_kelvin_slider"
    )

    // Green–Magenta Tint Shift Slider
    ProSliderRow(
        label = "TINT",
        valueText = when {
            settings.tintShift < -0.04f -> "G${(settings.tintShift * 100).roundToInt()}"
            settings.tintShift > 0.04f -> "M+${(settings.tintShift * 100).roundToInt()}"
            else -> "0"
        },
        value = settings.tintShift,
        range = -1f..1f,
        onValueChange = { t -> onUpdateSettings { it.copy(tintShift = t) } },
        sliderTestTag = "pro_tint_slider"
    )

    // Color Profile + Custom .cube LUT Picker
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("LOOK")
        ProColorProfile.entries.forEach { profile ->
            ProMiniChip(
                label = profile.label,
                selected = settings.colorProfile == profile,
                onClick = { onUpdateSettings { it.copy(colorProfile = profile) } },
                testTag = "pro_profile_${profile.name.lowercase(Locale.US)}"
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        if (settings.customLutName != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = LocalRetCamPalette.current.accentAmber.copy(alpha = 0.2f),
                modifier = Modifier
                    .border(1.dp, LocalRetCamPalette.current.accentAmber, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onClearCubeLut)
                    .testTag("pro_clear_lut_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = settings.customLutName,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LocalRetCamPalette.current.accentAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove custom LUT",
                        tint = LocalRetCamPalette.current.accentAmber,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onImportCubeLut)
                    .testTag("pro_import_lut_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = ".CUBE LUT",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    // Contrast / Saturation / Sharpness compact fine-tune sliders
    ProSliderRow(
        label = "CON",
        valueText = "${(settings.contrastAdjust * 100).roundToInt()}",
        value = settings.contrastAdjust,
        range = -1f..1f,
        onValueChange = { c -> onUpdateSettings { it.copy(contrastAdjust = c) } }
    )
    ProSliderRow(
        label = "SAT",
        valueText = "${(settings.saturationAdjust * 100).roundToInt()}",
        value = settings.saturationAdjust,
        range = -1f..1f,
        onValueChange = { s -> onUpdateSettings { it.copy(saturationAdjust = s) } }
    )
    ProSliderRow(
        label = "SHARP",
        valueText = "${(settings.sharpnessAdjust * 100).roundToInt()}",
        value = settings.sharpnessAdjust,
        range = -1f..1f,
        onValueChange = { sh -> onUpdateSettings { it.copy(sharpnessAdjust = sh) } }
    )
}

@Composable
private fun AssistTabContent(
    settings: ProSettings,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit
) {
    // Metering Modes + AE/AF Lock Controls
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("METER")
        ProMeteringMode.entries.forEach { mode ->
            ProMiniChip(
                label = mode.label,
                selected = settings.meteringMode == mode,
                onClick = { onUpdateSettings { it.copy(meteringMode = mode) } },
                testTag = "pro_meter_${mode.name.lowercase(Locale.US)}"
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        ProMiniChip(
            label = "AE-L",
            selected = settings.aeLocked,
            onClick = { onUpdateSettings { it.copy(aeLocked = !it.aeLocked) } },
            testTag = "pro_ae_lock_button"
        )
        ProMiniChip(
            label = "AF-L",
            selected = settings.afLocked,
            onClick = { onUpdateSettings { it.copy(afLocked = !it.afLocked) } },
            testTag = "pro_af_lock_button"
        )
        ProMiniChip(
            label = "AE+AF",
            selected = settings.aeLocked && settings.afLocked,
            onClick = {
                onUpdateSettings {
                    val lockBoth = !(it.aeLocked && it.afLocked)
                    it.copy(aeLocked = lockBoth, afLocked = lockBoth)
                }
            },
            testTag = "pro_ae_af_lock_button"
        )
    }

    // Live Histogram & Zebra Stripes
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
        Spacer(modifier = Modifier.width(4.dp))
        ProRowLabel("ZEBRA")
        ZebraMode.entries.forEach { z ->
            ProMiniChip(
                label = z.label,
                selected = settings.zebraMode == z,
                onClick = { onUpdateSettings { it.copy(zebraMode = z) } },
                testTag = "pro_zebra_${z.name.lowercase(Locale.US)}"
            )
        }
    }

    // Composition Overlays & Electronic Spirit Level
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("GUIDE")
        CompositionOverlay.entries.forEach { guide ->
            ProMiniChip(
                label = guide.label,
                selected = settings.compositionOverlay == guide,
                onClick = { onUpdateSettings { it.copy(compositionOverlay = guide) } },
                testTag = "pro_guide_${guide.name.lowercase(Locale.US)}"
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        ProMiniChip(
            label = "LEVEL",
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
    // RAW / JPEG / HEIF / RAW+JPEG Format Selector
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("FORMAT")
        ProCaptureFormat.entries.forEach { fmt ->
            val rawRequested = fmt == ProCaptureFormat.RAW_DNG || fmt == ProCaptureFormat.RAW_PLUS_JPEG
            val label = if (rawRequested && !capabilities.supportsRawCapture) "${fmt.label}*" else fmt.label
            ProMiniChip(
                label = label,
                selected = settings.captureFormat == fmt,
                onClick = { onUpdateSettings { it.copy(captureFormat = fmt) } },
                testTag = "pro_format_${fmt.name.lowercase(Locale.US)}"
            )
        }
    }

    // AEB Multi-Exposure Bracketing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("AEB")
        ProMiniChip(
            label = if (settings.aebEnabled) "ON (3×)" else "OFF",
            selected = settings.aebEnabled,
            onClick = {
                onUpdateSettings {
                    val enable = !it.aebEnabled
                    it.copy(
                        aebEnabled = enable,
                        intervalometerEnabled = if (enable) false else it.intervalometerEnabled
                    )
                }
            },
            testTag = "pro_aeb_toggle"
        )
        if (settings.aebEnabled) {
            listOf(0.33f to "±0.3", 0.67f to "±0.7", 1.0f to "±1.0", 2.0f to "±2.0").forEach { (step, txt) ->
                ProMiniChip(
                    label = txt,
                    selected = kotlin.math.abs(settings.aebStepEv - step) < 0.05f,
                    onClick = { onUpdateSettings { it.copy(aebStepEv = step) } }
                )
            }
        }
    }

    // Intervalometer (Time-Lapse Timer)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProRowLabel("TIMER")
        ProMiniChip(
            label = if (settings.intervalometerEnabled) "ON" else "OFF",
            selected = settings.intervalometerEnabled,
            onClick = {
                onUpdateSettings {
                    val enable = !it.intervalometerEnabled
                    it.copy(
                        intervalometerEnabled = enable,
                        aebEnabled = if (enable) false else it.aebEnabled
                    )
                }
            },
            testTag = "pro_intervalometer_toggle"
        )
        if (settings.intervalometerEnabled) {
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
            .height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp),
            maxLines = 1,
            softWrap = false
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
            modifier = Modifier.width(48.dp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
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
            color = if (isManual) palette.accentAmber else colorScheme.onSurface,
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

    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) palette.accentAmber else colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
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
                color = if (selected) colorScheme.onSecondary else colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
