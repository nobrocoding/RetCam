package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RetCamWarmAmber

/**
 * Live normalized phone tilt (`Offset(tiltX, tiltY)` in `-1f..1f`) provided via
 * [LocalLiquidGlassTilt] so all Liquid Glass `1.dp` specular rims shift naturally as the phone tilts.
 * Consumers read `.value` strictly inside `drawWithCache` / `onDrawWithContent` so tilting triggers
 * zero Compose recompositions and stays locked at 60–120 fps.
 */
val LocalLiquidGlassTilt = compositionLocalOf<State<Offset>> {
    mutableStateOf(Offset(-0.26f, -0.78f))
}

/**
 * When `true` in Light Mode, gives all Liquid Glass buttons, pills, segmented controls, and toggles
 * a subtle smoked/darker glass tint (`Color.Black.copy(alpha = 0.08f)`) with a crisp `1.dp`
 * specular rim so they contrast cleanly against `#F8F7F4` off-white backgrounds.
 */
val LocalInverseLightLiquidGlass = compositionLocalOf { false }

@Composable
fun rememberGyroGlassTilt(enabled: Boolean = true): State<Offset> {
    val context = LocalContext.current
    val tiltState = remember { mutableStateOf(Offset(-0.26f, -0.78f)) }

    DisposableEffect(enabled, context) {
        if (!enabled) {
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            if (sm == null || sensor == null) {
                onDispose { }
            } else {
                val rotMatrix = FloatArray(9)
                val remapped = FloatArray(9)
                val orient = FloatArray(3)
                var smoothX = -0.26f
                var smoothY = -0.78f
                var initialized = false
                var lastDispatchNs = 0L

                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val nowNs = event.timestamp
                        if (nowNs - lastDispatchNs < 16_000_000L) return // ~60 Hz max cap
                        lastDispatchNs = nowNs

                        var rawX = 0f
                        var rawY = -0.6f

                        when (event.sensor.type) {
                            Sensor.TYPE_ROTATION_VECTOR -> {
                                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                                SensorManager.remapCoordinateSystem(
                                    rotMatrix,
                                    SensorManager.AXIS_X,
                                    SensorManager.AXIS_Z,
                                    remapped
                                )
                                SensorManager.getOrientation(remapped, orient)
                                // orient[2] = roll (-pi/2..pi/2), orient[1] = pitch (-pi/2..pi/2)
                                val rollDeg = Math.toDegrees(orient[2].toDouble()).toFloat()
                                val pitchDeg = Math.toDegrees(orient[1].toDouble()).toFloat()
                                rawX = (rollDeg / 38f).coerceIn(-1f, 1f)
                                // Center natural upright handheld angle around ~20° so neutral light falls from top-left
                                rawY = ((pitchDeg - 18f) / 38f).coerceIn(-1f, 1f)
                            }

                            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                                val gx = event.values[0]
                                val gy = event.values[1]
                                val gz = event.values[2]
                                val mag = sqrt((gx * gx + gy * gy + gz * gz).toDouble())
                                    .toFloat()
                                    .coerceAtLeast(1f)
                                val rollDeg = Math.toDegrees(atan2(gx.toDouble(), gy.toDouble())).toFloat()
                                val horiz = sqrt((gx * gx + gy * gy).toDouble())
                                val pitchDeg = Math.toDegrees(atan2(gz.toDouble(), horiz)).toFloat()
                                rawX = ((rollDeg / 40f) + (-gx / mag) * 0.25f).coerceIn(-1f, 1f)
                                rawY = ((pitchDeg - 22f) / 40f).coerceIn(-1f, 1f)
                            }
                        }

                        if (!initialized) {
                            smoothX = rawX
                            smoothY = rawY
                            initialized = true
                        } else {
                            val alpha = 0.16f
                            smoothX += alpha * (rawX - smoothX)
                            smoothY += alpha * (rawY - smoothY)
                        }

                        val cur = tiltState.value
                        if (abs(smoothX - cur.x) > 0.008f || abs(smoothY - cur.y) > 0.008f) {
                            tiltState.value = Offset(smoothX, smoothY)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                onDispose {
                    sm.unregisterListener(listener)
                }
            }
        }
    }

    return tiltState
}

