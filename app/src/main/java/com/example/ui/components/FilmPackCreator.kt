package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FilmPack
import com.example.graphics.FilmShaderRenderer
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LoadedBadgeYellow
import com.example.ui.theme.LocalRetCamPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class CreatorParam(
    val id: String,
    val label: String,
    val range: ClosedFloatingPointRange<Float>,
    val defaultValue: Float,
    val detentStep: Float,
    val signedFormat: Boolean = false
) {
    EXPOSURE("exposure", "Exposure", -1.0f..1.0f, 0f, 0.05f, signedFormat = true),
    CONTRAST("contrast", "Contrast", 0.7f..1.5f, 1.05f, 0.02f),
    SATURATION("saturation", "Saturation", 0f..1.6f, 1.0f, 0.04f),
    WARMTH("warmth", "Warmth", -0.5f..0.5f, 0.10f, 0.02f, signedFormat = true),
    TINT("tint", "Tint", -0.3f..0.3f, 0f, 0.02f, signedFormat = true),
    BLACKS("blacks", "Blacks", 0f..0.25f, 0.06f, 0.01f),
    GRAIN("grain", "Grain", 0f..0.5f, 0.18f, 0.02f),
    VIGNETTE("vignette", "Vignette", 0f..0.6f, 0.22f, 0.02f),
    HALATION("halation", "Halation", 0f..0.35f, 0.10f, 0.01f);

    fun formatValue(value: Float): String {
        val cleaned = if (abs(value) < 0.005f) 0f else value
        return if (signedFormat) {
            String.format(Locale.US, "%+.2f", cleaned)
        } else {
            String.format(Locale.US, "%.2f", cleaned)
        }
    }

    fun isModified(value: Float): Boolean = abs(value - defaultValue) >= 0.006f
}

/**
 * Redesigned Film Pack Creator tab:
 * 1. Live 3-sample Polaroid preview card at the top re-rendered in real time through the GPU shader.
 * 2. Compact parameter pill selector row (Exposure, Contrast, Saturation, Warmth, Tint, Blacks,
 *    Grain, Vignette, Halation) showing each parameter's live numeric value + B&W mode toggle.
 * 3. Tactile 3D knurled/ridged metallic dial wheel inside a recessed housing slot for precision
 *    thumb tuning with detent haptic ticks.
 * 4. Pack Name field and Load Custom Pack button.
 */
