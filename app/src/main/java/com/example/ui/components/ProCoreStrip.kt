package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.HistogramData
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
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Framed RGB / Luminance live histogram positioned in the Pro Mode top camera bar,
 * matching the crisp cream/light-gray rounded graph card with vertical gridlines.
 */
@Composable
fun ProTopBarHistogram(
    data: HistogramData,
    mode: HistogramMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 74.dp,
    height: Dp = 40.dp
) {
    val palette = LocalRetCamPalette.current
    val bgColor = if (palette.isDark) Color(0xFF202227) else Color(0xFFE8E3D7)
    val borderColor = if (palette.isDark) Color(0xFF9EA2AA) else Color(0xFF2B2B2F)
    val gridColor = if (palette.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.10f)

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .border(1.1.dp, borderColor, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Live histogram: ${mode.label}. Tap to cycle mode." }
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("pro_top_bar_histogram")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle vertical quarter gridlines matching the camera histogram meter
            for (i in 1..3) {
                val gx = w * (i / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1f
                )
            }

            if (mode == HistogramMode.OFF) return@Canvas

            fun drawCurve(bins: FloatArray, strokeColor: Color, fillColor: Color) {
                val count = bins.size
                if (count < 2) return
                val stepX = w / (count - 1).toFloat()

                val fillPath = Path().apply {
                    moveTo(0f, h)
                    for (i in 0 until count) {
                        val x = i * stepX
                        val y = h - (bins[i].coerceIn(0f, 1f) * h * 0.90f)
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(fillPath, color = fillColor)

                val linePath = Path().apply {
                    for (i in 0 until count) {
                        val x = i * stepX
                        val y = h - (bins[i].coerceIn(0f, 1f) * h * 0.90f)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(linePath, color = strokeColor, style = Stroke(width = 1.35f, cap = StrokeCap.Round))
            }

            if (mode == HistogramMode.RGB) {
                drawCurve(data.blue, Color(0xFF3B82F6), Color(0xFF3B82F6).copy(alpha = 0.20f))
                drawCurve(data.green, Color(0xFF22C55E), Color(0xFF22C55E).copy(alpha = 0.20f))
                drawCurve(data.red, Color(0xFFEF4444), Color(0xFFEF4444).copy(alpha = 0.22f))
            } else {
                val lumaColor = if (palette.isDark) PureWhite else Color(0xFF232327)
                drawCurve(data.luma, lumaColor, lumaColor.copy(alpha = 0.24f))
            }
        }
    }
}

/**
 * Sleek dark charcoal Pro Mode control strip sitting directly below the viewfinder:
 * - 5 Core Controls: ISO, SHUTTER, EV, MF, WB (each with independent Auto toggle)
 * - Fine horizontal tick-slider with amber center needle & tactile haptic detents
 * - Compact per-setting AUTO toggle pill + Assists/Tools button for Peaking, Level, Metering, AEB/Intervalometer, LUTs
 */
@Composable
fun ProCoreControlStrip(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    selectedControl: ProCoreControl,
    onSelectControl: (ProCoreControl) -> Unit,
    onToggleAuto: (ProCoreControl) -> Unit,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onMfDraggingChanged: (Boolean) -> Unit,
    onOpenProTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val isSelectedAuto = settings.isCoreControlAuto(selectedControl)
    val currentNormalized = remember(settings, capabilities, selectedControl) {
        normalizedValueForControl(selectedControl, settings, capabilities)
    }

    val hasActiveExtraAssist = settings.intervalometerEnabled ||
        settings.captureFormat == ProCaptureFormat.RAW_DNG

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pro_core_control_strip")
    ) {
        val isNarrow = maxWidth < 360.dp
        val labelFontSize = if (isNarrow) 8.5.sp else 9.5.sp
        val valueFontSize = if (isNarrow) 11.5.sp else 13.sp
        val horizontalPad = if (isNarrow) 8.dp else 12.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Five Core Pro Readout Columns: ISO | SHUTTER | EV | MF | WB
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProCoreControl.entries.forEach { control ->
                    val isSelected = control == selectedControl
                    val isAuto = settings.isCoreControlAuto(control)
                    val valueText = settings.formattedCoreValue(control)
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) LedAmber else Color(0xFF96969E),
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        label = "pro_col_label_${control.name}"
                    )
                    val valueColor by animateColorAsState(
                        targetValue = when {
                            isSelected && !isAuto -> PureWhite
                            isSelected && isAuto -> LedAmber
                            !isAuto -> PureWhite.copy(alpha = 0.92f)
                            else -> Color(0xFFB5B5BD)
                        },
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        label = "pro_col_val_${control.name}"
                    )
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (isSelected) 18.dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                        label = "pro_col_indicator_w_${control.name}"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isSelected) {
                                    // Tapping an already-selected column toggles its per-setting Auto mode
                                    onToggleAuto(control)
                                } else {
                                    onSelectControl(control)
                                }
                            }
                            .padding(horizontal = 2.dp, vertical = 3.dp)
                            .testTag("pro_core_col_${control.name.lowercase()}")
                    ) {
                        Text(
                            text = control.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = labelFontSize,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = if (isNarrow) 0.3.sp else 0.6.sp,
                            color = labelColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = valueText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = valueFontSize,
                            fontWeight = FontWeight.Bold,
                            color = valueColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .width(indicatorWidth)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(LedAmber)
                        )
                    }
                }
            }

        // 2. Per-Setting AUTO pill + Fine Horizontal Precision Tick-Slider + Assists/Tools button
        val autoInteraction = remember { MutableInteractionSource() }
        val autoPressed by autoInteraction.collectIsPressedAsState()
        val autoScale by animateFloatAsState(
            targetValue = if (autoPressed) 0.93f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
            label = "pro_auto_scale"
        )
        val autoBg by animateColorAsState(
            targetValue = if (isSelectedAuto) LedAmber else Color(0xFF2B2B30),
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "pro_auto_bg"
        )
        val autoBorder by animateColorAsState(
            targetValue = if (isSelectedAuto) LedAmber else Color(0xFF42424A),
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "pro_auto_border"
        )
        val autoText by animateColorAsState(
            targetValue = if (isSelectedAuto) Color(0xFF1A1A1C) else Color(0xFFD0D0D8),
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "pro_auto_text"
        )

        val toolsInteraction = remember { MutableInteractionSource() }
        val toolsPressed by toolsInteraction.collectIsPressedAsState()
        val toolsScale by animateFloatAsState(
            targetValue = if (toolsPressed) 0.93f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
            label = "pro_tools_scale"
        )
        val toolsBg by animateColorAsState(
            targetValue = if (hasActiveExtraAssist) Color(0xFF2F2A1F) else Color(0xFF2B2B30),
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "pro_tools_bg"
        )
        val toolsBorder by animateColorAsState(
            targetValue = if (hasActiveExtraAssist) LedAmber.copy(alpha = 0.7f) else Color(0xFF42424A),
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "pro_tools_border"
        )
        val toolsTint by animateColorAsState(
            targetValue = if (hasActiveExtraAssist) LedAmber else Color(0xFFD0D0D8),
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "pro_tools_tint"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Independent per-setting AUTO toggle for the currently selected control
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = autoBg,
                modifier = Modifier
                    .height(30.dp)
                    .graphicsLayer {
                        scaleX = autoScale
                        scaleY = autoScale
                    }
                    .border(
                        width = 1.dp,
                        color = autoBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(
                        interactionSource = autoInteraction,
                        indication = null
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleAuto(selectedControl)
                    }
                    .testTag("pro_core_auto_toggle")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 9.dp)
                ) {
                    Text(
                        text = "AUTO",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                        color = autoText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Fine horizontal precision tick-slider (directly matching the mockup's graduated ruler)
            ProPrecisionTickSlider(
                normalizedValue = currentNormalized,
                isAuto = isSelectedAuto,
                onScrub = { newNorm ->
                    applyNormalizedControlValue(
                        control = selectedControl,
                        normalized = newNorm,
                        capabilities = capabilities,
                        onUpdateSettings = onUpdateSettings
                    )
                },
                onDraggingChanged = { dragging ->
                    if (selectedControl == ProCoreControl.MF) {
                        onMfDraggingChanged(dragging)
                    } else if (!dragging) {
                        onMfDraggingChanged(false)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
            )

            // Compact Assists / Pro Tools trigger (Peaking, Level, Metering, Lock, Zebra, AEB/Intervalometer, LUTs)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = toolsBg,
                modifier = Modifier
                    .height(30.dp)
                    .graphicsLayer {
                        scaleX = toolsScale
                        scaleY = toolsScale
                    }
                    .border(
                        width = 1.dp,
                        color = toolsBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(
                        interactionSource = toolsInteraction,
                        indication = null
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenProTools()
                    }
                    .testTag("pro_tools_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Pro mode assists and tools",
                        tint = toolsTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun ProPrecisionTickSlider(
    normalizedValue: Float,
    isAuto: Boolean,
    onScrub: (Float) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var widthPx by remember { mutableFloatStateOf(1f) }
    var lastDetent by remember { mutableIntStateOf((normalizedValue * 36f).roundToInt()) }
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnDragChanged by rememberUpdatedState(onDraggingChanged)
    val latestNorm by rememberUpdatedState(normalizedValue)

    fun dispatchNorm(raw: Float) {
        val clamped = raw.coerceIn(0f, 1f)
        val detent = (clamped * 36f).roundToInt()
        if (detent != lastDetent) {
            lastDetent = detent
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        latestOnScrub(clamped)
    }

    Box(
        modifier = modifier
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    dispatchNorm(offset.x / widthPx)
                }
            }
            .pointerInput(Unit) {
                var workingNorm = latestNorm
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        workingNorm = (startOffset.x / widthPx).coerceIn(0f, 1f)
                        latestOnDragChanged(true)
                        dispatchNorm(workingNorm)
                    },
                    onDragEnd = { latestOnDragChanged(false) },
                    onDragCancel = { latestOnDragChanged(false) },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        workingNorm = (workingNorm + dragAmount / widthPx).coerceIn(0f, 1f)
                        dispatchNorm(workingNorm)
                    }
                )
            }
            .testTag("pro_precision_tick_slider"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseY = h * 0.86f
            val totalTicks = 45
            val stepX = w / (totalTicks - 1).toFloat()

            for (i in 0 until totalTicks) {
                val x = i * stepX
                val isMajor = i % 5 == 0
                val distFromCenter = abs((i / (totalTicks - 1).toFloat()) - 0.5f) * 2f
                val edgeFade = (1f - (distFromCenter * distFromCenter * 0.72f)).coerceIn(0.15f, 1f)
                val tickHeight = if (isMajor) h * 0.44f else h * 0.24f

                drawLine(
                    color = PureWhite.copy(alpha = (if (isMajor) 0.78f else 0.44f) * edgeFade),
                    start = Offset(x, baseY - tickHeight),
                    end = Offset(x, baseY),
                    strokeWidth = if (isMajor) 2.2f else 1.4f,
                    cap = StrokeCap.Round
                )
            }

            // Active amber indicator needle
            val needleX = (normalizedValue.coerceIn(0f, 1f) * w)
            val needleColor = if (isAuto) LedAmber.copy(alpha = 0.58f) else LedAmber
            drawLine(
                color = needleColor,
                start = Offset(needleX, h * 0.14f),
                end = Offset(needleX, baseY + 1f),
                strokeWidth = 3.8f,
                cap = StrokeCap.Round
            )
            // Soft warm halo around needle
            drawLine(
                color = needleColor.copy(alpha = 0.26f),
                start = Offset(needleX, h * 0.14f),
                end = Offset(needleX, baseY + 1f),
                strokeWidth = 9f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun normalizedValueForControl(
    control: ProCoreControl,
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities
): Float {
    return when (control) {
        ProCoreControl.ISO -> {
            val isoMin = capabilities.isoRange.first.coerceAtLeast(1)
            val isoMax = capabilities.isoRange.last.coerceAtLeast(isoMin + 1)
            val minLog = ln(isoMin.toDouble())
            val maxLog = ln(isoMax.toDouble())
            val span = (maxLog - minLog).coerceAtLeast(0.01)
            val currentLog = ln(settings.isoValue.coerceIn(isoMin, isoMax).toDouble())
            ((currentLog - minLog) / span).toFloat().coerceIn(0f, 1f)
        }

        ProCoreControl.SHUTTER -> {
            val sMin = capabilities.shutterRangeNs.first.coerceAtLeast(1_000L)
            val sMax = capabilities.shutterRangeNs.last.coerceAtLeast(sMin + 1_000L)
            val minLog = ln(sMin.toDouble())
            val maxLog = ln(sMax.toDouble())
            val span = (maxLog - minLog).coerceAtLeast(0.01)
            val currentLog = ln(settings.shutterSpeedNs.coerceIn(sMin, sMax).toDouble())
            ((currentLog - minLog) / span).toFloat().coerceIn(0f, 1f)
        }

        ProCoreControl.EV -> {
            val minEv = capabilities.evRangeStops.start.coerceAtMost(-0.33f)
            val maxEv = capabilities.evRangeStops.endInclusive.coerceAtLeast(0.33f)
            val value = if (settings.evAuto) 0f else settings.evCompensationStops.coerceIn(minEv, maxEv)
            ((value - minEv) / (maxEv - minEv)).coerceIn(0f, 1f)
        }

        ProCoreControl.MF -> {
            settings.manualFocusNormalized.coerceIn(0f, 1f)
        }

        ProCoreControl.WB -> {
            ((settings.wbKelvin.coerceIn(ProSettings.MIN_WB_KELVIN, ProSettings.MAX_WB_KELVIN) -
                ProSettings.MIN_WB_KELVIN.toFloat()) /
                (ProSettings.MAX_WB_KELVIN - ProSettings.MIN_WB_KELVIN).toFloat()).coerceIn(0f, 1f)
        }
    }
}

private fun applyNormalizedControlValue(
    control: ProCoreControl,
    normalized: Float,
    capabilities: CameraHardwareCapabilities,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit
) {
    val t = normalized.coerceIn(0f, 1f)
    when (control) {
        ProCoreControl.ISO -> {
            val isoMin = capabilities.isoRange.first.coerceAtLeast(1)
            val isoMax = capabilities.isoRange.last.coerceAtLeast(isoMin + 1)
            val minLog = ln(isoMin.toDouble())
            val maxLog = ln(isoMax.toDouble())
            val rawIso = kotlin.math.exp(minLog + t * (maxLog - minLog)).roundToInt()
            val stepped = ((rawIso + 25) / 50 * 50).coerceIn(isoMin, isoMax)
            onUpdateSettings { it.copy(isoAuto = false, isoValue = stepped) }
        }

        ProCoreControl.SHUTTER -> {
            val sMin = capabilities.shutterRangeNs.first.coerceAtLeast(1_000L)
            val sMax = capabilities.shutterRangeNs.last.coerceAtLeast(sMin + 1_000L)
            val minLog = ln(sMin.toDouble())
            val maxLog = ln(sMax.toDouble())
            val ns = kotlin.math.exp(minLog + t * (maxLog - minLog)).toLong()
                .coerceIn(sMin, sMax)
            onUpdateSettings { it.copy(shutterAuto = false, shutterSpeedNs = ns) }
        }

        ProCoreControl.EV -> {
            val minEv = capabilities.evRangeStops.start.coerceAtMost(-0.33f)
            val maxEv = capabilities.evRangeStops.endInclusive.coerceAtLeast(0.33f)
            val rawEv = minEv + t * (maxEv - minEv)
            val snappedEv = ((rawEv * 3f).roundToInt() / 3f).coerceIn(
                capabilities.evRangeStops.start,
                capabilities.evRangeStops.endInclusive
            )
            onUpdateSettings { it.copy(evAuto = false, evCompensationStops = snappedEv) }
        }

        ProCoreControl.MF -> {
            onUpdateSettings {
                it.copy(
                    focusMode = ProFocusMode.MF,
                    manualFocusNormalized = t
                )
            }
        }

        ProCoreControl.WB -> {
            val span = (ProSettings.MAX_WB_KELVIN - ProSettings.MIN_WB_KELVIN).toFloat()
            val kelvin = ((ProSettings.MIN_WB_KELVIN + t * span) / 100f).roundToInt() * 100
            onUpdateSettings {
                it.copy(
                    wbAuto = false,
                    wbPreset = WbPreset.CUSTOM,
                    wbKelvin = kelvin.coerceIn(ProSettings.MIN_WB_KELVIN, ProSettings.MAX_WB_KELVIN)
                )
            }
        }
    }
}

/**
 * Clean modal bottom sheet housing all advanced Pro Mode assists & controls
 * (Focus Peaking, Spirit Level, Metering Modes, AE/AF Lock, Zebra Stripes, Composition Guides,
 * Intervalometer, AEB, Physical Lens/Aperture, Color Profiles & .cube LUTs, C1/C2 Presets).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProToolsBottomSheet(
    visible: Boolean,
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    selectedTab: ProControlTab,
    hasPresetC1: Boolean,
    hasPresetC2: Boolean,
    onSelectTab: (ProControlTab) -> Unit,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onMfDraggingChanged: (Boolean) -> Unit,
    onSelectPhysicalLens: (String?) -> Unit,
    onImportCubeLut: () -> Unit,
    onClearCubeLut: () -> Unit,
    onSavePreset: (Int) -> Unit,
    onLoadPreset: (Int) -> Unit,
    onResetPro: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var shouldComposeSheet by remember { mutableStateOf(visible) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            isDismissing = false
            shouldComposeSheet = true
        } else if (shouldComposeSheet) {
            try {
                sheetState.hide()
            } finally {
                if (!visible) {
                    shouldComposeSheet = false
                    isDismissing = false
                }
            }
        }
    }

    if (!shouldComposeSheet) return

    fun animateDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            try {
                sheetState.hide()
            } finally {
                shouldComposeSheet = false
                isDismissing = false
                onDismiss()
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = {
            shouldComposeSheet = false
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = colorScheme.background,
        contentColor = colorScheme.onBackground,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "PRO ASSISTS & CONTROLS",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            ProControlsPanel(
                settings = settings,
                capabilities = capabilities,
                selectedTab = selectedTab,
                isExpanded = true,
                hasPresetC1 = hasPresetC1,
                hasPresetC2 = hasPresetC2,
                onSelectTab = onSelectTab,
                onToggleExpanded = ::animateDismiss,
                onUpdateSettings = onUpdateSettings,
                onMfDraggingChanged = onMfDraggingChanged,
                onSelectPhysicalLens = onSelectPhysicalLens,
                onImportCubeLut = onImportCubeLut,
                onClearCubeLut = onClearCubeLut,
                onSavePreset = onSavePreset,
                onLoadPreset = onLoadPreset,
                onResetPro = onResetPro
            )
        }
    }
}