/**
 * Shared Apple/iOS-style spring specification used across all sliding Liquid Glass indicators,
 * segmented pills, and toggle thumbs.
 */
val LiquidGlassSpringSpecDp = spring<Dp>(
    dampingRatio = 0.72f,
    stiffness = Spring.StiffnessMediumLow
)

val LiquidGlassSpringSpecColor = spring<Color>(
    dampingRatio = 0.78f,
    stiffness = Spring.StiffnessMediumLow
)

/**
 * Lightweight ambient container (no offscreen `LayerBackdrop` or GPU `RenderEffect` capture)
 * so RetCam runs at a locked 60–120 fps across camera preview and scrolling grids.
 */
@Composable
fun LiquidGlassBackdropContainer(
    backgroundColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    showAmbientSheen: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.background(backgroundColor)
    ) {
        if (showAmbientSheen) {
            LiquidGlassAmbientBacking(isDark = isDark)
        }
        content()
    }
}

/**
 * Very subtle warm/cool ambient luminance gradients behind screens/sheets.
 */
@Composable
internal fun LiquidGlassAmbientBacking(isDark: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val topGlow = if (isDark) {
            Color(0xFF34363E).copy(alpha = 0.22f)
        } else {
            Color.White.copy(alpha = 0.52f)
        }
        val warmGlow = if (isDark) {
            RetCamWarmAmber.copy(alpha = 0.05f)
        } else {
            Color(0xFFEBE5DA).copy(alpha = 0.38f)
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
 * Core RetCam Liquid Glass surface modifier using lightweight, zero-lag Compose frosted glass:
 * - Subtle outer shadow (`Modifier.shadow`)
 * - Multi-stop translucent frosted gradient fill + curved top specular sheen + inner edge lip
 * - Gyroscope-reactive `1.dp` specular rim `Brush.linearGradient` driven in the Draw phase
 *   by [LocalLiquidGlassTilt] with zero recomposition overhead for locked 60–120 fps performance.
 */
@Composable
@Suppress("UNUSED_PARAMETER")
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
    enableBackdropRefraction: Boolean = true,
    allowInverseInLightMode: Boolean = true
): Modifier {
    val tiltState = LocalLiquidGlassTilt.current
    val inverseLightGlass = LocalInverseLightLiquidGlass.current &&
        !isDark &&
        allowInverseInLightMode &&
        accentRimColor == null
    val elevationDp = (shadowRadius * 0.58f).coerceIn(0.dp, 8.dp)

    val topGlassColor = when {
        accentRimColor != null -> Color.White.copy(alpha = 0.28f).compositeOver(tint)
        inverseLightGlass -> Color.Black.copy(alpha = 0.05f)
        isDark -> Color.White.copy(alpha = 0.16f).compositeOver(tint.copy(alpha = tint.alpha.coerceIn(0.42f, 0.64f)))
        else -> Color.White.copy(alpha = 0.56f).compositeOver(tint.copy(alpha = tint.alpha.coerceIn(0.30f, 0.52f)))
    }
    val coreGlassColor = when {
        accentRimColor != null -> tint.copy(alpha = tint.alpha.coerceIn(0.72f, 0.88f))
        inverseLightGlass -> Color.Black.copy(alpha = 0.08f)
        isDark -> tint.copy(alpha = tint.alpha.coerceIn(0.40f, 0.60f))
        else -> tint.copy(alpha = tint.alpha.coerceIn(0.28f, 0.48f))
    }
    val bottomGlassColor = when {
        accentRimColor != null -> Color.Black.copy(alpha = 0.12f).compositeOver(tint.copy(alpha = tint.alpha.coerceIn(0.70f, 0.86f)))
        inverseLightGlass -> Color.Black.copy(alpha = 0.12f)
        isDark -> Color.Black.copy(alpha = 0.22f).compositeOver(tint.copy(alpha = tint.alpha.coerceIn(0.42f, 0.62f)))
        else -> Color(0xFFDAD5C9).copy(alpha = 0.34f).compositeOver(tint.copy(alpha = tint.alpha.coerceIn(0.32f, 0.50f)))
    }

    val rimColor0: Color
    val rimColor1: Color
    val rimColor2: Color
    val rimColor3: Color
    if (accentRimColor != null) {
        rimColor0 = Color.White.copy(alpha = if (isDark) 0.88f else 0.96f)
        rimColor1 = accentRimColor.copy(alpha = if (isDark) 0.82f else 0.68f)
        rimColor2 = accentRimColor.copy(alpha = if (isDark) 0.28f else 0.32f)
        rimColor3 = Color.White.copy(alpha = if (isDark) 0.56f else 0.78f)
    } else if (inverseLightGlass) {
        rimColor0 = Color.White.copy(alpha = 0.96f)
        rimColor1 = Color.White.copy(alpha = 0.44f)
        rimColor2 = Color.Black.copy(alpha = 0.16f)
        rimColor3 = Color.White.copy(alpha = 0.82f)
    } else if (isDark) {
        rimColor0 = Color.White.copy(alpha = (highlightAlpha * 1.18f).coerceIn(0.48f, 0.88f))
        rimColor1 = Color.White.copy(alpha = 0.22f)
        rimColor2 = Color.White.copy(alpha = 0.06f)
        rimColor3 = Color.White.copy(alpha = 0.44f)
    } else {
        rimColor0 = Color.White.copy(alpha = 0.99f)
        rimColor1 = Color.White.copy(alpha = 0.38f)
        rimColor2 = Color(0xFFB5B0A3).copy(alpha = 0.48f)
        rimColor3 = Color.White.copy(alpha = 0.92f)
    }

    val topSheenAlpha = when {
        accentRimColor != null -> 0.32f
        inverseLightGlass -> 0.40f
        isDark -> 0.24f
        else -> 0.68f
    }
    val bottomInnerRimAlpha = when {
        accentRimColor != null -> 0.18f
        inverseLightGlass -> 0.22f
        isDark -> 0.12f
        else -> 0.38f
    }
    val outerBevelStrokeColor = when {
        accentRimColor != null -> accentRimColor.copy(alpha = 0.28f)
        inverseLightGlass -> Color.Black.copy(alpha = 0.14f)
        isDark -> Color.Black.copy(alpha = 0.26f)
        else -> Color(0xFF9E998B).copy(alpha = 0.22f)
    }

    return this
        .then(
            if (elevationDp > 0.dp) {
                Modifier.shadow(
                    elevation = elevationDp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = shadowAlpha),
                    spotColor = Color.Black.copy(alpha = (shadowAlpha * 1.25f).coerceAtMost(0.48f))
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .drawWithCache {
            val w = size.width
            val h = size.height
            val outline = shape.createOutline(size, layoutDirection, this)
            val strokePx = 2.1.dp.toPx() // centered on clip boundary -> crisp ~1.dp inner specular rim
            val fineEdgeStrokePx = 1.dp.toPx()
            val halfW = w * 0.5f
            val halfH = h * 0.5f
            val halfDiag = hypot(halfW, halfH).coerceAtLeast(1f)

            val fillBrush = Brush.verticalGradient(
                0f to topGlassColor,
                0.44f to coreGlassColor,
                1f to bottomGlassColor
            )
            // Convex optical lens edge refraction depth
            val lensDepthBrush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    if (isDark) Color.Black.copy(alpha = 0.16f) else Color(0xFFC8C3B6).copy(alpha = 0.16f)
                ),
                center = Offset(halfW, halfH),
                radius = maxOf(w, h).coerceAtLeast(2f) * 0.62f
            )
            val sheenHeight = (h * 0.48f).coerceAtLeast(1f)
            val topSheenBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = topSheenAlpha),
                    Color.White.copy(alpha = topSheenAlpha * 0.28f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = sheenHeight
            )
            val bottomLipStart = (h * 0.70f).coerceAtLeast(0f)
            val bottomBounceBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = bottomInnerRimAlpha)
                ),
                startY = bottomLipStart,
                endY = h.coerceAtLeast(bottomLipStart + 1f)
            )
            val rimColors = listOf(rimColor0, rimColor1, rimColor2, rimColor3)

            onDrawWithContent {
                drawRect(brush = fillBrush)
                drawRect(brush = lensDepthBrush)
                drawRect(
                    brush = topSheenBrush,
                    size = Size(w, sheenHeight)
                )
                drawRect(
                    brush = bottomBounceBrush,
                    topLeft = Offset(0f, bottomLipStart),
                    size = Size(w, (h - bottomLipStart).coerceAtLeast(0f))
                )
                drawContent()

                // Subtle contrast outer lip so curved glass reads cleanly against light cream & dark charcoal
                drawOutline(
                    outline = outline,
                    color = outerBevelStrokeColor,
                    style = Stroke(width = fineEdgeStrokePx)
                )

                // Gyroscope-reactive 1.dp specular rim highlight (computed purely in Draw phase)
                val tilt = tiltState.value
                val vx = (tilt.x * 0.92f).coerceIn(-1f, 1f)
                val vy = (tilt.y * 0.85f - 0.36f).coerceIn(-1f, 1f)
                val vLen = hypot(vx, vy).coerceAtLeast(0.01f)
                val ux = vx / vLen
                val uy = vy / vLen
                val start = Offset(halfW + ux * halfDiag, halfH + uy * halfDiag)
                val end = Offset(halfW - ux * halfDiag, halfH - uy * halfDiag)
                val dynamicRimBrush = Brush.linearGradient(
                    colors = rimColors,
                    start = start,
                    end = end
                )
                drawOutline(
                    outline = outline,
                    brush = dynamicRimBrush,
                    style = Stroke(width = strokePx)
                )
            }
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
        if (enabled) Color(0xFF282A30).copy(alpha = 0.56f) else Color(0xFF1D1E22).copy(alpha = 0.44f)
    } else {
        if (enabled) Color.White.copy(alpha = 0.44f) else Color(0xFFEBE8E0).copy(alpha = 0.38f)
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
 * Elevated frosted Liquid Glass card used for Settings sections (`APPEARANCE`, `CAMERA & FEEDBACK`,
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
        Color(0xFF23252A).copy(alpha = 0.90f)
    } else {
        Color(0xFFFCFBF8).copy(alpha = 0.92f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .retCamLiquidGlass(
                shape = shape,
                tint = resolvedTint,
                isDark = palette.isDark,
                accentRimColor = accentRimColor,
                shadowRadius = if (palette.isDark) 7.dp else 9.dp,
                shadowAlpha = if (palette.isDark) 0.30f else 0.09f,
                allowInverseInLightMode = false
            )
    ) {
        content()
    }
}

/**
 * Apple / iOS-style interactive draggable Liquid Glass segmented control used in Settings
 * (`System | Dark | Light`, `10 Days | 30 Days | 90 Days`) and Film Packs
 * (`Film Packs | Film Pack Creator`).
 *
 * - Tapping any segment smoothly glides the frosted Liquid Glass bubble to that option using
 *   `spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)`.
 * - Pressing and dragging horizontally pulls the glass bubble across the bar in real time with
 *   subtle squish/scale (`scaleX = 1.06f, scaleY = 0.94f`) while held, haptic detent ticks as it
 *   crosses segments, and clean spring snapping to the nearest segment on release.
 */
@Composable
fun <T> LiquidGlassSegmentedControl(
    options: List<Triple<T, String, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    fontSize: TextUnit = 13.5.sp,
    fontFamily: FontFamily = JetBrainsMonoFontFamily,
    useAmberPill: Boolean = true
) {
    val palette = LocalRetCamPalette.current
    val inverseLightGlass = LocalInverseLightLiquidGlass.current && !palette.isDark
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val segmentCount = options.size.coerceAtLeast(1)
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)

    val trackBg by animateColorAsState(
        targetValue = when {
            palette.isDark -> Color(0xFF15161A).copy(alpha = 0.78f)
            inverseLightGlass -> Color.Black.copy(alpha = 0.06f)
            else -> Color(0xFFE7E5DF).copy(alpha = 0.84f)
        },
        animationSpec = LiquidGlassSpringSpecColor,
        label = "lg_segment_track_bg"
    )
    val trackBorder by animateColorAsState(
        targetValue = when {
            palette.isDark -> Color.White.copy(alpha = 0.12f)
            inverseLightGlass -> Color.Black.copy(alpha = 0.12f)
            else -> Color(0xFFD5D2CA).copy(alpha = 0.85f)
        },
        animationSpec = LiquidGlassSpringSpecColor,
        label = "lg_segment_track_border"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackBg)
            .border(1.dp, trackBorder, CircleShape)
            .padding(3.5.dp)
    ) {
        val segmentWidth = maxWidth / segmentCount
        val segmentWidthPx = with(density) { segmentWidth.toPx() }
        val maxOffsetPx = (segmentWidthPx * (segmentCount - 1)).coerceAtLeast(0f)
        val hasValidSize = segmentWidth > 4.dp && maxHeight > 4.dp && segmentWidthPx > 4f

        val bubbleOffsetPx = remember { Animatable(0f) }
        var hasInitializedOffset by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        var isBubbleHeld by remember { mutableStateOf(false) }
        var dragHoveredIndex by remember { mutableIntStateOf(selectedIndex) }

        val bubbleGlideSpring = remember {
            spring<Float>(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            )
        }

        LaunchedEffect(selectedIndex, segmentWidthPx) {
            if (segmentWidthPx <= 1f) return@LaunchedEffect
            val targetPx = selectedIndex * segmentWidthPx
            if (!hasInitializedOffset) {
                hasInitializedOffset = true
                bubbleOffsetPx.snapTo(targetPx)
            } else if (!isDragging) {
                bubbleOffsetPx.animateTo(
                    targetValue = targetPx,
                    animationSpec = bubbleGlideSpring
                )
            }
        }

        val isBubbleSquished = isDragging || isBubbleHeld
        val bubbleScaleX by animateFloatAsState(
            targetValue = if (isBubbleSquished) 1.06f else 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "lg_bubble_scale_x"
        )
        val bubbleScaleY by animateFloatAsState(
            targetValue = if (isBubbleSquished) 0.94f else 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "lg_bubble_scale_y"
        )

        val pillTint by animateColorAsState(
            targetValue = when {
                useAmberPill -> palette.settingsAccent.copy(alpha = 0.90f)
                palette.isDark -> Color(0xFF3E4048).copy(alpha = 0.82f)
                else -> Color(0xFFFFFFFF).copy(alpha = 0.90f)
            },
            animationSpec = LiquidGlassSpringSpecColor,
            label = "lg_segment_pill_tint"
        )
        val pillAccentRim = if (useAmberPill) palette.settingsAccent else null

        val latestSelectedIndex by rememberUpdatedState(selectedIndex)
        val latestOptions by rememberUpdatedState(options)
        val latestOnSelect by rememberUpdatedState(onSelect)
        val activeVisualIndex = if (isDragging) dragHoveredIndex else selectedIndex

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(segmentWidthPx, segmentCount, hasValidSize) {
                    if (!hasValidSize) return@pointerInput
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        val startOffsetPx = bubbleOffsetPx.value
                        val touchedInsideBubble =
                            down.position.x in (startOffsetPx - 10f)..(startOffsetPx + segmentWidthPx + 10f)
                        if (touchedInsideBubble) {
                            isBubbleHeld = true
                        }
                        val grabOffsetPx = if (touchedInsideBubble) {
                            (down.position.x - startOffsetPx).coerceIn(0f, segmentWidthPx)
                        } else {
                            segmentWidthPx * 0.5f
                        }

                        var totalDx = 0f
                        var totalDy = 0f
                        var horizontalLocked = false
                        var currentHovered = latestSelectedIndex

                        try {
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    break
                                }

                                val delta = change.position - change.previousPosition
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!horizontalLocked) {
                                    val absX = abs(totalDx)
                                    val absY = abs(totalDy)
                                    if (absY > touchSlop && absY > absX * 1.15f) {
                                        isBubbleHeld = false
                                        break
                                    }
                                    if (absX > touchSlop && absX >= absY) {
                                        horizontalLocked = true
                                        isDragging = true
                                        isBubbleHeld = true
                                        currentHovered = ((bubbleOffsetPx.value + segmentWidthPx * 0.5f) / segmentWidthPx)
                                            .toInt()
                                            .coerceIn(0, segmentCount - 1)
                                        dragHoveredIndex = currentHovered
                                    }
                                }

                                if (horizontalLocked) {
                                    change.consume()
                                    val targetPx = (change.position.x - grabOffsetPx).coerceIn(0f, maxOffsetPx)
                                    coroutineScope.launch {
                                        bubbleOffsetPx.snapTo(targetPx)
                                    }
                                    val hovered = ((targetPx + segmentWidthPx * 0.5f) / segmentWidthPx)
                                        .toInt()
                                        .coerceIn(0, segmentCount - 1)
                                    if (hovered != currentHovered) {
                                        currentHovered = hovered
                                        dragHoveredIndex = hovered
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        } finally {
                            val wasDragging = isDragging
                            isBubbleHeld = false
                            isDragging = false
                            if (wasDragging) {
                                val targetIndex = ((bubbleOffsetPx.value + segmentWidthPx * 0.5f) / segmentWidthPx)
                                    .toInt()
                                    .coerceIn(0, segmentCount - 1)
                                val targetValue = latestOptions.getOrNull(targetIndex)?.first
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (targetIndex != latestSelectedIndex && targetValue != null) {
                                    latestOnSelect(targetValue)
                                }
                                val snapTargetPx = targetIndex * segmentWidthPx
                                coroutineScope.launch {
                                    bubbleOffsetPx.animateTo(
                                        targetValue = snapTargetPx,
                                        animationSpec = bubbleGlideSpring
                                    )
                                }
                            }
                        }
                    }
                }
        ) {
            // Draggable Liquid Glass bubble — only composed once BoxWithConstraints has valid non-zero dimensions
            if (hasValidSize) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(bubbleOffsetPx.value.roundToInt(), 0) }
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = bubbleScaleX
                            scaleY = bubbleScaleY
                        }
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = pillTint,
                            isDark = if (useAmberPill) false else palette.isDark,
                            accentRimColor = pillAccentRim,
                            blurRadius = 10.dp,
                            refractionHeight = 6.dp,
                            refractionAmount = 13.dp,
                            shadowRadius = if (isBubbleSquished) 10.dp else 7.dp,
                            shadowAlpha = if (useAmberPill) 0.26f else if (palette.isDark) 0.36f else 0.12f,
                            highlightAlpha = if (useAmberPill) 0.64f else 0.80f
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { index, (value, label, tag) ->
                    val isSelected = index == activeVisualIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (isPressed && !isDragging) 0.96f else 1f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                        label = "lg_segment_scale_$tag"
                    )
                    val targetTextColor = when {
                        isSelected && useAmberPill -> PureWhite
                        isSelected && !useAmberPill -> if (palette.isDark) PureWhite else palette.settingsInk
                        else -> if (palette.isDark) Color(0xFFAEB1BA) else palette.settingsInk.copy(alpha = 0.82f)
                    }
                    val textColor by animateColorAsState(
                        targetValue = targetTextColor,
                        animationSpec = LiquidGlassSpringSpecColor,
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
                                onClick = {
                                    if (!isDragging) {
                                        onSelect(value)
                                    }
                                }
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
                            fontFamily = fontFamily,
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
}

