package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FilmPack
import com.example.ui.camera.FilmSwapAnimationState
import com.example.ui.theme.CameraBezel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PolaroidSlotBlack
import com.example.ui.theme.ReadyLed
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StripeGreen
import com.example.ui.theme.StripePurple
import com.example.ui.theme.StripeRed
import com.example.ui.theme.StripeYellow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class CartridgeDesignVariant {
    /** Classic Kodak Gold 200: Full Kodak Yellow (#FFB800) body, Black (#1E1E20) bold vertical text & end-caps (no red). */
    GOLDEN_200,

    /** Vivid 100 (Ektar): Kodak Yellow (#FFB800) top 45%, Black (#1E1E20) center band 35%, Red (#D32F2F) stripes 20% bottom. */
    VIVID_100_EKTAR,

    /** Street 400 (Tri-X): Matte Black (#1E1E20) body with Kodak Yellow (#FFB800) stripe & White (#FFFFFF) label band. */
    STREET_400_TRIX,

    /** Pastel 400 (Pro 400H): Purple (#7B4B94) primary body with White (#FFFFFF) top band & crisp white text. */
    PASTEL_400_PURPLE,

    /** Photo Booth (photo_booth_strip): Crimson (#D32F2F) & Cream (#F4F1EA) split wrap with BOOTH, 4-frame strip icon, and 4 SHOTS. */
    PHOTO_BOOTH_STRIP,

    /** Standard brand-colored 3D canister driven directly by cartridgeColorHex + cartridgeAccentHex. */
    STANDARD
}

private data class CartridgeVisualSpec(
    val packId: String,
    val variant: CartridgeDesignVariant,
    val bodyColor: Color,
    val accentColor: Color,
    val bodyInk: Color,
    val accentInk: Color,
    val highlightColor: Color,
    val isLightBody: Boolean,
    val stockCode: String,
    val isoTag: String,
    val useRainbowSpine: Boolean = false
)

private fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}

