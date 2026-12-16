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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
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
import java.util.Locale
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
    height: Dp = 40.dp,
    hudGlassStyle: Boolean = false
) {
    val palette = LocalRetCamPalette.current
    val bgColor = when {
        hudGlassStyle -> Color(0xFF101216).copy(alpha = 0.42f)
        palette.isDark -> Color(0xFF202227)
        else -> Color(0xFFE8E3D7)
    }
    val borderColor = when {
        hudGlassStyle -> Color.White.copy(alpha = 0.28f)
        palette.isDark -> Color(0xFF9EA2AA)
        else -> Color(0xFF2B2B2F)
    }
    val gridColor = if (hudGlassStyle || palette.isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(if (hudGlassStyle) 9.dp else 7.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(if (hudGlassStyle) 9.dp else 7.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Live histogram: ${mode.label}. Tap to cycle mode." }
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("pro_top_bar_histogram")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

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

            if (hudGlassStyle) {
                if (mode == HistogramMode.RGB) {
                    drawCurve(data.blue, Color(0xFF60A5FA).copy(alpha = 0.85f), Color(0xFF3B82F6).copy(alpha = 0.16f))
                    drawCurve(data.green, Color(0xFF4ADE80).copy(alpha = 0.85f), Color(0xFF22C55E).copy(alpha = 0.16f))
                    drawCurve(data.red, Color(0xFFF87171).copy(alpha = 0.88f), Color(0xFFEF4444).copy(alpha = 0.16f))
                    drawCurve(data.luma, PureWhite.copy(alpha = 0.92f), PureWhite.copy(alpha = 0.28f))
                } else {
                    drawCurve(data.luma, PureWhite.copy(alpha = 0.95f), PureWhite.copy(alpha = 0.34f))
                }
            } else if (mode == HistogramMode.RGB) {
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
 * Sleek dark charcoal Pro Mode Liquid Glass control strip inside the dark viewfinder bay:
 * - 5 Liquid Glass parameter pills: ISO, SHUTTER, EV, MF, WB (each with independent Auto toggle)
 * - Flanking row above the seam: AUTO/Tools on left + compact single-layer LED counter on right,
 *   leaving the center clear for the seam-straddling [ProCoreSeamDial].
 */
@Composable
fun ProCoreControlStrip(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    selectedControl: ProCoreControl,
    remainingShots: Int,
    shotFlickerTriggerId: Long,
    shotCounterDesc: String,
    onShotCounterClick: () -> Unit,
    onSelectControl: (ProCoreControl) -> Unit,
    onToggleAuto: (ProCoreControl) -> Unit,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onMfDraggingChanged: (Boolean) -> Unit,
    onOpenProTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val isSelectedAuto = settings.isCoreControlAuto(selectedControl)
    val hasActiveExtraAssist = settings.intervalometerEnabled ||
        settings.captureFormat == ProCaptureFormat.RAW_DNG

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pro_core_control_strip")
    ) {
        val isVeryNarrow = maxWidth < 340.dp
        val isNarrow = maxWidth < 370.dp
        val pillLabelSize = if (isNarrow) 10.sp else 11.sp
        val horizontalPad = if (isNarrow) 10.dp else 14.dp
        val centerSpacerWidth = when {
            isVeryNarrow -> 150.dp
            isNarrow -> 162.dp
            else -> 184.dp
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. Five Liquid Glass Parameter Pills: ISO | SHUTTER | EV | MF | WB
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProCoreControl.entries.forEach { control ->
                    val isSelected = control == selectedControl
                    val isAuto = settings.isCoreControlAuto(control)
                    val interaction = remember { MutableInteractionSource() }
                    val isPressed by interaction.collectIsPressedAsState()
                    val pillScale by animateFloatAsState(
                        targetValue = if (isPressed) 0.93f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                        label = "pro_pill_scale_${control.name}"
                    )
                    val pillTint by animateColorAsState(
                        targetValue = when {
                            isSelected -> Color(0xFF4B301E).copy(alpha = 0.88f)
                            else -> Color(0xFF282A30).copy(alpha = 0.80f)
                        },
                        animationSpec = LiquidGlassSpringSpecColor,
                        label = "pro_pill_tint_${control.name}"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) PureWhite else Color(0xFFD0D2DA),
                        animationSpec = LiquidGlassSpringSpecColor,
                        label = "pro_pill_text_${control.name}"
                    )

                    val weightVal = if (control == ProCoreControl.SHUTTER) 1.32f else 0.92f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(weightVal)
                            .height(31.dp)
                            .graphicsLayer {
                                scaleX = pillScale
                                scaleY = pillScale
                            }
                            .retCamLiquidGlass(
                                shape = CircleShape,
                                tint = pillTint,
                                isDark = true,
                                accentRimColor = if (isSelected) Color(0xFFE87A3E) else null,
                                shadowRadius = if (isPressed) 2.dp else 6.dp,
                                shadowAlpha = 0.32f,
                                highlightAlpha = if (isSelected) 0.65f else 0.44f
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isSelected) {
                                    onToggleAuto(control)
                                } else {
                                    onSelectControl(control)
                                }
                            }
                            .padding(horizontal = 4.dp)
                            .testTag("pro_core_col_${control.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (!isAuto) {
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(LedAmber)
                                )
                            }
                            Text(
                                text = control.label,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = pillLabelSize,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.3.sp,
                                color = textColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // 2. Flanking Row inside the dark bay right above the seam:
            // AUTO/Tools (left) + open center bay for seam-straddling dial + Single-Layer 8 LED Counter (right)
            val autoInteraction = remember { MutableInteractionSource() }
            val autoPressed by autoInteraction.collectIsPressedAsState()
            val autoScale by animateFloatAsState(
                targetValue = if (autoPressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                label = "pro_auto_scale"
            )
            val autoBg by animateColorAsState(
                targetValue = if (isSelectedAuto) {
                    Color(0xFFE87A3E).copy(alpha = 0.88f)
                } else {
                    Color(0xFF282A30).copy(alpha = 0.82f)
                },
                animationSpec = LiquidGlassSpringSpecColor,
                label = "pro_auto_bg"
            )
            val autoText by animateColorAsState(
                targetValue = if (isSelectedAuto) PureWhite else Color(0xFFD5D7DE),
                animationSpec = LiquidGlassSpringSpecColor,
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
                targetValue = if (hasActiveExtraAssist) {
                    Color(0xFF4B301E).copy(alpha = 0.88f)
                } else {
                    Color(0xFF282A30).copy(alpha = 0.82f)
                },
                animationSpec = LiquidGlassSpringSpecColor,
                label = "pro_tools_bg"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 3.dp)
                    .height(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left slot: AUTO pill + compact Tune button
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(28.dp)
                            .graphicsLayer {
                                scaleX = autoScale
                                scaleY = autoScale
                            }
                            .retCamLiquidGlass(
                                shape = CircleShape,
                                tint = autoBg,
                                isDark = !isSelectedAuto,
                                accentRimColor = if (isSelectedAuto) Color(0xFFE87A3E) else null,
                                shadowRadius = if (autoPressed) 2.dp else 5.dp,
                                shadowAlpha = 0.28f
                            )
                            .clickable(
                                interactionSource = autoInteraction,
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleAuto(selectedControl)
                            }
                            .padding(horizontal = 9.dp)
                            .testTag("pro_core_auto_toggle")
                    ) {
                        Text(
                            text = "AUTO",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            color = autoText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                scaleX = toolsScale
                                scaleY = toolsScale
                            }
                            .retCamLiquidGlass(
                                shape = CircleShape,
                                tint = toolsBg,
                                isDark = true,
                                accentRimColor = if (hasActiveExtraAssist) Color(0xFFE87A3E) else null,
                                shadowRadius = if (toolsPressed) 2.dp else 5.dp,
                                shadowAlpha = 0.28f
                            )
                            .clickable(
                                interactionSource = toolsInteraction,
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenProTools()
                            }
                            .testTag("pro_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Pro mode assists and tools",
                            tint = if (hasActiveExtraAssist) LedAmber else Color(0xFFE2E4EC),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(centerSpacerWidth))

                // Right slot: Compact Single-Layer 8 LED Counter (48.dp touch target centered in 32.dp visual slot)
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(
                                constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                            )
                            val slotH = 32.dp.roundToPx()
                            layout(placeable.width, slotH) {
                                placeable.placeRelative(0, (slotH - placeable.height) / 2)
                            }
                        }
                    ) {
                        SevenSegmentLedCounter(
                            count = remainingShots,
                            flickerTriggerId = shotFlickerTriggerId,
                            contentDesc = shotCounterDesc,
                            compactSingleLayer = true,
                            onClick = onShotCounterClick
                        )
                    }
                }
            }
        }
    }
}

/**
 * Standalone Pro Mode scroller wheel designed to straddle the horizontal seam between the matte
 * dark charcoal viewfinder bay and the warm off-white lower camera deck.
 */
@Composable
fun ProCoreSeamDial(
    settings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    selectedControl: ProCoreControl,
    onToggleAuto: (ProCoreControl) -> Unit,
    onUpdateSettings: ((ProSettings) -> ProSettings) -> Unit,
    onMfDraggingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val isSelectedAuto = settings.isCoreControlAuto(selectedControl)
    val currentNormalized = remember(settings, capabilities, selectedControl) {
        normalizedValueForControl(selectedControl, settings, capabilities)
    }
    val dialStops = remember(selectedControl, capabilities) {
        scaleStopsForControl(selectedControl, capabilities)
    }
    val centerDisplayLabel = remember(selectedControl, settings, isSelectedAuto) {
        if (isSelectedAuto) {
            "AUTO"
        } else {
            when (selectedControl) {
                ProCoreControl.ISO -> "${settings.isoValue}"
                ProCoreControl.SHUTTER -> settings.formattedShutterShort()
                ProCoreControl.EV -> settings.formattedEv()
                ProCoreControl.MF -> settings.formattedFocusShort()
                ProCoreControl.WB -> "${settings.wbKelvin}K"
            }
        }
    }

    GraduatedHardwareScaleDial(
        normalizedValue = currentNormalized,
        centerLabel = centerDisplayLabel,
        stops = dialStops,
        accentColor = if (isSelectedAuto) Color(0xFFE87A3E).copy(alpha = 0.78f) else LedAmber,
        onScrub = { newNorm ->
            applyNormalizedControlValue(
                control = selectedControl,
                normalized = newNorm,
                capabilities = capabilities,
                onUpdateSettings = onUpdateSettings
            )
        },
        onDoubleTap = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onToggleAuto(selectedControl)
        },
        onDraggingChanged = { dragging ->
            if (selectedControl == ProCoreControl.MF) {
                onMfDraggingChanged(dragging)
            } else if (!dragging) {
                onMfDraggingChanged(false)
            }
        },
        modifier = modifier.testTag("pro_precision_tick_slider")
    )
}

