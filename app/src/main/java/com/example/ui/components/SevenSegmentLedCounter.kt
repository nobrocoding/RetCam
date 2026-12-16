package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LedAmber
import com.example.ui.theme.PolaroidSlotBlack
import com.example.ui.theme.ShutterRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tactile black circular 7-segment LED shot counter displaying remaining exposures (8 down to 0)
 * in glowing amber/yellow (#FFB82E).
 *
 * When [flickerTriggerId] increments (on film pack swap or reload), plays an authentic analog
 * LED power-cycle flicker before settling crisply on the loaded pack's count (`8` or `4`).
 */
@Composable
fun SevenSegmentLedCounter(
    count: Int,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    flickerTriggerId: Long = 0L,
    counterSize: Dp = 50.dp,
    compactSingleLayer: Boolean = false
) {
    val settledDigit = count.coerceIn(0, 9)
    // null = all LED segments momentarily dark during cartridge eject/power-cycle
    var displayedDigit by remember { mutableStateOf<Int?>(settledDigit) }
    val ledBrightness = remember { Animatable(1f) }
    val resetPopScale = remember { Animatable(1f) }
    var isResetting by remember { mutableStateOf(false) }

    LaunchedEffect(settledDigit) {
        if (!isResetting) {
            if (displayedDigit != settledDigit) {
                // Crisp LED refresh dip when decrementing a shot (e.g. 8 -> 7)
                ledBrightness.animateTo(0.32f, tween(55, easing = FastOutSlowInEasing))
                displayedDigit = settledDigit
                ledBrightness.animateTo(1f, tween(120, easing = FastOutSlowInEasing))
            } else {
                displayedDigit = settledDigit
                ledBrightness.snapTo(1f)
            }
        }
    }

    LaunchedEffect(flickerTriggerId) {
        if (flickerTriggerId == 0L) return@LaunchedEffect
        isResetting = true
        try {
            // Phase 1: Old cartridge unlatches -> smooth phosphor fade-out
            ledBrightness.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
            displayedDigit = null
            delay(95L)

            // Phase 2: New cartridge rails engage -> gentle LED self-test pulse on full "8" mask
            displayedDigit = 8
            ledBrightness.animateTo(0.62f, tween(65, easing = FastOutSlowInEasing))
            ledBrightness.animateTo(0.10f, tween(55, easing = FastOutSlowInEasing))
            ledBrightness.animateTo(0.92f, tween(70, easing = FastOutSlowInEasing))
            ledBrightness.animateTo(0.08f, tween(55, easing = FastOutSlowInEasing))

            // Phase 3: Cartridge snaps home -> smoothly lock onto target count (8 or 4) with subtle housing pop
            displayedDigit = settledDigit
            launch {
                resetPopScale.animateTo(1.07f, tween(80, easing = FastOutSlowInEasing))
                resetPopScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            ledBrightness.animateTo(1.0f, tween(150, easing = FastOutSlowInEasing))
        } finally {
            isResetting = false
            displayedDigit = settledDigit
            ledBrightness.snapTo(1f)
            resetPopScale.snapTo(1f)
        }
    }

    val brightness = ledBrightness.value.coerceIn(0f, 1f)
    val digitForColor = displayedDigit ?: settledDigit
    val baseLitColor = when {
        digitForColor == 0 -> ShutterRed
        compactSingleLayer -> Color(0xFFFF5228)
        else -> LedAmber
    }
    val litColor = baseLitColor.copy(alpha = brightness)
    val dimColor = if (compactSingleLayer) Color(0xFF2B1713) else Color(0xFF2B251B)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "led_counter_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 7.dp,
        animationSpec = tween(durationMillis = 100),
        label = "led_counter_shadow"
    )

    val housingShape = if (compactSingleLayer) RoundedCornerShape(9.dp) else CircleShape
    val boxSizeMod = if (compactSingleLayer) {
        Modifier
            .minimumInteractiveComponentSize()
            .size(width = 44.dp, height = 30.dp)
    } else {
        Modifier.size(counterSize)
    }

    Box(
        modifier = modifier
            .then(boxSizeMod)
            .scale(pressScale * resetPopScale.value)
            .shadow(
                elevation = shadowDp,
                shape = housingShape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.30f),
                clip = false
            )
            .clip(housingShape)
            .background(
                if (compactSingleLayer) {
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF191515), Color(0xFF0E0B0C))
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1A1A1D), PolaroidSlotBlack)
                    )
                }
            )
            .border(
                width = if (compactSingleLayer) 1.2.dp else 2.dp,
                brush = Brush.linearGradient(
                    colors = if (compactSingleLayer) {
                        listOf(Color(0xFF42434A), Color(0xFF18181C))
                    } else {
                        listOf(Color(0xFF474750), Color(0xFF18181A))
                    }
                ),
                shape = housingShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = "$contentDesc: $settledDigit" }
            .padding(
                horizontal = if (compactSingleLayer) 12.dp else counterSize * 0.20f,
                vertical = if (compactSingleLayer) 5.dp else counterSize * 0.20f
            )
            .testTag("shot_counter_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Segment bitmask order: [A(top), B(top-right), C(bottom-right), D(bottom), E(bottom-left), F(top-left), G(middle)]
            val segments = when (displayedDigit) {
                null -> booleanArrayOf(false, false, false, false, false, false, false)
                0 -> booleanArrayOf(true, true, true, true, true, true, false)
                1 -> booleanArrayOf(false, true, true, false, false, false, false)
                2 -> booleanArrayOf(true, true, false, true, true, false, true)
                3 -> booleanArrayOf(true, true, true, true, false, false, true)
                4 -> booleanArrayOf(false, true, true, false, false, true, true)
                5 -> booleanArrayOf(true, false, true, true, false, true, true)
                6 -> booleanArrayOf(true, false, true, true, true, true, true)
                7 -> booleanArrayOf(true, true, true, false, false, false, false)
                8 -> booleanArrayOf(true, true, true, true, true, true, true)
                else -> booleanArrayOf(true, true, true, true, false, true, true)
            }

            val digitW = size.width * 0.62f
            val digitH = size.height * 0.88f
            val left = (size.width - digitW) / 2f
            val top = (size.height - digitH) / 2f
            val thick = (digitW * 0.21f).coerceAtLeast(3.5f)
            val gap = thick * 0.34f
            val radius = CornerRadius(thick / 2f, thick / 2f)

            val horizW = digitW - thick - gap * 2f
            val vertH = (digitH - thick * 1.5f) / 2f - gap

            fun drawSeg(active: Boolean, x: Float, y: Float, w: Float, h: Float) {
                if (active && brightness > 0.04f) {
                    // Soft LED halo glow behind lit segment
                    drawRoundRect(
                        color = baseLitColor.copy(alpha = 0.32f * brightness),
                        topLeft = Offset(x - 2f, y - 2f),
                        size = Size(w + 4f, h + 4f),
                        cornerRadius = CornerRadius(thick, thick)
                    )
                }
                drawRoundRect(
                    color = if (active && brightness > 0.04f) litColor else dimColor,
                    topLeft = Offset(x, y),
                    size = Size(w, h),
                    cornerRadius = radius
                )
            }

            // A - Top
            drawSeg(segments[0], left + thick / 2f + gap, top, horizW, thick)
            // B - Top-Right
            drawSeg(segments[1], left + digitW - thick, top + thick / 2f + gap, thick, vertH)
            // C - Bottom-Right
            drawSeg(segments[2], left + digitW - thick, top + digitH / 2f + gap * 0.6f, thick, vertH)
            // D - Bottom
            drawSeg(segments[3], left + thick / 2f + gap, top + digitH - thick, horizW, thick)
            // E - Bottom-Left
            drawSeg(segments[4], left, top + digitH / 2f + gap * 0.6f, thick, vertH)
            // F - Top-Left
            drawSeg(segments[5], left, top + thick / 2f + gap, thick, vertH)
            // G - Middle
            drawSeg(segments[6], left + thick / 2f + gap, top + (digitH - thick) / 2f, horizW, thick)
        }
    }
}