/**
 * Tactile Liquid Glass toggle switch matching the Settings render:
 * warm amber (`#E87A3E`) track that transitions smoothly with color springs and a glossy
 * translucent specular Liquid Glass thumb that glides (`animateDpAsState`) and subtly scales on
 * press so toggling feels fluid rather than snapping.
 */
@Composable
fun LiquidGlassPillSwitch(
    checked: Boolean,
    isPressed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val inverseLightGlass = LocalInverseLightLiquidGlass.current && !palette.isDark
    val trackWidth = 54.dp
    val trackHeight = 31.dp
    val switchSpringDp = remember {
        spring<Dp>(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val switchSpringFloat = remember {
        spring<Float>(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> palette.settingsAccent
            inverseLightGlass -> Color.Black.copy(alpha = 0.10f)
            else -> palette.settingsSwitchOffTrack
        },
        animationSpec = LiquidGlassSpringSpecColor,
        label = "lg_switch_track"
    )
    val trackBorder by animateColorAsState(
        targetValue = when {
            checked -> palette.settingsAccent.copy(alpha = 0.85f)
            inverseLightGlass -> Color.Black.copy(alpha = 0.18f)
            else -> palette.settingsSwitchOffBorder.copy(alpha = 0.55f)
        },
        animationSpec = LiquidGlassSpringSpecColor,
        label = "lg_switch_border"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 25.dp else 21.dp,
        animationSpec = switchSpringDp,
        label = "lg_switch_thumb_size"
    )
    val thumbOffsetX by animateDpAsState(
        targetValue = when {
            checked && isPressed -> 23.5.dp
            checked -> 25.5.dp
            isPressed -> 5.5.dp
            else -> 4.dp
        },
        animationSpec = switchSpringDp,
        label = "lg_switch_thumb_offset"
    )
    val thumbScaleX by animateFloatAsState(
        targetValue = if (isPressed) 1.14f else 1f,
        animationSpec = switchSpringFloat,
        label = "lg_switch_thumb_scale_x"
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = switchSpringFloat,
        label = "lg_switch_thumb_scale_y"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        trackColor.copy(alpha = if (inverseLightGlass && !checked) 0.12f else 0.92f),
                        trackColor
                    )
                )
            )
            .border(1.dp, trackBorder, CircleShape)
    ) {
        // Glossy translucent Liquid Glass thumb with specular dome reflection & press scale
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX.roundToPx(), 0) }
                .size(thumbSize)
                .graphicsLayer {
                    scaleX = thumbScaleX
                    scaleY = thumbScaleY
                }
                .shadow(
                    elevation = if (isPressed) 4.dp else if (checked) 3.dp else 1.5.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.25f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = when {
                            checked -> listOf(
                                PureWhite.copy(alpha = 0.94f),
                                Color(0xFFF6ECE6).copy(alpha = 0.80f),
                                palette.settingsAccent.copy(alpha = 0.30f)
                            )
                            inverseLightGlass -> listOf(
                                Color(0xFFEAE7DF).copy(alpha = 0.92f),
                                Color(0xFFCBC7BE).copy(alpha = 0.88f)
                            )
                            else -> listOf(
                                PureWhite.copy(alpha = if (palette.isDark) 0.78f else 0.92f),
                                if (palette.isDark) Color(0xFF9EA2AD).copy(alpha = 0.80f)
                                else Color(0xFFE3E0D7).copy(alpha = 0.78f)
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
                            PureWhite.copy(alpha = 0.96f),
                            if (inverseLightGlass && !checked) Color.Black.copy(alpha = 0.16f)
                            else PureWhite.copy(alpha = 0.34f)
                        )
                    ),
                    shape = CircleShape
                )
        )
    }
}