private fun darkenColor(color: Color, fraction: Float): Color {
    val factor = (1f - fraction).coerceIn(0f, 1f)
    return Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

private fun lightenColor(color: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = (color.red + (1f - color.red) * f).coerceIn(0f, 1f),
        green = (color.green + (1f - color.green) * f).coerceIn(0f, 1f),
        blue = (color.blue + (1f - color.blue) * f).coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

/**
 * 3D curved vertical cylinder shading brush with exact 4-stop specular wrap:
 * 0.00f: 30% darker shadow edge
 * 0.28f: 20% brighter specular highlight
 * 0.65f: true base color
 * 1.00f: 35% darker shadow edge
 */
private fun cylindricalShadeBrush(base: Color): Brush = Brush.horizontalGradient(
    colorStops = arrayOf(
        0.00f to darkenColor(base, 0.30f),
        0.28f to lightenColor(base, 0.20f),
        0.65f to base,
        1.00f to darkenColor(base, 0.35f)
    )
)

private fun stockCodeForPack(packId: String): Pair<String, String> = when (packId) {
    "kodak_funsaver" -> "FUN" to "800"
    "fuji_quicksnap_400" -> "SNAP" to "400"
    "kodak_portra_400" -> "PORTRAIT" to "400"
    "kodak_gold_200" -> "GOLDEN" to "200"
    "kodak_ektar_100" -> "VIVID" to "100"
    "fujicolor_pro_400h" -> "PASTEL" to "400"
    "kodak_trix_400" -> "STREET" to "400"
    "ilford_vintage_tone" -> "SEPIA\nB&W" to ""
    "fujifilm_instax" -> "MINI\nCRISP" to ""
    "polaroid_flash" -> "FLASH" to "600"
    "bw_600" -> "B&W" to "600"
    "double_vision" -> "DUAL" to "FX"
    "vhs_retro" -> "VHS" to "RETRO"
    "photo_booth_strip" -> "BOOTH" to "4X"
    else -> "FILM" to "35MM"
}

private fun buildCartridgeVisualSpec(
    packId: String,
    cartridgeColorHex: String,
    cartridgeAccentHex: String
): CartridgeVisualSpec {
    val (stockCode, isoTag) = stockCodeForPack(packId)
    val variant = when (packId) {
        "kodak_gold_200" -> CartridgeDesignVariant.GOLDEN_200
        "kodak_ektar_100" -> CartridgeDesignVariant.VIVID_100_EKTAR
        "kodak_trix_400" -> CartridgeDesignVariant.STREET_400_TRIX
        "fujicolor_pro_400h" -> CartridgeDesignVariant.PASTEL_400_PURPLE
        FilmPack.PHOTO_BOOTH_PACK_ID -> CartridgeDesignVariant.PHOTO_BOOTH_STRIP
        else -> CartridgeDesignVariant.STANDARD
    }

    val bodyColor = when (variant) {
        CartridgeDesignVariant.GOLDEN_200 -> Color(0xFFFFB800)
        CartridgeDesignVariant.VIVID_100_EKTAR -> Color(0xFFFFB800)
        CartridgeDesignVariant.STREET_400_TRIX -> Color(0xFF1E1E20)
        CartridgeDesignVariant.PASTEL_400_PURPLE -> Color(0xFF7B4B94)
        CartridgeDesignVariant.PHOTO_BOOTH_STRIP -> Color(0xFFD32F2F)
        CartridgeDesignVariant.STANDARD -> parseHexColor(cartridgeColorHex, Color(0xFF2A2A2D))
    }
    val accentColor = when (variant) {
        CartridgeDesignVariant.GOLDEN_200 -> Color(0xFF1E1E20)
        CartridgeDesignVariant.VIVID_100_EKTAR -> Color(0xFFD32F2F)
        CartridgeDesignVariant.STREET_400_TRIX -> Color(0xFFFFB800)
        CartridgeDesignVariant.PASTEL_400_PURPLE -> Color(0xFFFFFFFF)
        CartridgeDesignVariant.PHOTO_BOOTH_STRIP -> Color(0xFFF4F1EA)
        CartridgeDesignVariant.STANDARD -> parseHexColor(cartridgeAccentHex, Color(0xFFE87A3E))
    }

    val bodyLum = bodyColor.luminance()
    val accentLum = accentColor.luminance()
    val isLightBody = bodyLum > 0.42f
    val bodyInk = if (isLightBody) Color(0xFF1E1E20) else Color(0xFFFFFFFF)
    val accentInk = if (accentLum > 0.45f) Color(0xFF1E1E20) else Color(0xFFFFFFFF)
    val highlightColor = if (accentLum >= 0.14f) accentColor else bodyColor

    return CartridgeVisualSpec(
        packId = packId,
        variant = variant,
        bodyColor = bodyColor,
        accentColor = accentColor,
        bodyInk = bodyInk,
        accentInk = accentInk,
        highlightColor = highlightColor,
        isLightBody = isLightBody,
        stockCode = stockCode,
        isoTag = isoTag,
        useRainbowSpine = packId == "polaroid_flash"
    )
}

/**
 * Tactile 3-phase directional 3D cylindrical film-cartridge swap / reload animation overlaid
 * over the viewfinder bay:
 * - [swapDirection] == +1 (Next): old cartridge slides out Left (-width), new slides in from Right (+width).
 * - [swapDirection] == -1 (Previous): old cartridge slides out Right (+width), new slides in from Left (-width).
 * New upright 35mm canister snaps home with Spring.DampingRatioMediumBouncy physics and authentic brand colors.
 */
@Composable
fun FilmCartridgeSwapOverlay(
    swapState: FilmSwapAnimationState,
    swapDirection: Int = swapState.swapDirection,
    onLatchRelease: () -> Unit,
    onCartridgeSnap: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dir = if (swapDirection < 0) -1 else 1
    val oldSpec = remember(
        swapState.oldPackId,
        swapState.oldCartridgeColorHex,
        swapState.oldCartridgeAccentHex
    ) {
        buildCartridgeVisualSpec(
            packId = swapState.oldPackId,
            cartridgeColorHex = swapState.oldCartridgeColorHex,
            cartridgeAccentHex = swapState.oldCartridgeAccentHex
        )
    }
    val newSpec = remember(
        swapState.newPackId,
        swapState.newCartridgeColorHex,
        swapState.newCartridgeAccentHex
    ) {
        buildCartridgeVisualSpec(
            packId = swapState.newPackId,
            cartridgeColorHex = swapState.newCartridgeColorHex,
            cartridgeAccentHex = swapState.newCartridgeAccentHex
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("film_cartridge_swap_overlay"),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val slideDistancePx = with(density) { (maxWidth * 1.15f).toPx().coerceAtLeast(300.dp.toPx()) }
        val unlatchRecoilPx = with(density) { 10.dp.toPx() }
        val ejectDropPx = with(density) { 20.dp.toPx() }
        val insertRisePx = with(density) { 16.dp.toPx() }

        val backdropAlpha = remember(swapState.eventId) { Animatable(0f) }
        val oldOffsetX = remember(swapState.eventId) { Animatable(0f) }
        val oldOffsetY = remember(swapState.eventId) { Animatable(0f) }
        val oldRotation = remember(swapState.eventId) { Animatable(0f) }
        val oldScale = remember(swapState.eventId) { Animatable(1f) }
        val oldAlpha = remember(swapState.eventId) { Animatable(1f) }

        // Next (+1): enters from +width (Right). Previous (-1): enters from -width (Left).
        val newOffsetX = remember(swapState.eventId) { Animatable(slideDistancePx * dir) }
        val newOffsetY = remember(swapState.eventId) { Animatable(insertRisePx) }
        val newRotation = remember(swapState.eventId) { Animatable(5.5f * dir) }
        val newScale = remember(swapState.eventId) { Animatable(0.90f) }
        val newAlpha = remember(swapState.eventId) { Animatable(0f) }
        val leaderAdvance = remember(swapState.eventId) { Animatable(0f) }
        val lockFlashAlpha = remember(swapState.eventId) { Animatable(0f) }

        var isLockedIn by remember(swapState.eventId) { mutableStateOf(false) }

        LaunchedEffect(swapState.eventId) {
            onLatchRelease()
            launch { backdropAlpha.animateTo(0.86f, tween(150, easing = FastOutSlowInEasing)) }

            val ejectEasing = CubicBezierEasing(0.36f, 0.0f, 0.78f, 0.42f)
            launch {
                oldOffsetX.animateTo(unlatchRecoilPx * dir, tween(48, easing = FastOutSlowInEasing))
                oldOffsetX.animateTo(-slideDistancePx * dir, tween(245, easing = ejectEasing))
            }
            launch {
                delay(36L)
                oldOffsetY.animateTo(ejectDropPx, tween(245, easing = ejectEasing))
            }
            launch {
                delay(36L)
                oldRotation.animateTo(-8.0f * dir, tween(245, easing = ejectEasing))
            }
            launch {
                delay(36L)
                oldScale.animateTo(0.90f, tween(245, easing = ejectEasing))
            }
            launch {
                delay(120L)
                oldAlpha.animateTo(0f, tween(165, easing = FastOutSlowInEasing))
            }

            delay(180L)

            val snapSpring = spring<Float>(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
            val settleSpring = spring<Float>(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
            launch { newAlpha.animateTo(1f, tween(120, easing = FastOutSlowInEasing)) }
            launch { newOffsetX.animateTo(0f, animationSpec = snapSpring) }
            launch { newOffsetY.animateTo(0f, animationSpec = snapSpring) }
            launch { newRotation.animateTo(0f, animationSpec = settleSpring) }
            launch { newScale.animateTo(1f, animationSpec = settleSpring) }

            delay(185L)
            isLockedIn = true
            onCartridgeSnap()
            launch {
                leaderAdvance.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch {
                lockFlashAlpha.snapTo(0.95f)
                lockFlashAlpha.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
            }

            delay(460L)
            launch { newAlpha.animateTo(0f, tween(210, easing = FastOutSlowInEasing)) }
            launch { newScale.animateTo(0.94f, tween(210, easing = FastOutSlowInEasing)) }
            backdropAlpha.animateTo(0f, tween(210, easing = FastOutSlowInEasing))
            onFinished()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PolaroidSlotBlack.copy(alpha = backdropAlpha.value)),
            contentAlignment = Alignment.Center
        ) {
            // Recessed camera film chamber bay framing the upright 3D cylindrical canister
            FilmChamberBayBackdrop(
                isLocked = isLockedIn,
                accentColor = newSpec.highlightColor,
                backdropAlpha = backdropAlpha.value,
                lockFlashAlpha = lockFlashAlpha.value,
                packLabel = if (isLockedIn) {
                    "${swapState.newPackName.uppercase(Locale.US)} · LOADED"
                } else {
                    swapState.newPackName.uppercase(Locale.US)
                },
                modifier = Modifier
                    .width(214.dp)
                    .height(244.dp)
            )

            // Outgoing old 3D cylindrical canister sliding out
            if (oldAlpha.value > 0.01f) {
                CylindricalFilmCanister(
                    spec = oldSpec,
                    packName = swapState.oldPackName,
                    isLocked = false,
                    lockFlashAlpha = 0f,
                    leaderAdvanceFraction = 0f,
                    compact = false,
                    modifier = Modifier
                        .offset(x = (-10).dp, y = (-6).dp)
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

            // Incoming new 3D cylindrical canister snapping in with MediumBouncy spring physics
            if (newAlpha.value > 0.01f) {
                CylindricalFilmCanister(
                    spec = newSpec,
                    packName = swapState.newPackName,
                    isLocked = isLockedIn,
                    lockFlashAlpha = lockFlashAlpha.value,
                    leaderAdvanceFraction = leaderAdvance.value,
                    compact = false,
                    modifier = Modifier
                        .offset(x = (-10).dp, y = (-6).dp)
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
private fun FilmChamberBayBackdrop(
    isLocked: Boolean,
    accentColor: Color,
    backdropAlpha: Float,
    lockFlashAlpha: Float,
    packLabel: String,
    modifier: Modifier = Modifier
) {
    val railColor = if (isLocked) {
        accentColor.copy(alpha = (0.45f + lockFlashAlpha * 0.45f) * backdropAlpha)
    } else {
        CameraBezel.copy(alpha = backdropAlpha * 0.65f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0C0C0E).copy(alpha = backdropAlpha * 0.92f),
                        Color(0xFF15161A).copy(alpha = backdropAlpha * 0.92f),
                        Color(0xFF0A0A0C).copy(alpha = backdropAlpha * 0.92f)
                    )
                )
            )
            .border(1.dp, railColor, RoundedCornerShape(18.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val railXLeft = 12.dp.toPx()
            val railXRight = size.width - 12.dp.toPx()
            val railBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.14f * backdropAlpha),
                    Color.White.copy(alpha = 0.06f * backdropAlpha),
                    Color.Transparent
                )
            )
            drawLine(railBrush, Offset(railXLeft, 18.dp.toPx()), Offset(railXLeft, size.height - 34.dp.toPx()), 1.5.dp.toPx())
            drawLine(railBrush, Offset(railXRight, 18.dp.toPx()), Offset(railXRight, size.height - 34.dp.toPx()), 1.5.dp.toPx())

            val pawlColor = if (isLocked) ReadyLed.copy(alpha = 0.85f * backdropAlpha) else Color(0xFF555860).copy(alpha = backdropAlpha)
            drawRoundRect(
                color = pawlColor,
                topLeft = Offset(size.width / 2f - 14.dp.toPx(), 4.dp.toPx()),
                size = Size(28.dp.toPx(), 3.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }

        // Crisp bottom chamber status caption
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isLocked) ReadyLed.copy(alpha = backdropAlpha) else accentColor.copy(alpha = 0.65f * backdropAlpha))
            )
            Text(
                text = packLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.88f * backdropAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Reusable upright 3D curved cylindrical 35mm film canister for [FilmPackSheet], sharing the
 * exact same 4-stop cylindrical shading, top spool nub & metallic end caps, left-side velvet
 * light-trap slot with perforated brown film-leader tongue, and authentic per-film designs used
 * in [FilmCartridgeSwapOverlay].
 */
@Composable
internal fun FilmPackCartridgePreview(
    pack: FilmPack,
    isLoaded: Boolean,
    modifier: Modifier = Modifier
) {
    val spec = remember(pack.id, pack.cartridgeColorHex, pack.cartridgeAccentHex) {
        buildCartridgeVisualSpec(
            packId = pack.id,
            cartridgeColorHex = pack.cartridgeColorHex,
            cartridgeAccentHex = pack.cartridgeAccentHex
        )
    }
    CylindricalFilmCanister(
        spec = spec,
        packName = pack.name,
        isLocked = isLoaded,
        lockFlashAlpha = 0f,
        leaderAdvanceFraction = 0f,
        compact = true,
        modifier = modifier
    )
}

/**
 * 3D curved vertical 35mm film canister featuring:
 * - Centered cylindrical spool nub (`12.dp` wide, `6.dp` tall in compact; scaled proportionally in overlay)
 * - Dark metallic top lip (`4.dp` tall) and flat bottom metallic cap (`4.dp` tall)
 * - Vertical canister body shaded with exact 4-stop horizontal cylindrical gradient:
 *   `0.0f` (30% darker) -> `0.28f` (20% brighter highlight) -> `0.65f` (base) -> `1.0f` (35% darker), `4.dp` corners
 * - Left-side velvet light-trap slot flange with brown perforated 35mm film-leader tongue (`#7A4928`)
 *   emerging horizontally from the side, just like a real 35mm canister
 * - Authentic per-film label bands & typography (Golden 200, Portrait 400, Vivid 100, Street 400, Pastel 400, Photo Booth, etc.).
 */
@Composable
private fun CylindricalFilmCanister(
    spec: CartridgeVisualSpec,
    packName: String,
    isLocked: Boolean,
    lockFlashAlpha: Float,
    leaderAdvanceFraction: Float,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bodyWidth = if (compact) 52.dp else 94.dp
    val bodyHeight = if (compact) 74.dp else 128.dp
    val capWidth = if (compact) 56.dp else 100.dp
    val capHeight = if (compact) 4.dp else 5.dp
    val nubWidth = if (compact) 12.dp else 18.dp
    val nubHeight = if (compact) 6.dp else 9.dp
    val capOverhang = (capWidth - bodyWidth) / 2
    val slotWidth = if (compact) 4.dp else 6.5.dp
    val leaderWidth = if (compact) 19.dp else 38.dp
    val leaderHeight = if (compact) 52.dp else 90.dp

    val metalCapBase = Color(0xFF282A30)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top
    ) {
        // Left side: Perforated 35mm film leader emerging out of the vertical velvet light-trap slot
        Box(
            modifier = Modifier
                .padding(top = nubHeight + capHeight)
                .width(leaderWidth)
                .height(bodyHeight)
                .offset(x = capOverhang + 0.5.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            // 1. Horizontal brown perforated film-leader tongue (#7A4928) sliding out leftward
            SideFilmLeaderTongue(
                compact = compact,
                slotOverlapFraction = if (compact) 0.22f else 0.17f,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(leaderWidth)
                    .height(leaderHeight)
                    .offset(x = ((if (compact) 0.5f else 2f) - leaderAdvanceFraction * 5f).dp)
            )

            // 2. Dark metallic & velvet-lined light-trap slot hugging the left side of the cylinder
            VelvetLightTrapSlot(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(slotWidth)
                    .height(bodyHeight * 0.90f)
            )
        }

        // Right side: Upright 3D curved cylindrical canister
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Centered cylindrical spool nub on top (12.dp wide, 6.dp tall in compact)
            Box(
                modifier = Modifier
                    .width(nubWidth)
                    .height(nubHeight)
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                    .background(cylindricalShadeBrush(Color(0xFF34373F)))
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                    )
            ) {
                // Subtle central spool key slot
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 1.dp)
                        .width(nubWidth * 0.36f)
                        .height(1.5.dp)
                        .background(Color(0xFF0E0F12))
                )
            }

            // 2. Dark metallic top lip (4.dp tall)
            Box(
                modifier = Modifier
                    .width(capWidth)
                    .height(capHeight)
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 1.dp, bottomEnd = 1.dp))
                    .background(cylindricalShadeBrush(metalCapBase))
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 1.dp, bottomEnd = 1.dp)
                    )
            )

            // 3. 3D Curved Cylindrical Canister Body (4.dp corner radius + 4-stop horizontal cylinder shading)
            Box(
                modifier = Modifier
                    .width(bodyWidth)
                    .height(bodyHeight)
                    .shadow(
                        elevation = if (compact) 5.dp else 14.dp,
                        shape = RoundedCornerShape(4.dp),
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.65f)
                    )
                    .clip(RoundedCornerShape(4.dp))
                    .background(cylindricalShadeBrush(spec.bodyColor))
            ) {
                // Per-film authentic wrap artwork with 3D cylindrical horizontal shading applied to every band
                when (spec.variant) {
                    CartridgeDesignVariant.GOLDEN_200 -> Golden200CylinderWrap(
                        compact = compact
                    )

                    CartridgeDesignVariant.VIVID_100_EKTAR -> Vivid100EktarCylinderWrap(
                        compact = compact
                    )

                    CartridgeDesignVariant.STREET_400_TRIX -> Street400TrixCylinderWrap(
                        compact = compact
                    )

                    CartridgeDesignVariant.PASTEL_400_PURPLE -> Pastel400PurpleCylinderWrap(
                        compact = compact
                    )

                    CartridgeDesignVariant.PHOTO_BOOTH_STRIP -> PhotoBoothCylinderWrap(
                        compact = compact
                    )

                    CartridgeDesignVariant.STANDARD -> StandardBrandedCylinderWrap(
                        spec = spec,
                        packName = packName,
                        compact = compact
                    )
                }

                // Subtle vertical cylindrical specular glaze & edge rim definition over all wrap layers
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Black.copy(alpha = 0.18f),
                                0.24f to Color.White.copy(alpha = 0.12f),
                                0.32f to Color.White.copy(alpha = 0.18f),
                                0.46f to Color.Transparent,
                                0.84f to Color.Black.copy(alpha = 0.10f),
                                1.00f to Color.Black.copy(alpha = 0.24f)
                            )
                        )
                    )
                    // Crisp top/bottom bevel creases where the wrap meets the crimped metallic caps
                    drawLine(
                        color = Color.Black.copy(alpha = 0.38f),
                        start = Offset(0f, 0.5f),
                        end = Offset(size.width, 0.5f),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color.Black.copy(alpha = 0.42f),
                        start = Offset(0f, size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Snap-lock shimmer flash when seated in the camera bay
                if (lockFlashAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        spec.highlightColor.copy(alpha = lockFlashAlpha * 0.30f),
                                        Color.White.copy(alpha = lockFlashAlpha * 0.20f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                // Loaded status LED pip in top-right corner when actively loaded
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (compact) 3.dp else 5.dp)
                            .size(if (compact) 5.dp else 7.dp)
                            .clip(CircleShape)
                            .background(ReadyLed)
                            .border(0.6.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
                    )
                }
            }

            // 4. Clean flat dark metallic bottom cap (4.dp tall)
            Box(
                modifier = Modifier
                    .width(capWidth)
                    .height(capHeight)
                    .clip(RoundedCornerShape(topStart = 1.dp, topEnd = 1.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                    .background(cylindricalShadeBrush(metalCapBase))
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(topStart = 1.dp, topEnd = 1.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
                    )
            )
        }
    }
}

/**
 * Golden 200 (kodak_gold_200): Full Kodak Yellow (#FFB800) cylindrical body,
 * Black (#1E1E20) bold vertical "GOLDEN 200" text cleanly inside the canister label (no red, no stray box).
 */
@Composable
private fun Golden200CylinderWrap(compact: Boolean) {
    val yellow = Color(0xFFFFB800)
    val black = Color(0xFF1E1E20)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cylindricalShadeBrush(yellow))
    ) {
        // Subtle black side vertical accent bar along the left edge
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = if (compact) 4.5.dp else 8.dp)
                .width(if (compact) 2.5.dp else 3.5.dp)
                .fillMaxHeight(0.76f)
                .clip(CircleShape)
                .background(black)
        )

        // Bold vertical "GOLDEN 200" lettering rotated cleanly inside the canister body
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = if (compact) 4.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "GOLDEN 200",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = if (compact) 8.sp else 13.5.sp,
                lineHeight = if (compact) 9.sp else 15.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = if (compact) 0.35.sp else 0.8.sp,
                color = black,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.rotateVertical()
            )
        }
    }
}

