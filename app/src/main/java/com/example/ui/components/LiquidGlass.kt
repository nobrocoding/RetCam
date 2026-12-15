package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RetCamWarmAmber
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/**
 * Ambient [LayerBackdrop] provided by top-level screen / sheet containers so foreground
 * Liquid Glass controls can refract the underlying surface cleanly without render recursion.
 * Always `null` on API < 33 where the frosted specular glass fallback is rendered instead.
 */
val LocalRetCamBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * Wraps a screen or sheet with a dedicated sibling [LayerBackdrop] background layer on API 33+
 * (powered by `io.github.kyant0:backdrop`), and a clean solid/subtle ambient background on API < 33.
 * Because the backdrop is strictly a sibling behind [content], foreground `drawBackdrop` calls
 * never trigger recursive layer capture.
 */
@Composable
fun LiquidGlassBackdropContainer(
    backgroundColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    showAmbientSheen: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val backdrop = rememberLayerBackdrop()
        Box(modifier = modifier) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .layerBackdrop(backdrop)
                    .background(backgroundColor)
            ) {
                if (showAmbientSheen) {
                    LiquidGlassAmbientBacking(isDark = isDark)
                }
            }
            CompositionLocalProvider(LocalRetCamBackdrop provides backdrop) {
                content()
            }
        }
    } else {
        Box(
            modifier = modifier.background(backgroundColor)
        ) {
            if (showAmbientSheen) {
                LiquidGlassAmbientBacking(isDark = isDark)
            }
            CompositionLocalProvider(LocalRetCamBackdrop provides null) {
                content()
            }
        }
    }
}

/**
 * Very subtle warm/cool ambient luminance gradients behind the backdrop so refractive Liquid Glass
 * lenses catch delicate edge light without altering RetCam's `#F8F7F4` / `#1E1E20` palette.
 */
@Composable
private fun LiquidGlassAmbientBacking(isDark: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val topGlow = if (isDark) {
            Color(0xFF34363E).copy(alpha = 0.24f)
        } else {
            Color.White.copy(alpha = 0.55f)
        }
        val warmGlow = if (isDark) {
            RetCamWarmAmber.copy(alpha = 0.055f)
        } else {
            Color(0xFFEBE5DA).copy(alpha = 0.42f)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(topGlow, Color.Transparent),
                center = Offset(w * 0.22f, h * 0.14f),
                radius = maxOf(w, h) * 0.52f
            ),
            radius = maxOf(w, h) * 0.52f,
            center = Offset(w * 0.22f, h * 0.14f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(warmGlow, Color.Transparent),
                center = Offset(w * 0.84f, h * 0.72f),
                radius = maxOf(w, h) * 0.55f
            ),
            radius = maxOf(w, h) * 0.55f,
            center = Offset(w * 0.84f, h * 0.72f)
        )
    }
}

/**
 * Core RetCam Liquid Glass surface modifier.
 *
 * - On Android 13+ (API 33+) when a [LayerBackdrop] is available, renders true optical
 *   refraction (`lens`), vibrancy, Gaussian `blur`, directional SDF `Highlight`, and soft `Shadow`
 *   using `Kyant0/AndroidLiquidGlass` (`com.kyant.backdrop`).
 * - On API < 33 (or when no backdrop is present), falls back cleanly to a multi-layer frosted
 *   glass surface with translucent sheen gradient, specular rim border, and soft elevation shadow.
 */
