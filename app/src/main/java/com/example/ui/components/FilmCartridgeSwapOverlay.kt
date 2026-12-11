package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.camera.FilmSwapAnimationState
import com.example.ui.theme.CameraBezel
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.CameraDeckSurface
import com.example.ui.theme.EtchedLabel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LedAmber
import com.example.ui.theme.PolaroidPaper
import com.example.ui.theme.PolaroidSlotBlack
import com.example.ui.theme.ReadyLed
import com.example.ui.theme.StripeGreen
import com.example.ui.theme.StripePurple
import com.example.ui.theme.StripeRed
import com.example.ui.theme.StripeYellow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Tactile 3-phase film cartridge swap / reload animation overlaid cleanly over the viewfinder bay:
 * 1. Latch release click -> old cartridge unlatches and slides/ejects out.
 * 2. New cartridge slides in from the loading slot and snaps solidly into place with spring lock + clunk SFX.
 * 3. Glowing amber "LOADED · 8 EXP" (or "4 STRIP") confirmation settles, then retracts cleanly.
 */
@Composable
fun FilmCartridgeSwapOverlay(
    swapState: FilmSwapAnimationState,
    onLatchRelease: () -> Unit,
    onCartridgeSnap: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("film_cartridge_swap_overlay"),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val slideDistancePx = with(density) { (maxWidth * 1.12f).toPx().coerceAtLeast(280.dp.toPx()) }
        val unlatchRecoilPx = with(density) { 8.dp.toPx() }
        val ejectDropPx = with(density) { 26.dp.toPx() }
        val insertRisePx = with(density) { 16.dp.toPx() }

        val backdropAlpha = remember(swapState.eventId) { Animatable(0f) }
        val oldOffsetX = remember(swapState.eventId) { Animatable(0f) }
        val oldOffsetY = remember(swapState.eventId) { Animatable(0f) }
        val oldRotation = remember(swapState.eventId) { Animatable(0f) }
        val oldScale = remember(swapState.eventId) { Animatable(1f) }
        val oldAlpha = remember(swapState.eventId) { Animatable(1f) }

        val newOffsetX = remember(swapState.eventId) { Animatable(slideDistancePx) }
        val newOffsetY = remember(swapState.eventId) { Animatable(insertRisePx) }
        val newRotation = remember(swapState.eventId) { Animatable(2.2f) }
        val newScale = remember(swapState.eventId) { Animatable(0.95f) }
        val newAlpha = remember(swapState.eventId) { Animatable(0f) }
        val lockFlashAlpha = remember(swapState.eventId) { Animatable(0f) }

        var isLockedIn by remember(swapState.eventId) { mutableStateOf(false) }

        LaunchedEffect(swapState.eventId) {
            // Phase 1: Bay opens + latch release click + subtle unlatch recoil -> smooth slide out left
            onLatchRelease()
            launch { backdropAlpha.animateTo(0.84f, tween(160, easing = FastOutSlowInEasing)) }

            val ejectEasing = CubicBezierEasing(0.36f, 0.0f, 0.80f, 0.42f)
            launch {
                oldOffsetX.animateTo(unlatchRecoilPx, tween(45, easing = FastOutSlowInEasing))
                oldOffsetX.animateTo(-slideDistancePx, tween(275, easing = ejectEasing))
            }
            launch {
                delay(35L)
                oldOffsetY.animateTo(ejectDropPx, tween(275, easing = ejectEasing))
            }
            launch {
                delay(35L)
                oldRotation.animateTo(-5.0f, tween(275, easing = ejectEasing))
            }
            launch {
                delay(35L)
                oldScale.animateTo(0.94f, tween(275, easing = ejectEasing))
            }
            launch {
                delay(130L)
                oldAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
            }

            delay(210L)

            // Phase 2: New cartridge glides smoothly along rails from the right and snaps home
            val railSlideEasing = CubicBezierEasing(0.16f, 0.94f, 0.28f, 1.0f)
            launch { newAlpha.animateTo(1f, tween(140, easing = FastOutSlowInEasing)) }
            launch {
                newOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 310, easing = railSlideEasing)
                )
            }
            launch {
                newOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = 380f
                    )
                )
            }
            launch {
                newRotation.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = 360f
                    )
                )
            }
            launch {
                newScale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
            }

            // Exact seating moment: cartridge lock clunk + crisp tactile pawl pulse + warm amber lock shimmer
            delay(230L)
            isLockedIn = true
            onCartridgeSnap()
            launch {
                newScale.animateTo(1.028f, tween(70, easing = FastOutSlowInEasing))
                newScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch {
                lockFlashAlpha.snapTo(0.92f)
                lockFlashAlpha.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
            }

            // Phase 3: Hold settled loaded cartridge briefly, then gently retract back into the camera body
            delay(430L)
            launch { newAlpha.animateTo(0f, tween(230, easing = FastOutSlowInEasing)) }
            launch { newScale.animateTo(0.95f, tween(230, easing = FastOutSlowInEasing)) }
            backdropAlpha.animateTo(0f, tween(230, easing = FastOutSlowInEasing))
            onFinished()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PolaroidSlotBlack.copy(alpha = backdropAlpha.value)),
            contentAlignment = Alignment.Center
        ) {
            // Subtle inner cartridge bay rails that illuminate gently on lock-in
            val railHighlight = if (isLockedIn) {
                LedAmber.copy(alpha = (0.35f + lockFlashAlpha.value * 0.45f) * backdropAlpha.value)
            } else {
                CameraBezel.copy(alpha = backdropAlpha.value * 0.7f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(148.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = 1.dp,
                        color = railHighlight,
                        shape = RoundedCornerShape(14.dp)
                    )
            )

            // Ejecting old cartridge
            if (oldAlpha.value > 0.01f) {
                PolaroidCartridgeCassette(
                    packName = swapState.oldPackName,
                    subtitle = if (swapState.isReloadSamePack) "SPENT CARTRIDGE" else "EJECTING",
                    badgeText = "OUT",
                    badgeColor = EtchedLabel,
                    isLocked = false,
                    lockFlashAlpha = 0f,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .graphicsLayer {
                            translationX = oldOffsetX.value
                            translationY = oldOffsetY.value
                            rotationZ = oldRotation.value
                            scaleX = oldScale.value
                            scaleY = oldScale.value
                            alpha = oldAlpha.value
                        }
                )
            }

            // Incoming new cartridge gliding in and snapping into place
            if (newAlpha.value > 0.01f) {
                val expBadge = if (swapState.targetShots == 4) "4 STRIP" else "${swapState.targetShots} EXP"
                PolaroidCartridgeCassette(
                    packName = swapState.newPackName,
                    subtitle = if (isLockedIn) "LOCKED · READY" else swapState.newPackCategory.uppercase(Locale.US),
                    badgeText = expBadge,
                    badgeColor = if (isLockedIn) LedAmber else PolaroidPaper,
                    isLocked = isLockedIn,
                    lockFlashAlpha = lockFlashAlpha.value,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .graphicsLayer {
                            translationX = newOffsetX.value
                            translationY = newOffsetY.value
                            rotationZ = newRotation.value
                            scaleX = newScale.value
                            scaleY = newScale.value
                            alpha = newAlpha.value
                        }
                )
            }
        }
    }
}