/**
 * Vivid 100 (kodak_ektar_100):
 * - Top 45%: Kodak Yellow (#FFB800) with bold "VIVID"
 * - Center 35%: Black (#1E1E20) band with bold "100"
 * - Bottom 20%: Red (#D32F2F) accent stripes & lining
 */
@Composable
private fun Vivid100EktarCylinderWrap(compact: Boolean) {
    val yellow = Color(0xFFFFB800)
    val black = Color(0xFF1E1E20)
    val red = Color(0xFFD32F2F)

    Column(modifier = Modifier.fillMaxSize()) {
        // Top 45% Kodak Yellow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
                .background(cylindricalShadeBrush(yellow))
                .padding(horizontal = if (compact) 4.dp else 7.dp, vertical = if (compact) 3.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "VIVID",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = if (compact) 8.5.sp else 14.sp,
                lineHeight = if (compact) 10.sp else 16.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.6.sp,
                color = black,
                maxLines = 1,
                softWrap = false
            )
        }

        // Center 35% Black band
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.35f)
                .background(cylindricalShadeBrush(black))
                .padding(horizontal = if (compact) 4.dp else 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "100",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = if (compact) 8.5.sp else 13.5.sp,
                lineHeight = if (compact) 10.sp else 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
        }

        // Bottom 20% Red accent stripes/linings
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.20f)
                .background(cylindricalShadeBrush(black))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.34f)
                    .background(cylindricalShadeBrush(red))
            )
            Spacer(modifier = Modifier.weight(0.18f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.48f)
                    .background(cylindricalShadeBrush(red))
            )
        }
    }
}