fun Modifier.retCamLiquidGlass(
    shape: Shape,
    tint: Color,
    isDark: Boolean,
    accentRimColor: Color? = null,
    blurRadius: Dp = 14.dp,
    refractionHeight: Dp = 9.dp,
    refractionAmount: Dp = 16.dp,
    shadowRadius: Dp = 10.dp,
    shadowAlpha: Float = if (isDark) 0.34f else 0.12f,
    highlightAlpha: Float = if (isDark) 0.42f else 0.78f,
    chromaticAberration: Boolean = false,
    backdropOverride: LayerBackdrop? = null
): Modifier = composed {
    val activeBackdrop = backdropOverride ?: LocalRetCamBackdrop.current

    val rimBrush = remember(isDark, accentRimColor) {
        if (accentRimColor != null) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.52f else 0.82f),
                    accentRimColor.copy(alpha = if (isDark) 0.70f else 0.55f),
                    accentRimColor.copy(alpha = if (isDark) 0.45f else 0.38f)
                )
            )
        } else if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.11f),
                    Color.White.copy(alpha = 0.06f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0xFFDAD7CE).copy(alpha = 0.65f),
                    Color.White.copy(alpha = 0.78f)
                )
            )
        }
    }

    val sheenTop = if (isDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.52f)
    val sheenBottom = if (isDark) Color.Black.copy(alpha = 0.08f) else Color(0xFFDEDBD2).copy(alpha = 0.14f)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activeBackdrop != null) {
        this
            .drawBackdrop(
                backdrop = activeBackdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(blurRadius.toPx())
                    lens(
                        refractionHeight = refractionHeight.toPx(),
                        refractionAmount = refractionAmount.toPx(),
                        depthEffect = true,
                        chromaticAberration = chromaticAberration
                    )
                },
                highlight = {
                    Highlight(
                        width = 1.dp,
                        blurRadius = 1.5.dp,
                        alpha = highlightAlpha
                    )
                },
                shadow = {
                    if (shadowRadius > 0.dp) {
                        Shadow(
                            radius = shadowRadius,
                            offset = DpOffset(0.dp, (shadowRadius.value * 0.28f).dp),
                            color = Color.Black.copy(alpha = shadowAlpha)
                        )
                    } else {
                        null
                    }
                },
                onDrawSurface = {
                    drawRect(color = tint)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(sheenTop, Color.Transparent, sheenBottom)
                        )
                    )
                }
            )
            .border(width = 1.dp, brush = rimBrush, shape = shape)
    } else {
        // Clean frosted specular glass fallback for API 24–32
        val fallbackShadow = (shadowRadius * 0.55f).coerceIn(0.dp, 8.dp)
        val fallbackFillBrush = Brush.verticalGradient(
            colors = listOf(
                if (isDark) tint.copy(alpha = (tint.alpha + 0.12f).coerceAtMost(0.94f))
                else Color.White.copy(alpha = (tint.alpha + 0.12f).coerceAtMost(0.94f)),
                tint.copy(alpha = (tint.alpha + 0.08f).coerceAtMost(0.92f)),
                if (isDark) tint.copy(alpha = (tint.alpha + 0.14f).coerceAtMost(0.96f))
                else tint.copy(alpha = (tint.alpha + 0.06f).coerceAtMost(0.90f))
            )
        )
        this
            .then(
                if (fallbackShadow > 0.dp) {
                    Modifier.shadow(
                        elevation = fallbackShadow,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = shadowAlpha),
                        spotColor = Color.Black.copy(alpha = (shadowAlpha * 1.15f).coerceAtMost(0.5f))
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(fallbackFillBrush)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
    }
}

/**
 * Circular Liquid Glass icon button matching the attached renders (Settings gear, Back arrow,
 * Close button, and Home Camera Flash/Aspect/Film/Flip controls).
 */
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    enabled: Boolean = true,
    tint: Color? = null,
    accentRimColor: Color? = null,
    shadowRadius: Dp = 9.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "liquid_glass_circle_scale"
    )
    val resolvedTint = tint ?: if (palette.isDark) {
        if (enabled) Color(0xFF282A30).copy(alpha = 0.72f) else Color(0xFF1D1E22).copy(alpha = 0.56f)
    } else {
        if (enabled) Color(0xFFFDFCFA).copy(alpha = 0.74f) else Color(0xFFEBE8E0).copy(alpha = 0.58f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = resolvedTint,
                isDark = palette.isDark,
                accentRimColor = accentRimColor,
                blurRadius = 12.dp,
                refractionHeight = 8.dp,
                refractionAmount = 14.dp,
                shadowRadius = if (isPressed) 3.dp else shadowRadius
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        content()
    }
}

/**
 * Elevated Liquid Glass card used for Settings sections (`APPEARANCE`, `CAMERA & FEEDBACK`,
 * `FILM PACKS`, `ABOUT`) and Creator cards.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    tint: Color? = null,
    accentRimColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalRetCamPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedTint = tint ?: if (palette.isDark) {
        Color(0xFF222429).copy(alpha = 0.76f)
    } else {
        Color(0xFFFCFBF8).copy(alpha = 0.78f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .retCamLiquidGlass(
                shape = shape,
                tint = resolvedTint,
                isDark = palette.isDark,
                accentRimColor = accentRimColor,
                blurRadius = 16.dp,
                refractionHeight = 10.dp,
                refractionAmount = 18.dp,
                shadowRadius = if (palette.isDark) 8.dp else 11.dp,
                shadowAlpha = if (palette.isDark) 0.34f else 0.09f
            )
    ) {
        content()
    }
}

/**
 * Apple / iOS-style Liquid Glass sliding segmented control used in Settings (`System | Dark | Light`,
 * `10 Days | 30 Days | 90 Days`) and Film Packs (`Film Packs | Film Pack Creator`).
 */
