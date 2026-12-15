package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
        // 1. Composition Guide (Rule of Thirds Grid)
        AnimatedVisibility(
            visible = proSettings.compositionOverlay == CompositionOverlay.RULE_OF_THIRDS,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.fillMaxSize()
        ) {
            CompositionGuideCanvas(
                overlay = CompositionOverlay.RULE_OF_THIRDS,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Full-width Electronic Spirit Level Horizon Line (Pitch & Roll)
        AnimatedVisibility(
            visible = proSettings.showSpiritLevel,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.fillMaxSize()
        ) {
            ElectronicSpiritLevelHorizon(
                orientation = levelOrientation,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Top-Left Frosted Aspect Ratio Badge (e.g. 1:1)
        ViewfinderCornerBadge(
            text = aspectFormat.shortLabel,
            onClick = onCycleAspect,
            testTag = "pro_vf_aspect_badge",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        )

        // 4. Top-Right Frosted Focus Mode Badge (AF-S / MF)
        ViewfinderCornerBadge(
            text = proSettings.focusMode.shortLabel,
            onClick = onCycleFocusMode,
            testTag = "pro_vf_focus_badge",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        )

        // 5. Bottom-Right Frosted Equivalent Focal Length Badge (e.g. 26mm / 80mm)
        ViewfinderCornerBadge(
            text = "${equivalentMm}mm",
            onClick = onCyclePhysicalLens,
            testTag = "pro_vf_lens_badge",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        )

        // 9. Intervalometer / AEB Live Progress + Stop Control (cleared horizontally from top corner badges)
        AnimatedVisibility(
            visible = automationState != null,
            enter = fadeIn(tween(160)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp, start = 62.dp, end = 66.dp)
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
private fun ViewfinderCornerBadge(
    text: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1A1A1D).copy(alpha = 0.64f))
            .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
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
            softWrap = false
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