/**
 * Anchor stop along a [GraduatedHardwareScaleDial] ruler (`norm` in `0f..1f`, or slightly outside
 * for decorative end references such as `0.5x` on the Zoom wheel).
 */
data class DialStop(
    val norm: Float,
    val label: String
)

/**
 * Fixed-center Liquid Glass lens & fixed vertical amber indicator stick over a horizontally
 * scrolling graduated tick + numeric label track, used across Zoom, ISO, Shutter, EV, MF, and WB.
 */
@Composable
fun GraduatedHardwareScaleDial(
    normalizedValue: Float,
    centerLabel: String,
    stops: List<DialStop>,
    accentColor: Color,
    onScrub: (Float) -> Unit,
    onDoubleTap: () -> Unit,
    onDraggingChanged: (Boolean) -> Unit = {},
    indicatorColor: Color = LedAmber,
    trackSpanMultiplier: Float = 1.95f,
    clampTicksToBounds: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val tiltState = LocalLiquidGlassTilt.current
    var widthPx by remember { mutableFloatStateOf(1f) }
    var lastDetent by remember { mutableIntStateOf((normalizedValue * 32f).roundToInt()) }
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val latestOnDragChanged by rememberUpdatedState(onDraggingChanged)
    val latestNorm by rememberUpdatedState(normalizedValue)

    // Ruler travel span in pixels so adjacent stops frame comfortably beside the center lens
    val trackSpanPx = (widthPx * trackSpanMultiplier).coerceAtLeast(160f)

    fun dispatchNorm(raw: Float) {
        val clamped = raw.coerceIn(0f, 1f)
        val detent = (clamped * 32f).roundToInt()
        if (detent != lastDetent) {
            lastDetent = detent
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        latestOnScrub(clamped)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(
                elevation = 7.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.34f),
                clip = false
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E0F13), Color(0xFF16181D), Color(0xFF111216))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.08f))
                ),
                shape = CircleShape
            )
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(trackSpanPx) {
                detectTapGestures(
                    onTap = { offset ->
                        val deltaNorm = (offset.x - widthPx * 0.5f) / trackSpanPx
                        dispatchNorm(latestNorm + deltaNorm)
                    },
                    onDoubleTap = {
                        latestOnDoubleTap()
                    }
                )
            }
            .pointerInput(trackSpanPx) {
                var workingNorm = latestNorm
                detectHorizontalDragGestures(
                    onDragStart = {
                        workingNorm = latestNorm
                        latestOnDragChanged(true)
                    },
                    onDragEnd = { latestOnDragChanged(false) },
                    onDragCancel = { latestOnDragChanged(false) },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        // Dragging left moves the ruler left, bringing higher stops under the fixed center lens
                        workingNorm = (workingNorm - dragAmount / trackSpanPx).coerceIn(0f, 1f)
                        dispatchNorm(workingNorm)
                    }
                )
            }
    ) {
        // 1. Scrolling tick marks & dots track (visible cleanly through the fixed glass lens)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerX = w * 0.5f
            val dotY = h * 0.72f
            val currentNorm = normalizedValue.coerceIn(0f, 1f)
            val halfW = (w * 0.48f).coerceAtLeast(1f)

            // Subtle minor dots every 0.025 normalized steps
            val step = 0.025f
            var r = if (clampTicksToBounds) 0f else -0.25f
            val maxR = if (clampTicksToBounds) 1.001f else 1.251f
            var idx = 0
            while (r <= maxR) {
                val x = centerX + (r - currentNorm) * trackSpanPx
                if (x in 4f..(w - 4f)) {
                    val edgeFactor = (1f - (abs(x - centerX) / halfW).pow(1.6f)).coerceIn(0.08f, 1f)
                    val isMajorTick = idx % 4 == 0
                    if (isMajorTick) {
                        val tickH = 4.5.dp.toPx()
                        drawLine(
                            color = PureWhite.copy(alpha = 0.72f * edgeFactor),
                            start = Offset(x, dotY - tickH * 0.5f),
                            end = Offset(x, dotY + tickH * 0.5f),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawCircle(
                            color = PureWhite.copy(alpha = 0.46f * edgeFactor),
                            radius = 1.1.dp.toPx(),
                            center = Offset(x, dotY)
                        )
                    }
                }
                r += step
                idx++
            }

            // Extra crisp major tick bar right at each DialStop anchor
            stops.forEach { stop ->
                val x = centerX + (stop.norm - currentNorm) * trackSpanPx
                if (x in 4f..(w - 4f)) {
                    val edgeFactor = (1f - (abs(x - centerX) / halfW).pow(1.6f)).coerceIn(0.10f, 1f)
                    val tickH = 6.5.dp.toPx()
                    drawLine(
                        color = PureWhite.copy(alpha = 0.86f * edgeFactor),
                        start = Offset(x, dotY - tickH * 0.55f),
                        end = Offset(x, dotY + tickH * 0.45f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 2. Scrolling numeric/stop labels positioned in upper track outside the center readout zone
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val totalW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val centerX = totalW * 0.5f
            val currentNorm = normalizedValue.coerceIn(0f, 1f)
            val hideRadiusPx = totalW * 0.22f
            val edgeFadeStart = totalW * 0.26f
            val edgeFadeEnd = totalW * 0.48f

            stops.forEach { stop ->
                val x = centerX + (stop.norm - currentNorm) * trackSpanPx
                val distFromCenter = abs(x - centerX)
                if (distFromCenter > hideRadiusPx && x in 8f..(totalW - 8f)) {
                    val centerClearAlpha = ((distFromCenter - hideRadiusPx) / (totalW * 0.08f)).coerceIn(0f, 1f)
                    val edgeAlpha = (1f - ((distFromCenter - edgeFadeStart) / (edgeFadeEnd - edgeFadeStart).coerceAtLeast(1f))).coerceIn(0f, 1f)
                    val labelAlpha = (centerClearAlpha * edgeAlpha * 0.72f).coerceIn(0f, 0.72f)
                    if (labelAlpha > 0.03f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(top = 6.dp)
                                .graphicsLayer {
                                    translationX = x - 22.dp.toPx()
                                    alpha = labelAlpha
                                }
                                .width(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stop.label,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFD2D5DF),
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // 3. FIXED centered frosted Liquid Glass lens bubble + FIXED vertical amber center stick
        Box(
            modifier = Modifier
                .width(86.dp)
                .height(40.dp)
                .clip(CircleShape)
        ) {
            // Clear-centered optical Liquid Glass lens overlay (so scrolling ticks remain visible underneath!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val outline = CircleShape.createOutline(size, layoutDirection, this)
                val topSheenH = h * 0.46f

                // Subtle translucent glass tint (light refraction edge, clear center)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.04f),
                            Color.White.copy(alpha = 0.14f)
                        ),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = w * 0.56f
                    )
                )
                // Upper curved specular lens gloss
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.26f),
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = topSheenH
                    ),
                    size = androidx.compose.ui.geometry.Size(w, topSheenH)
                )
                // Lower inner caustic bounce
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.14f)
                        ),
                        startY = h * 0.72f,
                        endY = h
                    ),
                    topLeft = Offset(0f, h * 0.72f),
                    size = androidx.compose.ui.geometry.Size(w, h * 0.28f)
                )

                // FIXED vertical amber center indicator stick rising from the bottom edge
                val stickTop = h * 0.44f
                val stickBottom = h - 2.dp.toPx()
                drawLine(
                    color = indicatorColor.copy(alpha = 0.34f),
                    start = Offset(w * 0.5f, stickTop),
                    end = Offset(w * 0.5f, stickBottom),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = indicatorColor,
                    start = Offset(w * 0.5f, stickTop),
                    end = Offset(w * 0.5f, stickBottom),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Gyroscope-reactive crisp 1.dp specular glass lens rim
                val tilt = tiltState.value
                val halfW = w * 0.5f
                val halfH = h * 0.5f
                val halfDiag = kotlin.math.hypot(halfW, halfH).coerceAtLeast(1f)
                val vx = (tilt.x * 0.90f).coerceIn(-1f, 1f)
                val vy = (tilt.y * 0.85f - 0.38f).coerceIn(-1f, 1f)
                val vLen = kotlin.math.hypot(vx, vy).coerceAtLeast(0.01f)
                val ux = vx / vLen
                val uy = vy / vLen
                drawOutline(
                    outline = outline,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.88f),
                            Color.White.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.48f)
                        ),
                        start = Offset(halfW + ux * halfDiag, halfH + uy * halfDiag),
                        end = Offset(halfW - ux * halfDiag, halfH - uy * halfDiag)
                    ),
                    style = Stroke(width = 1.9.dp.toPx())
                )
            }

            // Crisp active value readout anchored in the top half of the fixed center glass lens
            Text(
                text = centerLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 5.dp)
            )
        }
    }
}