@Composable
fun <T> LiquidGlassSegmentedControl(
    options: List<Triple<T, String, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    fontSize: TextUnit = 13.5.sp,
    useAmberPill: Boolean = true
) {
    val palette = LocalRetCamPalette.current
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val trackBg = if (palette.isDark) {
        Color(0xFF15161A).copy(alpha = 0.76f)
    } else {
        Color(0xFFE7E5DF).copy(alpha = 0.82f)
    }
    val trackBorder = if (palette.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color(0xFFD5D2CA).copy(alpha = 0.85f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackBg)
            .border(1.dp, trackBorder, CircleShape)
            .padding(3.5.dp)
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "lg_segment_pill_offset"
        )

        val pillTint = when {
            useAmberPill -> palette.settingsAccent.copy(alpha = 0.90f)
            palette.isDark -> Color(0xFF3E4048).copy(alpha = 0.78f)
            else -> Color(0xFFFFFFFF).copy(alpha = 0.88f)
        }
        val pillAccentRim = if (useAmberPill) palette.settingsAccent else null

        // Glossy sliding Liquid Glass pill
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .retCamLiquidGlass(
                    shape = CircleShape,
                    tint = pillTint,
                    isDark = if (useAmberPill) false else palette.isDark,
                    accentRimColor = pillAccentRim,
                    blurRadius = 10.dp,
                    refractionHeight = 6.dp,
                    refractionAmount = 12.dp,
                    shadowRadius = 7.dp,
                    shadowAlpha = if (useAmberPill) 0.24f else if (palette.isDark) 0.34f else 0.11f,
                    highlightAlpha = if (useAmberPill) 0.60f else 0.76f
                )
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (value, label, tag) ->
                val isSelected = selected == value
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (isPressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessHigh),
                    label = "lg_segment_scale_$tag"
                )
                val targetTextColor = when {
                    isSelected && useAmberPill -> PureWhite
                    isSelected && !useAmberPill -> if (palette.isDark) PureWhite else palette.settingsInk
                    else -> if (palette.isDark) Color(0xFFAEB1BA) else palette.settingsInk.copy(alpha = 0.82f)
                }
                val textColor by animateColorAsState(
                    targetValue = targetTextColor,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    label = "lg_segment_text_$tag"
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onSelect(value) }
                        )
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .padding(horizontal = 8.dp)
                        .testTag(tag)
                ) {
                    Text(
                        text = label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = fontSize,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        lineHeight = 18.sp,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Tactile Liquid Glass toggle switch matching the Settings render:
 * warm amber (`#E87A3E`) track when checked and a glossy translucent specular glass thumb.
 */
@Composable
fun LiquidGlassPillSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val trackWidth = 54.dp
    val trackHeight = 31.dp

    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.settingsAccent else palette.settingsSwitchOffTrack,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "lg_switch_track"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) {
            palette.settingsAccent.copy(alpha = 0.85f)
        } else {
            palette.settingsSwitchOffBorder.copy(alpha = 0.55f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "lg_switch_border"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 25.dp else 21.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "lg_switch_thumb_size"
    )
    val thumbOffsetX by animateDpAsState(
        targetValue = if (checked) 26.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "lg_switch_thumb_offset"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        trackColor.copy(alpha = 0.92f),
                        trackColor
                    )
                )
            )
            .border(1.dp, trackBorder, CircleShape)
    ) {
        // Glossy translucent Liquid Glass thumb with specular dome reflection
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetX)
                .size(thumbSize)
                .shadow(
                    elevation = if (checked) 3.dp else 1.5.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.25f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = if (checked) {
                            listOf(
                                PureWhite.copy(alpha = 0.96f),
                                Color(0xFFF6ECE6).copy(alpha = 0.88f),
                                palette.settingsAccent.copy(alpha = 0.24f)
                            )
                        } else {
                            listOf(
                                PureWhite.copy(alpha = if (palette.isDark) 0.75f else 0.92f),
                                if (palette.isDark) Color(0xFF9EA2AD).copy(alpha = 0.85f)
                                else Color(0xFFE3E0D7).copy(alpha = 0.85f)
                            )
                        },
                        center = Offset(10f, 8f),
                        radius = 48f
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            PureWhite.copy(alpha = 0.95f),
                            PureWhite.copy(alpha = 0.35f)
                        )
                    ),
                    shape = CircleShape
                )
        )
    }
}
