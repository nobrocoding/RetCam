package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AspectFormat
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.CompositionOverlay
import com.example.data.model.LevelOrientation
import com.example.data.model.ProAutomationState
import com.example.data.model.ProMeteringMode
import com.example.data.model.ProSettings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LedAmber
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ReadyLed
import com.example.ui.theme.ShutterRed
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Live Pro Mode viewfinder HUD overlays matching the minimalist tactile camera design:
 * - Composition guides (Rule of Thirds, Golden Ratio, Center Crosshair)
 * - Full-width Electronic Spirit Level horizon line (pitch & roll)
 * - Frosted corner badges: Aspect ratio (top-left), Focus Mode AF-S/AF-C/MF (top-right), Focal length (bottom-right)
 * - Movable Spot Metering reticle, AE/AF Lock badge, MF Focus Loupe pill, and Intervalometer/AEB progress pill
 */
@Composable
fun ProViewfinderOverlays(
    aspectFormat: AspectFormat,
    zoomRatio: Float,
    proSettings: ProSettings,
    capabilities: CameraHardwareCapabilities,
    levelOrientation: LevelOrientation,
    focusLoupeActive: Boolean,
    automationState: ProAutomationState?,
    onCycleAspect: () -> Unit,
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

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Composition Guides (Rule of Thirds / Golden Ratio / Center Crosshair)
        if (proSettings.compositionOverlay != CompositionOverlay.NONE) {
            CompositionGuideCanvas(
                overlay = proSettings.compositionOverlay,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Full-width Electronic Spirit Level Horizon Line (Pitch & Roll)
        if (proSettings.showSpiritLevel) {
            ElectronicSpiritLevelHorizon(
                orientation = levelOrientation,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Movable Spot Metering Reticle
        if (proSettings.meteringMode == ProMeteringMode.SPOT) {
            MovableSpotMeterReticle(
                spotX = proSettings.spotMeterX,
                spotY = proSettings.spotMeterY,
                onMove = onUpdateSpotMeter,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 4. Top-Left Frosted Aspect Ratio Badge (e.g. 1:1)
        ViewfinderCornerBadge(
            text = aspectFormat.shortLabel,
            onClick = onCycleAspect,
            testTag = "pro_vf_aspect_badge",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        )

        // 5. Top-Right Frosted Focus Mode Badge (AF-S / AF-C / MF)
        ViewfinderCornerBadge(
            text = proSettings.focusMode.shortLabel,
            onClick = onCycleFocusMode,
            testTag = "pro_vf_focus_badge",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        )

        // 6. Bottom-Right Frosted Equivalent Focal Length / Lens Badge (e.g. 26mm / 80mm)
        ViewfinderCornerBadge(
            text = "${equivalentMm}mm",
            onClick = onCyclePhysicalLens,
            testTag = "pro_vf_lens_badge",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        )

        // 7. Bottom-Left AE / AF Lock Indicator (when active)
        if (proSettings.aeLocked || proSettings.afLocked) {
            val lockText = when {
                proSettings.aeLocked && proSettings.afLocked -> "AE/AF-L"
                proSettings.aeLocked -> "AE-L"
                else -> "AF-L"
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .border(1.dp, LedAmber.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                    .testTag("pro_lock_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = LedAmber,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = lockText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = LedAmber,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 8. Focus Magnifier Loupe Pill (active while dragging MF slider)
        if (focusLoupeActive && proSettings.focusLoupeEnabled) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .border(1.dp, LedAmber.copy(alpha = 0.85f), RoundedCornerShape(50))
                    .testTag("pro_focus_loupe_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = null,
                        tint = LedAmber,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "MF LOUPE %.1f×", proSettings.focusLoupeZoom),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 9. Intervalometer / AEB Live Progress + Stop Control
        if (automationState != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.76f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .border(1.dp, ShutterRed.copy(alpha = 0.9f), RoundedCornerShape(50))
                    .testTag("pro_automation_banner")
            ) {
                Row(
                    modifier = Modifier.padding(start = 11.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val countdownSuffix = if (automationState.nextShotCountdownSec > 0) {
                        " · ${automationState.nextShotCountdownSec}s"
                    } else {
                        ""
                    }
                    Text(
                        text = "${automationState.modeLabel} ${automationState.currentShot}/${automationState.totalShots}$countdownSuffix",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 1,
                        softWrap = false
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

@Composable
private fun ViewfinderCornerBadge(
    text: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFF1A1A1D).copy(alpha = 0.62f),
        modifier = modifier
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
            .testTag(testTag)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = PureWhite,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CompositionGuideCanvas(
    overlay: CompositionOverlay,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val lineColor = Color.White.copy(alpha = 0.45f)
        val strokeW = 1.25f

        when (overlay) {
            CompositionOverlay.RULE_OF_THIRDS -> {
                val x1 = size.width / 3f
                val x2 = size.width * 2f / 3f
                val y1 = size.height / 3f
                val y2 = size.height * 2f / 3f
                drawLine(lineColor, Offset(x1, 0f), Offset(x1, size.height), strokeW)
                drawLine(lineColor, Offset(x2, 0f), Offset(x2, size.height), strokeW)
                drawLine(lineColor, Offset(0f, y1), Offset(size.width, y1), strokeW)
                drawLine(lineColor, Offset(0f, y2), Offset(size.width, y2), strokeW)
            }

            CompositionOverlay.GOLDEN_RATIO -> {
                val phiLow = 0.381966f
                val phiHigh = 0.618034f
                val x1 = size.width * phiLow
                val x2 = size.width * phiHigh
                val y1 = size.height * phiLow
                val y2 = size.height * phiHigh
                drawLine(lineColor, Offset(x1, 0f), Offset(x1, size.height), strokeW)
                drawLine(lineColor, Offset(x2, 0f), Offset(x2, size.height), strokeW)
                drawLine(lineColor, Offset(0f, y1), Offset(size.width, y1), strokeW)
                drawLine(lineColor, Offset(0f, y2), Offset(size.width, y2), strokeW)
            }

            CompositionOverlay.CENTER_CROSSHAIR -> {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val arm = size.minDimension * 0.085f
                val gap = size.minDimension * 0.022f
                val color = Color.White.copy(alpha = 0.72f)
                drawLine(color, Offset(cx - arm, cy), Offset(cx - gap, cy), 1.8f, StrokeCap.Round)
                drawLine(color, Offset(cx + gap, cy), Offset(cx + arm, cy), 1.8f, StrokeCap.Round)
                drawLine(color, Offset(cx, cy - arm), Offset(cx, cy - gap), 1.8f, StrokeCap.Round)
                drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + arm), 1.8f, StrokeCap.Round)
                drawCircle(color, radius = 2.5f, center = Offset(cx, cy))
            }

            CompositionOverlay.NONE -> Unit
        }
    }
}

/**
 * Full-width glowing Electronic Spirit Level horizon bar spanning the viewfinder:
 * turns vibrant green when level (matching the mockup), tilts dynamically with hardware roll,
 * and offsets smoothly vertically with hardware pitch.
 */
@Composable
private fun ElectronicSpiritLevelHorizon(
    orientation: LevelOrientation,
    modifier: Modifier = Modifier
) {
    val lineColor = if (orientation.isLevel) ReadyLed else LedAmber.copy(alpha = 0.88f)
    Canvas(modifier = modifier.testTag("pro_spirit_level")) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val pitchOffsetY = (orientation.pitchDegrees / 45f).coerceIn(-0.45f, 0.45f) * (size.height * 0.18f)
        val y = cy + pitchOffsetY

        // Soft outer glow + crisp horizon line
        rotate(degrees = -orientation.rollDegrees.coerceIn(-45f, 45f), pivot = Offset(cx, y)) {
            drawLine(
                color = lineColor.copy(alpha = 0.25f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 6f
            )
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 2.2f
            )
        }

        // Subtle fixed edge reference ticks at exact horizon center
        val tickLen = 10.dp.toPx()
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(0f, cy),
            end = Offset(tickLen, cy),
            strokeWidth = 1.6f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(size.width - tickLen, cy),
            end = Offset(size.width, cy),
            strokeWidth = 1.6f
        )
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