@Composable
internal fun FilmPackCreatorContent(
    onSaveAndLoad: (FilmPack) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("Custom Lab") }
    var exposureBias by remember { mutableFloatStateOf(CreatorParam.EXPOSURE.defaultValue) }
    var contrast by remember { mutableFloatStateOf(CreatorParam.CONTRAST.defaultValue) }
    var saturation by remember { mutableFloatStateOf(CreatorParam.SATURATION.defaultValue) }
    var warmth by remember { mutableFloatStateOf(CreatorParam.WARMTH.defaultValue) }
    var tint by remember { mutableFloatStateOf(CreatorParam.TINT.defaultValue) }
    var liftedBlacks by remember { mutableFloatStateOf(CreatorParam.BLACKS.defaultValue) }
    var grainIntensity by remember { mutableFloatStateOf(CreatorParam.GRAIN.defaultValue) }
    var vignette by remember { mutableFloatStateOf(CreatorParam.VIGNETTE.defaultValue) }
    var halation by remember { mutableFloatStateOf(CreatorParam.HALATION.defaultValue) }
    var isMonochrome by remember { mutableStateOf(false) }

    var selectedParam by remember { mutableStateOf(CreatorParam.EXPOSURE) }
    var wheelPhase by remember { mutableFloatStateOf(0f) }

    val params = remember { CreatorParam.entries }
    val paramRowState = rememberLazyListState()
    val samplePagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val sampleLabels = listOf(
        stringResource(R.string.sample_scene_coast),
        stringResource(R.string.sample_scene_portrait),
        stringResource(R.string.sample_scene_cafe)
    )

    fun valueFor(param: CreatorParam): Float = when (param) {
        CreatorParam.EXPOSURE -> exposureBias
        CreatorParam.CONTRAST -> contrast
        CreatorParam.SATURATION -> saturation
        CreatorParam.WARMTH -> warmth
        CreatorParam.TINT -> tint
        CreatorParam.BLACKS -> liftedBlacks
        CreatorParam.GRAIN -> grainIntensity
        CreatorParam.VIGNETTE -> vignette
        CreatorParam.HALATION -> halation
    }

    fun updateParam(param: CreatorParam, rawValue: Float) {
        val clamped = rawValue.coerceIn(param.range.start, param.range.endInclusive)
        when (param) {
            CreatorParam.EXPOSURE -> exposureBias = clamped
            CreatorParam.CONTRAST -> contrast = clamped
            CreatorParam.SATURATION -> saturation = clamped
            CreatorParam.WARMTH -> warmth = clamped
            CreatorParam.TINT -> tint = clamped
            CreatorParam.BLACKS -> liftedBlacks = clamped
            CreatorParam.GRAIN -> grainIntensity = clamped
            CreatorParam.VIGNETTE -> vignette = clamped
            CreatorParam.HALATION -> halation = clamped
        }
    }

    val safeDisplayName = name.trim().ifEmpty { "Custom Lab" }
    val draftPack = remember(
        safeDisplayName,
        exposureBias,
        contrast,
        saturation,
        warmth,
        tint,
        liftedBlacks,
        grainIntensity,
        vignette,
        halation,
        isMonochrome
    ) {
        FilmPack(
            id = "creator_live_preview",
            name = safeDisplayName,
            category = "Custom",
            exposureBias = exposureBias,
            contrast = contrast,
            saturation = saturation,
            warmth = warmth,
            tint = tint,
            liftedBlacks = liftedBlacks,
            grainIntensity = grainIntensity,
            vignette = vignette,
            halation = halation,
            isMonochrome = isMonochrome
        )
    }

    // Load the 3 embedded base samples once, then re-render live through the GPU shader as parameters change
    var baseSamples by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var gradedSamples by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var hasRenderedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        baseSamples = FilmSamplePreviewCache.getBaseSamples(context)
    }

    LaunchedEffect(baseSamples, draftPack) {
        if (baseSamples.isEmpty()) return@LaunchedEffect
        // Coalesce rapid dial drag events (~16ms) after initial render so GPU stays silky smooth
        if (hasRenderedOnce) {
            delay(16L)
        }
        val rendered = FilmShaderRenderer.renderBatchBitmaps(baseSamples, draftPack)
        if (rendered.size == baseSamples.size) {
            gradedSamples = rendered
            hasRenderedOnce = true
        }
    }

    val displayedSamples = if (gradedSamples.size == 3) gradedSamples else baseSamples
    val activeValue = valueFor(selectedParam)
    val isActiveModified = selectedParam.isModified(activeValue)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Live 3-Sample Polaroid Preview Card (GPU-shaded in real time)
        HorizontalPolaroidSamplePreview(
            pack = draftPack,
            sampleBitmaps = displayedSamples,
            sampleLabels = sampleLabels,
            pagerState = samplePagerState,
            isLoaded = false,
            onSelectSample = { targetIndex ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    samplePagerState.animateScrollToPage(targetIndex)
                }
            },
            animateBitmapTransitions = false,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 22.dp)
                .testTag("creator_live_preview_card")
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Compact Parameter Pill Row (all 9 emulsion parameters + live values)
        LazyRow(
            state = paramRowState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("creator_param_pill_row")
        ) {
            itemsIndexed(params, key = { _, p -> p.id }) { idx, param ->
                val isSelected = param == selectedParam
                val paramVal = valueFor(param)
                val modified = param.isModified(paramVal)
                CreatorParameterPill(
                    label = param.label,
                    formattedValue = param.formatValue(paramVal),
                    isSelected = isSelected,
                    isModified = modified,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedParam = param
                        scope.launch {
                            paramRowState.animateScrollToItem((idx - 1).coerceAtLeast(0))
                        }
                    },
                    modifier = Modifier.testTag("creator_param_pill_${param.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Precision Readout + Tactile 3D Knurled/Ridged Metallic Dial Wheel
        Surface(
            color = colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 20.dp)
                .border(1.dp, colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Active parameter readout bar with Reset pill & B&W quick toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = selectedParam.label.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedParam.formatValue(activeValue),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = palette.accentAmber,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("creator_active_param_value")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isActiveModified) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colorScheme.surfaceVariant)
                                    .border(1.dp, colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateParam(selectedParam, selectedParam.defaultValue)
                                    }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                    .testTag("creator_reset_param_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset ${selectedParam.label}",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "RESET",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Compact Monochrome B&W toggle chip
                        val bwContainer by animateColorAsState(
                            targetValue = if (isMonochrome) LoadedBadgeYellow else colorScheme.surfaceVariant,
                            animationSpec = tween(150),
                            label = "creator_bw_bg"
                        )
                        val bwContent by animateColorAsState(
                            targetValue = if (isMonochrome) CameraBodyDark else colorScheme.onSurfaceVariant,
                            animationSpec = tween(150),
                            label = "creator_bw_fg"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(bwContainer)
                                .border(
                                    width = 1.dp,
                                    color = if (isMonochrome) LoadedBadgeYellow else colorScheme.outline.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isMonochrome = !isMonochrome
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("creator_monochrome_toggle")
                        ) {
                            Text(
                                text = "B&W",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = bwContent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Precision range ruler + center indicator above the metallic wheel
                CreatorDialScaleIndicator(
                    value = activeValue,
                    range = selectedParam.range,
                    defaultValue = selectedParam.defaultValue,
                    accentColor = palette.accentAmber,
                    trackColor = colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                )

                // Tactile horizontal 3D knurled/ridged metallic dial wheel inside a recessed housing slot
                TactileRidgedMetallicDialWheel(
                    value = activeValue,
                    range = selectedParam.range,
                    defaultValue = selectedParam.defaultValue,
                    detentStep = selectedParam.detentStep,
                    wheelPhase = wheelPhase,
                    onWheelPhaseChange = { wheelPhase = it },
                    onValueChange = { next -> updateParam(selectedParam, next) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .testTag("creator_ridged_dial_wheel")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 4. Pack Name field + Save & Load CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 24) name = it },
                label = { Text("Pack Name", style = MaterialTheme.typography.labelMedium) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accentAmber,
                    unfocusedBorderColor = colorScheme.outline,
                    focusedTextColor = colorScheme.onBackground,
                    unfocusedTextColor = colorScheme.onBackground,
                    focusedLabelColor = palette.accentAmber,
                    unfocusedLabelColor = colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("creator_pack_name_input")
            )

            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val pack = draftPack.copy(
                        id = "custom_${System.currentTimeMillis()}",
                        name = safeDisplayName
                    )
                    onSaveAndLoad(pack)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoadedBadgeYellow,
                    contentColor = CameraBodyDark
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("creator_load_button")
            ) {
                Text(
                    text = "LOAD CUSTOM PACK",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun CreatorParameterPill(
    label: String,
    formattedValue: String,
    isSelected: Boolean,
    isModified: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) LoadedBadgeYellow else colorScheme.surface,
        animationSpec = tween(150),
        label = "param_pill_bg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) CameraBodyDark else colorScheme.onBackground,
        animationSpec = tween(150),
        label = "param_pill_label"
    )
    val valueColor by animateColorAsState(
        targetValue = when {
            isSelected -> CameraBodyDark.copy(alpha = 0.78f)
            isModified -> palette.accentAmber
            else -> colorScheme.onSurfaceVariant
        },
        animationSpec = tween(150),
        label = "param_pill_val"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> LoadedBadgeYellow
            isModified -> palette.accentAmber.copy(alpha = 0.55f)
            else -> colorScheme.outline.copy(alpha = 0.65f)
        },
        animationSpec = tween(150),
        label = "param_pill_border"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .border(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isModified && !isSelected) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(palette.accentAmber)
                )
            }
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = labelColor,
                maxLines = 1,
                softWrap = false
            )
        }
        Text(
            text = formattedValue,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CreatorDialScaleIndicator(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val valueFraction = ((value - range.start) / span).coerceIn(0f, 1f)
    val defaultFraction = ((defaultValue - range.start) / span).coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val h = size.height
        val w = size.width
        val padX = 10.dp.toPx()
        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val tickCount = 24

        for (i in 0..tickCount) {
            val frac = i / tickCount.toFloat()
            val x = padX + frac * usableW
            val isMajor = i % 6 == 0
            val tickH = if (isMajor) h * 0.56f else h * 0.30f
            drawLine(
                color = trackColor.copy(alpha = if (isMajor) 0.72f else 0.42f),
                start = Offset(x, h - tickH),
                end = Offset(x, h),
                strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Default marker pip
        val defaultX = padX + defaultFraction * usableW
        drawCircle(
            color = trackColor.copy(alpha = 0.85f),
            radius = 2.dp.toPx(),
            center = Offset(defaultX, 3.dp.toPx())
        )

        // Active value fill track from default to current value
        val currentX = padX + valueFraction * usableW
        drawLine(
            color = accentColor,
            start = Offset(defaultX, h - 1.5.dp.toPx()),
            end = Offset(currentX, h - 1.5.dp.toPx()),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Crisp downward indicator pointer at active value
        val triHalfW = 4.dp.toPx()
        val triH = 5.5.dp.toPx()
        val pointer = Path().apply {
            moveTo(currentX, h - 1.dp.toPx())
            lineTo(currentX - triHalfW, h - 1.dp.toPx() - triH)
            lineTo(currentX + triHalfW, h - 1.dp.toPx() - triH)
            close()
        }
        drawPath(path = pointer, color = accentColor)
    }
}

/**
 * Tactile 3D horizontal knurled/ridged metallic dial wheel seated inside a recessed beveled housing
 * slot (modeled after classic analog camera exposure/command thumbwheels). Dragging left/right
 * rotates the foreshortened cylindrical ridges across the curved barrel and adjusts [value] with
 * crisp haptic detent ticks. Double-tap resets to [defaultValue].
 */
@Composable
private fun TactileRidgedMetallicDialWheel(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    detentStep: Float,
    wheelPhase: Float,
    onWheelPhaseChange: (Float) -> Unit,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val latestValue by rememberUpdatedState(value)
    val latestRange by rememberUpdatedState(range)
    val latestDefault by rememberUpdatedState(defaultValue)
    val latestDetentStep by rememberUpdatedState(detentStep)
    val latestPhase by rememberUpdatedState(wheelPhase)
    val latestOnPhaseChange by rememberUpdatedState(onWheelPhaseChange)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    // Warm machined gunmetal / anodized pewter housing framing the recessed cutout
    Box(
        modifier = modifier
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(14.dp),
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF8B8780),
                        Color(0xFF7B7770),
                        Color(0xFF6E6A63)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.Black.copy(alpha = 0.36f)
                    )
                ),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnValueChange(latestDefault)
                    }
                )
            }
            .pointerInput(Unit) {
                var workingValue = latestValue
                var workingPhase = latestPhase
                var lastDetentIndex = (workingValue / latestDetentStep.coerceAtLeast(0.001f)).roundToInt()

                detectHorizontalDragGestures(
                    onDragStart = {
                        workingValue = latestValue
                        workingPhase = latestPhase
                        lastDetentIndex = (workingValue / latestDetentStep.coerceAtLeast(0.001f)).roundToInt()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val widthPx = size.width.toFloat().coerceAtLeast(180f)
                        val span = (latestRange.endInclusive - latestRange.start).coerceAtLeast(0.001f)
                        // Full sweep across the dial spans ~92% of the range for effortless 1-thumb precision
                        val deltaVal = (dragAmount / (widthPx * 1.08f)) * span
                        val nextVal = (workingValue + deltaVal)
                            .coerceIn(latestRange.start, latestRange.endInclusive)

                        // Rotate ridges physically with the thumb; slow slightly at range stops for tactile resistance
                        val atBoundary = (nextVal == workingValue)
                        workingPhase += if (atBoundary) dragAmount * 0.0045f else dragAmount * 0.0175f
                        latestOnPhaseChange(workingPhase)

                        if (nextVal != workingValue) {
                            workingValue = nextVal
                            val step = latestDetentStep.coerceAtLeast(0.001f)
                            val detentIndex = (workingValue / step).roundToInt()
                            if (detentIndex != lastDetentIndex) {
                                lastDetentIndex = detentIndex
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnValueChange(workingValue)
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val slotCorner = 9.dp.toPx()

            // 1. Deep recessed dark housing cavity inside the beveled cutout
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF3E3A35),
                        Color(0xFF4B4742),
                        Color(0xFF3C3833)
                    )
                ),
                cornerRadius = CornerRadius(slotCorner, slotCorner)
            )

            // Clip all cylindrical drum artwork cleanly inside the recessed slot cutout
            val slotPath = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = 0f,
                        top = 0f,
                        right = w,
                        bottom = h,
                        cornerRadius = CornerRadius(slotCorner, slotCorner)
                    )
                )
            }

            clipPath(slotPath) {
                val drumInsetX = 4.dp.toPx()
                val drumLeft = drumInsetX
                val drumRight = w - drumInsetX
                val drumW = (drumRight - drumLeft).coerceAtLeast(1f)
                val drumCenterX = w * 0.5f
                val drumHalfW = drumW * 0.5f

                // Curved drum silhouette: arches smoothly at top & recedes into dark undercut shadow at bottom
                val topCrownY = h * 0.04f
                val topEdgeDrop = h * 0.14f
                val chamferDepth = h * 0.14f
                val bottomCrownY = h * 0.85f
                val bottomEdgeDrop = h * 0.08f

                fun drumTopY(normX: Float): Float {
                    val curve = (1f - cos(normX * (PI.toFloat() * 0.46f)))
                    return topCrownY + topEdgeDrop * curve * 2.1f
                }

                fun drumBottomY(normX: Float): Float {
                    val curve = (1f - cos(normX * (PI.toFloat() * 0.46f)))
                    return bottomCrownY + bottomEdgeDrop * curve * 1.9f
                }

                // 2. Curved cylindrical drum body shape
                val steps = 36
                val drumBodyPath = Path().apply {
                    for (i in 0..steps) {
                        val t = i / steps.toFloat()
                        val nx = t * 2f - 1f
                        val x = drumLeft + t * drumW
                        val y = drumTopY(nx)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    for (i in steps downTo 0) {
                        val t = i / steps.toFloat()
                        val nx = t * 2f - 1f
                        val x = drumLeft + t * drumW
                        val y = drumBottomY(nx)
                        lineTo(x, y)
                    }
                    close()
                }

                // Metallic horizontal cylinder shading (brighter center, shadowed left & right curvature)
                drawPath(
                    path = drumBodyPath,
                    brush = Brush.horizontalGradient(
                        0.00f to Color(0xFF5D5B56),
                        0.16f to Color(0xFF7D7B75),
                        0.42f to Color(0xFF989590),
                        0.56f to Color(0xFF9D9A95),
                        0.84f to Color(0xFF7B7872),
                        1.00f to Color(0xFF585550),
                        startX = drumLeft,
                        endX = drumRight
                    )
                )

                // Top bright brushed-metal chamfer band catching overhead light (distinctive feature in reference)
                val chamferPath = Path().apply {
                    for (i in 0..steps) {
                        val t = i / steps.toFloat()
                        val nx = t * 2f - 1f
                        val x = drumLeft + t * drumW
                        val y = drumTopY(nx)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    for (i in steps downTo 0) {
                        val t = i / steps.toFloat()
                        val nx = t * 2f - 1f
                        val x = drumLeft + t * drumW
                        val y = drumTopY(nx) + chamferDepth
                        lineTo(x, y)
                    }
                    close()
                }
                drawPath(
                    path = chamferPath,
                    brush = Brush.horizontalGradient(
                        0.00f to Color(0xFF7E7C77),
                        0.20f to Color(0xFFA7A59F),
                        0.50f to Color(0xFFBEBCB7),
                        0.80f to Color(0xFFA5A39D),
                        1.00f to Color(0xFF787671),
                        startX = drumLeft,
                        endX = drumRight
                    )
                )

                // 3. 3D foreshortened vertical metallic ridges & deep shadow valleys rotating across the drum
                val ridgeCountVisible = 14
                val angularSpacing = (PI.toFloat() / ridgeCountVisible)
                val wrappedOffset = wheelPhase - floor(wheelPhase / angularSpacing) * angularSpacing

                for (k in -ridgeCountVisible..ridgeCountVisible) {
                    val theta = k * angularSpacing + wrappedOffset
                    if (theta < -PI.toFloat() * 0.495f || theta > PI.toFloat() * 0.495f) continue

                    val sinT = sin(theta)
                    val cosT = cos(theta).coerceAtLeast(0.05f)
                    val centerX = drumCenterX + sinT * drumHalfW
                    val grooveHalfW = (drumHalfW * angularSpacing * 0.25f * cosT).coerceAtLeast(1.1f)
                    val ridgeHalfW = (drumHalfW * angularSpacing * 0.24f * cosT).coerceAtLeast(1.1f)

                    val normX = sinT.coerceIn(-1f, 1f)
                    val topY = drumTopY(normX)
                    val chamferBottomY = topY + chamferDepth * (0.75f + 0.25f * cosT)
                    val bottomY = drumBottomY(normX)

                    // Depth shading based on angle around cylinder
                    val depthFactor = (0.45f + 0.55f * cosT).coerceIn(0.35f, 1f)

                    // Recessed vertical flute/valley groove (dark carved channel with beveled right wall)
                    val grooveLeft = centerX - grooveHalfW
                    val grooveWidth = grooveHalfW * 2f
                    val grooveTopY = topY + chamferDepth * 0.42f
                    val grooveBottomY = bottomY + 3.dp.toPx() * cosT

                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color(0xFF6B6862).copy(alpha = 0.72f * depthFactor),
                            0.35f to Color(0xFF47443F).copy(alpha = 0.92f * depthFactor),
                            0.72f to Color(0xFF56534D).copy(alpha = 0.88f * depthFactor),
                            1.0f to Color(0xFF7D7A74).copy(alpha = 0.55f * depthFactor),
                            startX = grooveLeft,
                            endX = grooveLeft + grooveWidth
                        ),
                        topLeft = Offset(grooveLeft, grooveTopY),
                        size = Size(grooveWidth, (grooveBottomY - grooveTopY).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(grooveHalfW, grooveHalfW)
                    )

                    // Subtle bevel notch where each groove cuts upward into the bright top chamfer
                    drawRoundRect(
                        color = Color(0xFF625F59).copy(alpha = 0.55f * depthFactor),
                        topLeft = Offset(grooveLeft + grooveWidth * 0.16f, topY + 1.5.dp.toPx()),
                        size = Size(grooveWidth * 0.68f, (chamferBottomY - topY).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(grooveHalfW * 0.8f, grooveHalfW * 0.8f)
                    )

                    // Raised metallic crest highlight right next to each groove (gives crisp 3D tooth volume)
                    val crestCenterX = centerX + (drumHalfW * angularSpacing * 0.5f * cosT)
                    if (crestCenterX in (drumLeft + 1f)..(drumRight - 1f)) {
                        val crestLeft = crestCenterX - ridgeHalfW * 0.85f
                        val crestW = ridgeHalfW * 1.7f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0.0f to Color.White.copy(alpha = 0.22f * cosT),
                                0.45f to Color.White.copy(alpha = 0.10f * cosT),
                                1.0f to Color.Black.copy(alpha = 0.06f * cosT),
                                startX = crestLeft,
                                endX = crestLeft + crestW
                            ),
                            topLeft = Offset(crestLeft, chamferBottomY - 2.dp.toPx()),
                            size = Size(crestW, (bottomY - chamferBottomY + 2.dp.toPx()).coerceAtLeast(1f))
                        )

                        // Bottom tooth tip extending slightly into the dark cavity (matching reference photo)
                        drawRoundRect(
                            color = Color(0xFF7C7973).copy(alpha = 0.85f * depthFactor),
                            topLeft = Offset(crestCenterX - ridgeHalfW * 0.65f, bottomY - 2.dp.toPx()),
                            size = Size(ridgeHalfW * 1.3f, 5.dp.toPx() * cosT),
                            cornerRadius = CornerRadius(ridgeHalfW * 0.5f, ridgeHalfW * 0.5f)
                        )
                    }
                }

                // 4. Subtle cylindrical ambient shadow at left/right slot walls & bottom cavity
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.Black.copy(alpha = 0.46f),
                        0.12f to Color.Transparent,
                        0.88f to Color.Transparent,
                        1.00f to Color.Black.copy(alpha = 0.46f)
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.30f),
                        0.12f to Color.Transparent,
                        0.80f to Color.Transparent,
                        1.00f to Color(0xFF2B2723).copy(alpha = 0.55f)
                    )
                )
            }

            // 5. Crisp inner recessed slot bevel border
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.50f),
                        Color.Black.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.26f)
                    )
                ),
                cornerRadius = CornerRadius(slotCorner, slotCorner),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
    }
}