fun scaleStopsForControl(
    control: ProCoreControl,
    capabilities: CameraHardwareCapabilities
): List<DialStop> {
    return when (control) {
        ProCoreControl.ISO -> {
            val isoMin = capabilities.isoRange.first.coerceAtLeast(1)
            val isoMax = capabilities.isoRange.last.coerceAtLeast(isoMin + 1)
            val minLog = ln(isoMin.toDouble())
            val maxLog = ln(isoMax.toDouble())
            val span = (maxLog - minLog).coerceAtLeast(0.01)
            listOf(50, 100, 200, 400, 800, 1600, 3200, 6400)
                .filter { it in isoMin..isoMax }
                .ifEmpty { listOf(isoMin, isoMax) }
                .map { iso ->
                    val norm = ((ln(iso.toDouble()) - minLog) / span).toFloat().coerceIn(0f, 1f)
                    DialStop(norm, "$iso")
                }
        }

        ProCoreControl.SHUTTER -> {
            val sMin = capabilities.shutterRangeNs.first.coerceAtLeast(1_000L)
            val sMax = capabilities.shutterRangeNs.last.coerceAtLeast(sMin + 1_000L)
            val minLog = ln(sMin.toDouble())
            val maxLog = ln(sMax.toDouble())
            val span = (maxLog - minLog).coerceAtLeast(0.01)
            val candidates = listOf(
                500_000L to "1/2000",
                2_000_000L to "1/500",
                8_000_000L to "1/125",
                33_333_333L to "1/30",
                125_000_000L to "1/8",
                500_000_000L to "0.5\"",
                1_000_000_000L to "1\""
            ).filter { it.first in sMin..sMax }
            candidates.ifEmpty {
                listOf(sMin to "FAST", sMax to "SLOW")
            }.map { (ns, label) ->
                val norm = ((ln(ns.toDouble()) - minLog) / span).toFloat().coerceIn(0f, 1f)
                DialStop(norm, label)
            }
        }

        ProCoreControl.EV -> {
            val minEv = capabilities.evRangeStops.start.coerceAtMost(-0.33f)
            val maxEv = capabilities.evRangeStops.endInclusive.coerceAtLeast(0.33f)
            val span = (maxEv - minEv).coerceAtLeast(0.1f)
            listOf(-2f, -1f, 0f, 1f, 2f)
                .filter { it in minEv..maxEv }
                .map { ev ->
                    val norm = ((ev - minEv) / span).coerceIn(0f, 1f)
                    val label = when {
                        abs(ev) < 0.05f -> "0.0"
                        ev > 0f -> String.format(Locale.US, "+%.0f", ev)
                        else -> String.format(Locale.US, "%.0f", ev)
                    }
                    DialStop(norm, label)
                }
        }

        ProCoreControl.MF -> listOf(
            DialStop(0f, "∞"),
            DialStop(0.25f, "2M"),
            DialStop(0.50f, "1M"),
            DialStop(0.75f, "0.4M"),
            DialStop(1f, "MACRO")
        )

        ProCoreControl.WB -> {
            val minK = ProSettings.MIN_WB_KELVIN.toFloat()
            val span = (ProSettings.MAX_WB_KELVIN - ProSettings.MIN_WB_KELVIN).toFloat()
            listOf(2500, 3200, 4500, 5500, 6500, 7500).map { k ->
                DialStop(((k - minK) / span).coerceIn(0f, 1f), "${k}K")
            }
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