/**
 * Street 400 (kodak_trix_400): Matte Black (#1E1E20) cylindrical body with
 * Kodak Yellow (#FFB800) stripe and crisp White (#FFFFFF) label band showing only "STREET 400".
 */
@Composable
private fun Street400TrixCylinderWrap(compact: Boolean) {
    val black = Color(0xFF1E1E20)
    val yellow = Color(0xFFFFB800)
    val white = Color(0xFFFFFFFF)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cylindricalShadeBrush(black))
    ) {
        // Clean matte black top crown
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.26f)
        )

        // Iconic Kodak Yellow horizontal stripe
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 6.dp else 10.dp)
                .background(cylindricalShadeBrush(yellow))
        )

        // Crisp White label band showing only "STREET 400"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.44f)
                .background(cylindricalShadeBrush(white))
                .padding(horizontal = if (compact) 3.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "STREET",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = if (compact) 7.5.sp else 12.5.sp,
                    lineHeight = if (compact) 9.sp else 14.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp,
                    color = black,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "400",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = if (compact) 7.5.sp else 12.sp,
                    lineHeight = if (compact) 9.sp else 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = black,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Bottom matte black band with subtle yellow pin-stripe
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.22f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(if (compact) 2.dp else 3.dp)
                    .clip(CircleShape)
                    .background(yellow)
            )
        }
    }
}

