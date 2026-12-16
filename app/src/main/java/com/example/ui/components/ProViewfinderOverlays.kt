package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AspectFormat
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.HistogramData
import com.example.data.model.HistogramMode
import com.example.data.model.LevelOrientation
import com.example.data.model.ProAutomationState
import com.example.data.model.ProCaptureFormat
import com.example.data.model.ProFocusMode
import com.example.data.model.ProSettings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LedAmber
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ReadyLed
import com.example.ui.theme.RetCamWarmAmber
import com.example.ui.theme.ShutterRed
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Live Pro Mode viewfinder HUD overlays matching the Liquid Glass render:
 * - Tinted frosted Liquid Glass HUD card anchored at the bottom of the viewfinder
 *   (live histogram, RAW/JPG, Aspect Ratio, Focal/Aperture/Focus, ISO, Shutter)
 * - Intervalometer / AEB progress pill when active
 */
@Composable
fun ProViewfinderOverlays(
    zoomRatio: Float,
    aspectFormat: AspectFormat,
    proSettings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    histogramData: HistogramData,
    levelOrientation: LevelOrientation,
    focusLoupeActive: Boolean,
    automationState: ProAutomationState?,
    onCycleHistogramMode: () -> Unit,
    onCycleCaptureFormat: () -> Unit,
    onCycleAspectFormat: () -> Unit,
    onCycleFocusMode: () -> Unit,
    onCyclePhysicalLens: () -> Unit,
    onUpdateSpotMeter: (Float, Float) -> Unit,
    onStopAutomation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLens = capabilities.physicalLenses.firstOrNull {
        it.cameraId == (proSettings.selectedPhysicalLensId ?: capabilities.activeCameraId)
    }
    val equivalentMm = ((activeLens?.zoomEquivalent ?: 1f) * 26f * zoomRatio)
        .roundToInt()
        .coerceIn(13, 400)
    val apertureLabel = capabilities.availableApertures.firstOrNull()?.let { fNum ->
        String.format(Locale.US, "F%.1f", fNum)
    } ?: proSettings.focusMode.shortLabel

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Tinted Frosted Liquid Glass HUD Card anchored cleanly inside bottom of viewfinder
        ProViewfinderGlassHudCard(
            histogramData = histogramData,
            histogramMode = proSettings.histogramMode,
            captureFormat = proSettings.captureFormat,
            aspectFormat = aspectFormat,
            equivalentMm = equivalentMm,
            apertureOrFocusLabel = apertureLabel,
            isMf = proSettings.focusMode == ProFocusMode.MF,
            isoLabel = if (proSettings.isoAuto) "ISO AUTO" else "ISO ${proSettings.isoValue}",
            shutterLabel = proSettings.formattedShutterShort(),
            onCycleHistogramMode = onCycleHistogramMode,
            onCycleCaptureFormat = onCycleCaptureFormat,
            onCycleAspectFormat = onCycleAspectFormat,
            onCycleFocusOrLens = onCycleFocusMode,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        )

        // 2. Intervalometer / AEB Live Progress + Stop Control
        AnimatedVisibility(
            visible = automationState != null,
            enter = fadeIn(tween(160)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp, start = 24.dp, end = 24.dp)
        ) {
            automationState?.let { activeAutomation ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.76f),
                    modifier = Modifier
                        .border(1.dp, ShutterRed.copy(alpha = 0.9f), RoundedCornerShape(50))
                        .testTag("pro_automation_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 11.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val countdownSuffix = if (activeAutomation.nextShotCountdownSec > 0) {
                            " · ${activeAutomation.nextShotCountdownSec}s"
                        } else {
                            ""
                        }
                        Text(
                            text = "${activeAutomation.modeLabel} ${activeAutomation.currentShot}/${activeAutomation.totalShots}$countdownSuffix",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(ShutterRed)
                                .clickable(onClick = onStopAutomation)
                                .testTag("pro_automation_stop_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop capture sequence",
                                tint = PureWhite,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProViewfinderGlassHudCard(
    histogramData: HistogramData,
    histogramMode: HistogramMode,
    captureFormat: ProCaptureFormat,
    aspectFormat: AspectFormat,
    equivalentMm: Int,
    apertureOrFocusLabel: String,
    isMf: Boolean,
    isoLabel: String,
    shutterLabel: String,
    onCycleHistogramMode: () -> Unit,
    onCycleCaptureFormat: () -> Unit,
    onCycleAspectFormat: () -> Unit,
    onCycleFocusOrLens: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRaw = captureFormat == ProCaptureFormat.RAW_DNG
    Row(
        modifier = modifier
            .retCamLiquidGlass(
                shape = RoundedCornerShape(16.dp),
                tint = Color(0xFF1A1C21).copy(alpha = 0.56f),
                isDark = true,
                shadowRadius = 8.dp,
                shadowAlpha = 0.34f,
                highlightAlpha = 0.56f
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("pro_viewfinder_hud_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left: Live Histogram framed inside frosted mini-window
        ProTopBarHistogram(
            data = histogramData,
            mode = histogramMode,
            onClick = onCycleHistogramMode,
            width = 78.dp,
            height = 42.dp,
            hudGlassStyle = true
        )

        // Middle-Left: RAW/JPG + Focal Length
        Column(
            modifier = Modifier.weight(0.95f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = captureFormat.label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isRaw) RetCamWarmAmber else PureWhite,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(role = Role.Button, onClick = onCycleCaptureFormat)
                    .padding(horizontal = 2.dp, vertical = 1.dp)
                    .testTag("pro_format_chip")
            )
            Text(
                text = "${equivalentMm}mm",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = PureWhite.copy(alpha = 0.86f),
                maxLines = 1,
                softWrap = false
            )
        }

        // Middle-Center: Aspect Ratio (1:1) + Aperture / Focus Mode
        Column(
            modifier = Modifier.weight(0.95f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = aspectFormat.shortLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = PureWhite.copy(alpha = 0.94f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(role = Role.Button, onClick = onCycleAspectFormat)
                    .padding(horizontal = 2.dp, vertical = 1.dp)
                    .testTag("pro_hud_aspect_chip")
            )
            Text(
                text = apertureOrFocusLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isMf) RetCamWarmAmber else PureWhite.copy(alpha = 0.86f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(role = Role.Button, onClick = onCycleFocusOrLens)
                    .padding(horizontal = 2.dp, vertical = 1.dp)
                    .testTag("pro_vf_focus_badge")
            )
        }

        // Right-aligned: Live ISO + Shutter Speed
        Column(
            modifier = Modifier.weight(1.25f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = isoLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = PureWhite,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = shutterLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = PureWhite.copy(alpha = 0.90f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Crisp 3x3 Rule of Thirds composition grid rendered inside the viewfinder across all modes.
 */
@Composable
fun ViewfinderRuleOfThirdsGrid(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.testTag("viewfinder_rule_of_thirds_grid")) {
        val lineColor = Color.White.copy(alpha = 0.42f)
        val strokeW = 1.15f
        val x1 = size.width / 3f
        val x2 = size.width * 2f / 3f
        val y1 = size.height / 3f
        val y2 = size.height * 2f / 3f
        drawLine(lineColor, Offset(x1, 0f), Offset(x1, size.height), strokeW)
        drawLine(lineColor, Offset(x2, 0f), Offset(x2, size.height), strokeW)
        drawLine(lineColor, Offset(0f, y1), Offset(size.width, y1), strokeW)
        drawLine(lineColor, Offset(0f, y2), Offset(size.width, y2), strokeW)
    }
}

/**
 * Minimalist centered Electronic Spirit Level indicator across both Normal and Pro Mode
 * matching the `( — O — )` reticle: outer curved brackets, two short horizontal ticks,
 * and a centered rounded-pill reticle that turns green at 0° with a subtle dark shadow
 * stroke so it stays readable over bright scenes.
 */
@Composable
fun MinimalistSpiritLevelIndicator(
    orientation: LevelOrientation,
    modifier: Modifier = Modifier
) {
    val targetLineColor = when {
        orientation.isLevel -> ReadyLed
        kotlin.math.abs(orientation.rollDegrees) > 8f -> RetCamWarmAmber
        else -> PureWhite.copy(alpha = 0.94f)
    }
    val lineColor by animateColorAsState(
        targetValue = targetLineColor,
        animationSpec = tween(150),
        label = "spirit_level_indicator_color"
    )
    val refTickColor by animateColorAsState(
        targetValue = if (orientation.isLevel) {
            ReadyLed.copy(alpha = 0.88f)
        } else {
            PureWhite.copy(alpha = 0.78f)
        },
        animationSpec = tween(150),
        label = "spirit_level_ref_color"
    )
    val bracketColor by animateColorAsState(
        targetValue = if (orientation.isLevel) {
            ReadyLed.copy(alpha = 0.68f)
        } else {
            PureWhite.copy(alpha = 0.56f)
        },
        animationSpec = tween(150),
        label = "spirit_level_bracket_color"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("pro_spirit_level"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 116.dp, height = 30.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val pitchOffsetY = (orientation.pitchDegrees / 45f).coerceIn(-0.42f, 0.42f) * 5.dp.toPx()
            val y = cy + pitchOffsetY

            val shadowColor = Color.Black.copy(alpha = 0.36f)
            val tickStrokePx = 2.4.dp.toPx()
            val tickShadowPx = 4.2.dp.toPx()
            val bracketStrokePx = 2.1.dp.toPx()
            val bracketShadowPx = 3.8.dp.toPx()

            // Outer curved horizon brackets `(` and `)`
            val arcW = 14.dp.toPx()
            val arcH = 20.dp.toPx()
            val arcTop = cy - arcH * 0.5f
            val leftArcX = 3.dp.toPx()
            val rightArcX = size.width - arcW - 3.dp.toPx()

            drawArc(
                color = shadowColor,
                startAngle = 140f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(leftArcX, arcTop),
                size = androidx.compose.ui.geometry.Size(arcW, arcH),
                style = Stroke(width = bracketShadowPx, cap = StrokeCap.Round)
            )
            drawArc(
                color = bracketColor,
                startAngle = 140f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(leftArcX, arcTop),
                size = androidx.compose.ui.geometry.Size(arcW, arcH),
                style = Stroke(width = bracketStrokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = shadowColor,
                startAngle = -40f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(rightArcX, arcTop),
                size = androidx.compose.ui.geometry.Size(arcW, arcH),
                style = Stroke(width = bracketShadowPx, cap = StrokeCap.Round)
            )
            drawArc(
                color = bracketColor,
                startAngle = -40f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(rightArcX, arcTop),
                size = androidx.compose.ui.geometry.Size(arcW, arcH),
                style = Stroke(width = bracketStrokePx, cap = StrokeCap.Round)
            )

            // Two short horizontal reference ticks `—` flanking the center pill
            val tickLen = 14.dp.toPx()
            val tickGapFromCenter = 22.dp.toPx()
            val leftTickEnd = cx - tickGapFromCenter
            val leftTickStart = leftTickEnd - tickLen
            val rightTickStart = cx + tickGapFromCenter
            val rightTickEnd = rightTickStart + tickLen

            drawLine(
                color = shadowColor,
                start = Offset(leftTickStart, cy),
                end = Offset(leftTickEnd, cy),
                strokeWidth = tickShadowPx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = refTickColor,
                start = Offset(leftTickStart, cy),
                end = Offset(leftTickEnd, cy),
                strokeWidth = tickStrokePx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = shadowColor,
                start = Offset(rightTickStart, cy),
                end = Offset(rightTickEnd, cy),
                strokeWidth = tickShadowPx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = refTickColor,
                start = Offset(rightTickStart, cy),
                end = Offset(rightTickEnd, cy),
                strokeWidth = tickStrokePx,
                cap = StrokeCap.Round
            )

            // Centered hollow rounded-pill reticle `O` rotating smoothly with phone roll
            val pillW = 28.dp.toPx()
            val pillH = 18.dp.toPx()
            val pillCorner = androidx.compose.ui.geometry.CornerRadius(pillH * 0.5f, pillH * 0.5f)
            val pillTopLeft = Offset(cx - pillW * 0.5f, y - pillH * 0.5f)
            val pillSize = androidx.compose.ui.geometry.Size(pillW, pillH)

            rotate(degrees = -orientation.rollDegrees.coerceIn(-45f, 45f), pivot = Offset(cx, y)) {
                drawRoundRect(
                    color = shadowColor,
                    topLeft = pillTopLeft,
                    size = pillSize,
                    cornerRadius = pillCorner,
                    style = Stroke(width = 4.4.dp.toPx())
                )
                drawRoundRect(
                    color = lineColor,
                    topLeft = pillTopLeft,
                    size = pillSize,
                    cornerRadius = pillCorner,
                    style = Stroke(width = 2.6.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun MovableSpotMeterReticle(
    spotX: Float,
    spotY: Float,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val heightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val reticleSize = 48.dp
        val halfReticlePx = with(density) { (reticleSize / 2).toPx() }

        var localX by remember(spotX) { mutableFloatStateOf(spotX) }
        var localY by remember(spotY) { mutableFloatStateOf(spotY) }

        val offsetX = (localX * widthPx - halfReticlePx).roundToInt()
        val offsetY = (localY * heightPx - halfReticlePx).roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .size(reticleSize)
                .pointerInput(widthPx, heightPx) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            localX = (localX + dragAmount.x / widthPx).coerceIn(0.10f, 0.90f)
                            localY = (localY + dragAmount.y / heightPx).coerceIn(0.10f, 0.90f)
                        },
                        onDragEnd = {
                            onMove(localX, localY)
                        }
                    )
                }
                .testTag("pro_spot_meter_reticle"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(32.dp)) {
                val r = size.minDimension / 2f
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawCircle(
                    color = LedAmber,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = LedAmber,
                    radius = 2.5.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