@Composable
private fun PolaroidCartridgeCassette(
    packName: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    isLocked: Boolean,
    lockFlashAlpha: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(132.dp)
            .shadow(14.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF28282C), CameraBodyDark, Color(0xFF141416))
                )
            )
            .border(
                width = if (isLocked) 1.5.dp else 1.dp,
                color = if (isLocked) LedAmber.copy(alpha = 0.75f) else CameraBezel,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        // Tactile molded grip ribs on right edge
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            repeat(5) {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 12.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3A3A40))
                )
            }
        }

        // Authentic 4-color RetCam stripe along left cartridge spine
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(8.dp)
        ) {
            listOf(StripePurple, StripeGreen, StripeYellow, StripeRed).forEach { color ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(color)
                )
            }
        }

        // Cartridge printed label plate
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 22.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isLocked) ReadyLed else LedAmber.copy(alpha = 0.45f))
                    )
                    Text(
                        text = subtitle,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = if (isLocked) LedAmber else EtchedLabel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(CameraDeckSurface)
                        .border(0.75.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = packName.uppercase(Locale.US),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = PolaroidPaper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Dark-slide metallic lip graphic
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(PolaroidSlotBlack)
                            .border(0.5.dp, CameraBezel, CircleShape)
                    )
                    Text(
                        text = "RETCAM",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.sp,
                        letterSpacing = 1.6.sp,
                        color = EtchedLabel.copy(alpha = 0.7f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Brief warm amber snap-lock shimmer pulse when cartridge seats
        if (lockFlashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LedAmber.copy(alpha = lockFlashAlpha * 0.22f))
            )
        }
    }
}