/**
 * Pastel 400 (fujicolor_pro_400h): Purple (#7B4B94) primary cylindrical body
 * with clean White (#FFFFFF) top band and crisp white "PASTEL 400" typography.
 */
@Composable
private fun Pastel400PurpleCylinderWrap(compact: Boolean) {
    val purple = Color(0xFF7B4B94)
    val white = Color(0xFFFFFFFF)

    Column(modifier = Modifier.fillMaxSize()) {
        // Clean white top band (no leftover stock code)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.24f)
                .background(cylindricalShadeBrush(white))
        )

        // Primary Purple cylindrical body with crisp white "PASTEL 400"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.76f)
                .background(cylindricalShadeBrush(purple))
                .padding(horizontal = if (compact) 4.dp else 7.dp, vertical = if (compact) 4.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(1.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "PASTEL",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = if (compact) 8.sp else 13.sp,
                    lineHeight = if (compact) 9.5.sp else 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    color = white,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "400",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = if (compact) 9.5.sp else 15.sp,
                    lineHeight = if (compact) 11.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = white,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(if (compact) 2.dp else 3.dp)
                    .clip(CircleShape)
                    .background(white.copy(alpha = 0.82f))
            )
        }
    }
}

/**
 * Photo Booth (photo_booth_strip): Wrapped crimson red (#D32F2F) upper half and
 * warm cream (#F4F1EA) lower half with bold "BOOTH" header at the top, a centered
 * 4-frame vertical photo-booth strip icon straddling the seam, and "4 SHOTS" at the bottom.
 */
@Composable
private fun PhotoBoothCylinderWrap(compact: Boolean) {
    val crimson = Color(0xFFD32F2F)
    val cream = Color(0xFFF4F1EA)
    val inkDark = Color(0xFF1E1E20)

    Box(modifier = Modifier.fillMaxSize()) {
        // Two-tone split cylindrical wrap: Crimson top (~48%) + Cream bottom (~52%)
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.48f)
                    .background(cylindricalShadeBrush(crimson))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.52f)
                    .background(cylindricalShadeBrush(cream))
            )
        }

        // Foreground printed label elements: BOOTH top, 4-frame strip centered, 4 SHOTS bottom
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    vertical = if (compact) 4.dp else 7.dp,
                    horizontal = if (compact) 3.dp else 6.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "BOOTH",
                fontFamily = SpaceGroteskFontFamily,
                fontSize = if (compact) 9.sp else 15.sp,
                lineHeight = if (compact) 10.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (compact) 0.5.sp else 0.9.sp,
                color = cream,
                maxLines = 1,
                softWrap = false
            )

            // Center 4-stacked-frame vertical photo-booth strip icon straddling the red/cream seam
            val stripW = if (compact) 14.dp else 23.dp
            val stripH = if (compact) 38.dp else 62.dp
            Canvas(
                modifier = Modifier.size(width = stripW, height = stripH)
            ) {
                val strokePx = (if (compact) 0.9.dp else 1.4.dp).toPx()
                // Crisp cream photo-booth strip paper + dark outline
                drawRect(
                    color = cream,
                    topLeft = Offset.Zero,
                    size = size
                )
                drawRect(
                    color = inkDark,
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    style = Stroke(width = strokePx)
                )

                // 4 evenly stacked dark square photo-booth frames with classic slight bottom chin
                val padX = size.width * 0.16f
                val padTop = size.height * 0.055f
                val padBottom = size.height * 0.115f
                val frameW = size.width - padX * 2f
                val gap = size.height * 0.036f
                val availableH = size.height - padTop - padBottom - gap * 3f
                val frameH = (availableH / 4f).coerceAtMost(frameW * 1.05f)
                val totalFramesH = frameH * 4f + gap * 3f
                val startY = padTop + ((size.height - padTop - padBottom - totalFramesH) / 2f).coerceAtLeast(0f)

                for (i in 0 until 4) {
                    val fy = startY + i * (frameH + gap)
                    drawRect(
                        color = inkDark,
                        topLeft = Offset(padX, fy),
                        size = Size(frameW, frameH)
                    )
                }
            }

            Text(
                text = "4 SHOTS",
                fontFamily = SpaceGroteskFontFamily,
                fontSize = if (compact) 7.5.sp else 12.sp,
                lineHeight = if (compact) 9.sp else 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (compact) 0.35.sp else 0.7.sp,
                color = inkDark,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Standard brand-colored 3D cylindrical wrap driven by `cartridgeColorHex` (primary body)
 * and `cartridgeAccentHex` (top accent band + trim), covering Portrait 400, Snap 400,
 * Fun 800, Mini Crisp, Polaroid 600, Sepia B&W, Double Vision, VHS Retro, Photo Booth, etc.
 */
@Composable
private fun StandardBrandedCylinderWrap(
    spec: CartridgeVisualSpec,
    packName: String,
    compact: Boolean
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Top accent band (`cartridgeAccentHex`) with cylindrical shading
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (spec.isoTag.isNotEmpty()) 0.28f else 0.22f)
                .background(cylindricalShadeBrush(spec.accentColor))
                .padding(horizontal = if (compact) 3.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (spec.isoTag.isNotEmpty()) {
                Text(
                    text = spec.isoTag,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = if (compact) 7.sp else 10.5.sp,
                    lineHeight = if (compact) 8.5.sp else 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    color = spec.accentInk,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Main brand-colored cylindrical body (`cartridgeColorHex`)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (spec.isoTag.isNotEmpty()) 0.72f else 0.78f)
                .background(cylindricalShadeBrush(spec.bodyColor))
                .padding(horizontal = if (compact) 3.dp else 6.dp, vertical = if (compact) 4.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(1.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val isTwoLineCode = spec.stockCode.contains('\n')
                Text(
                    text = spec.stockCode,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = when {
                        isTwoLineCode && compact -> 7.5.sp
                        isTwoLineCode -> 12.5.sp
                        compact -> 7.5.sp
                        else -> 12.5.sp
                    },
                    lineHeight = when {
                        isTwoLineCode && compact -> 9.5.sp
                        isTwoLineCode -> 15.sp
                        compact -> 9.sp
                        else -> 14.5.sp
                    },
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp,
                    color = spec.bodyInk,
                    textAlign = TextAlign.Center,
                    maxLines = if (isTwoLineCode) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact && spec.isoTag.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = packName.uppercase(Locale.US),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 7.5.sp,
                        lineHeight = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        color = spec.bodyInk.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (spec.useRainbowSpine) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(if (compact) 3.dp else 4.5.dp)
                        .clip(CircleShape)
                ) {
                    listOf(StripePurple, StripeGreen, StripeYellow, StripeRed).forEach { c ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(c)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(if (compact) 2.5.dp else 3.5.dp)
                        .clip(CircleShape)
                        .background(spec.accentColor)
                        .border(
                            width = 0.5.dp,
                            color = spec.bodyInk.copy(alpha = 0.16f),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

/**
 * Rotates text -90 degrees and swaps measured width/height so vertical canister text
 * (like Kodak Gold 200) centers cleanly along the cylinder's vertical axis.
 */
private fun Modifier.rotateVertical(): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(
                minWidth = constraints.minHeight,
                maxWidth = constraints.maxHeight,
                minHeight = constraints.minWidth,
                maxHeight = constraints.maxWidth
            )
        )
        layout(placeable.height, placeable.width) {
            placeable.place(
                x = -(placeable.width - placeable.height) / 2,
                y = -(placeable.height - placeable.width) / 2
            )
        }
    }
    .rotate(-90f)

/**
 * Vertical dark metallic & felt-lined velvet light-trap slot hugging the left wall of the
 * 35mm canister where the perforated film leader emerges.
 */
@Composable
private fun VelvetLightTrapSlot(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())

        // Outer dark gunmetal light-trap housing flange
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF16171B),
                    0.45f to Color(0xFF343740),
                    0.85f to Color(0xFF22242A),
                    1.00f to Color(0xFF101114)
                )
            ),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = corner
        )

        // Recessed matte-black velvet light-trap slit along the left exit edge
        val velvetW = (w * 0.38f).coerceAtLeast(1.4.dp.toPx())
        drawRoundRect(
            color = Color(0xFF090A0C),
            topLeft = Offset(0.5.dp.toPx(), h * 0.04f),
            size = Size(velvetW, h * 0.92f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )

        // Subtle metallic specular highlight along the flange spine
        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = Offset(w * 0.56f, 1.5.dp.toPx()),
            end = Offset(w * 0.56f, h - 1.5.dp.toPx()),
            strokeWidth = 0.75.dp.toPx()
        )
    }
}

/**
 * Translucent warm brown 35mm celluloid film-leader tongue (`#7A4928`) emerging horizontally
 * leftward from the canister's side velvet light-trap slot, with the authentic stepped 35mm
 * leader taper and punched sprocket holes along the top and bottom film rails.
 */
@Composable
private fun SideFilmLeaderTongue(
    compact: Boolean,
    slotOverlapFraction: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val visibleW = w * (1f - slotOverlapFraction)

        // Authentic horizontal 35mm leader silhouette extending LEFTWARD from the velvet slot (x = w -> 0):
        // Full 35mm height emerging from the right slot, smooth S-curve taper on the upper edge
        // down into the iconic rounded half-width leading tongue along the bottom rail.
        val leaderPath = Path().apply {
            moveTo(w, 0f)
            lineTo(visibleW * 0.38f, 0f)
            cubicTo(
                visibleW * 0.24f, 0f,
                visibleW * 0.26f, h * 0.42f,
                visibleW * 0.14f, h * 0.44f
            )
            cubicTo(
                0f, h * 0.46f,
                0f, h * 0.96f,
                visibleW * 0.16f, h
            )
            lineTo(w, h)
            close()
        }

        // Subtle drop shadow directly beneath the celluloid strip
        drawPath(
            path = leaderPath,
            color = Color.Black.copy(alpha = 0.36f)
        )

        // Warm brown celluloid (#7A4928) with glossy vertical sheen across the 35mm film band
        drawPath(
            path = leaderPath,
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF56331C),
                    0.26f to Color(0xFF945A34),
                    0.62f to Color(0xFF7A4928),
                    1.00f to Color(0xFF4F2E19)
                )
            )
        )

        // Soft cast shadow emerging out of the velvet light-trap slot on the right
        drawPath(
            path = leaderPath,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.62f to Color.Transparent,
                    0.86f to Color.Black.copy(alpha = 0.24f),
                    1.00f to Color.Black.copy(alpha = 0.52f)
                )
            )
        )

        // Subtle acetate edge rim highlight
        drawPath(
            path = leaderPath,
            color = Color(0xFFD8A882).copy(alpha = 0.25f),
            style = Stroke(width = 0.75.dp.toPx())
        )

        // Punched 35mm sprocket-hole cutouts running horizontally along top & bottom film rails
        val holeW = (if (compact) 2.5.dp else 4.8.dp).toPx()
        val holeH = (if (compact) 3.4.dp else 6.0.dp).toPx()
        val holeCorner = CornerRadius((holeW * 0.28f).coerceAtLeast(0.7.dp.toPx()), (holeW * 0.28f).coerceAtLeast(0.7.dp.toPx()))
        val holeFill = Color(0xFF101013).copy(alpha = 0.92f)
        val holeRim = Color(0xFFE6BE9E).copy(alpha = 0.22f)

        val topY = h * 0.08f
        val bottomY = h - holeH - h * 0.08f

        // Top rail sprocket holes (positioned safely on the full-height shoulder before the S-taper)
        val topXFractions = if (compact) listOf(0.68f) else listOf(0.76f, 0.49f)
        topXFractions.forEach { xf ->
            val px = (visibleW * xf - holeW / 2f).coerceIn(visibleW * 0.38f, visibleW - holeW - 1.dp.toPx())
            drawRoundRect(holeFill, Offset(px, topY), Size(holeW, holeH), holeCorner)
            drawRoundRect(holeRim, Offset(px, topY), Size(holeW, holeH), holeCorner, style = Stroke(0.5.dp.toPx()))
        }

        // Bottom rail sprocket holes (extending further left along the lower tongue)
        val bottomXFractions = if (compact) listOf(0.68f, 0.28f) else listOf(0.76f, 0.49f, 0.22f)
        bottomXFractions.forEach { xf ->
            val px = (visibleW * xf - holeW / 2f).coerceIn(visibleW * 0.12f, visibleW - holeW - 1.dp.toPx())
            drawRoundRect(holeFill, Offset(px, bottomY), Size(holeW, holeH), holeCorner)
            drawRoundRect(holeRim, Offset(px, bottomY), Size(holeW, holeH), holeCorner, style = Stroke(0.5.dp.toPx()))
        }
    }
}
