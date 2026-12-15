package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.FilmPack
import com.example.graphics.CubeLutParser
import com.example.graphics.SamplePreviewGLView
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.HandwritingInk
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LoadedBadgeYellow
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PaperMutedInk
import com.example.ui.theme.PolaroidPaper
import com.example.ui.theme.PolaroidPaperBottom
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RetCamWarmAmber
import com.example.ui.theme.ShutterRed
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class CreatorStage {
    MENU,
    PICK_BUILTIN,
    EDITOR
}

private enum class CreatorParam(
    val id: String,
    val label: String,
    val range: ClosedFloatingPointRange<Float>,
    val neutralValue: Float,
    val detentStep: Float,
    val signedFormat: Boolean = false
) {
    EXPOSURE("exposure", "Exposure", -8.0f..8.0f, 0f, 0.20f, signedFormat = true),
    CONTRAST("contrast", "Contrast", 0.0f..8.0f, 1.0f, 0.10f),
    SATURATION("saturation", "Saturation", 0.0f..8.0f, 1.0f, 0.10f),
    WARMTH("warmth", "Warmth", -4.0f..4.0f, 0f, 0.10f, signedFormat = true),
    TINT("tint", "Tint", -4.0f..4.0f, 0f, 0.10f, signedFormat = true),
    BLACKS("blacks", "Blacks", 0.0f..2.0f, 0f, 0.05f),
    GRAIN("grain", "Grain", 0.0f..4.0f, 0f, 0.10f),
    VIGNETTE("vignette", "Vignette", 0.0f..4.0f, 0f, 0.10f),
    HALATION("halation", "Halation", 0.0f..4.0f, 0f, 0.10f);

    fun formatValue(value: Float): String {
        val cleaned = if (abs(value) < 0.005f) 0f else value
        return if (signedFormat) {
            String.format(Locale.US, "%+.2f", cleaned)
        } else {
            String.format(Locale.US, "%.2f", cleaned)
        }
    }

    fun isModifiedFrom(value: Float, baseline: Float): Boolean = abs(value - baseline) >= 0.01f
}

private data class ImportedFilmDraft(
    val pack: FilmPack,
    val sourceBadge: String
)

/**
 * Upgraded Film Pack Creator tab:
 * - Entry Menu with 3 tactile cards: Edit an In-Built Film, Import a Film (.json / .cube LUT),
 *   and Build from Scratch.
 * - Live 3-sample Polaroid preview card re-rendered in real time through the GPU shader.
 * - Compact 9-parameter pill row with expanded 4x ranges and a 3D knurled metallic dial wheel.
 */
@Composable
internal fun FilmPackCreatorContent(
    builtInPacks: List<FilmPack>,
    onSaveAndLoad: (FilmPack) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(CreatorStage.MENU) }
    var importError by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }

    // Draft editor state + baseline pack (used for per-parameter Reset)
    var baselinePack by remember { mutableStateOf(neutralFilmPack()) }
    var sourceBadge by remember { mutableStateOf("SCRATCH") }

    var name by remember { mutableStateOf("Custom Lab") }
    var exposureBias by remember { mutableFloatStateOf(CreatorParam.EXPOSURE.neutralValue) }
    var contrast by remember { mutableFloatStateOf(CreatorParam.CONTRAST.neutralValue) }
    var saturation by remember { mutableFloatStateOf(CreatorParam.SATURATION.neutralValue) }
    var warmth by remember { mutableFloatStateOf(CreatorParam.WARMTH.neutralValue) }
    var tint by remember { mutableFloatStateOf(CreatorParam.TINT.neutralValue) }
    var liftedBlacks by remember { mutableFloatStateOf(CreatorParam.BLACKS.neutralValue) }
    var grainIntensity by remember { mutableFloatStateOf(CreatorParam.GRAIN.neutralValue) }
    var vignette by remember { mutableFloatStateOf(CreatorParam.VIGNETTE.neutralValue) }
    var halation by remember { mutableFloatStateOf(CreatorParam.HALATION.neutralValue) }
    var isMonochrome by remember { mutableStateOf(false) }
    var doubleVisionOffset by remember { mutableFloatStateOf(0f) }
    var vhsScanlines by remember { mutableFloatStateOf(0f) }
    var directFlashFalloff by remember { mutableFloatStateOf(0f) }
    var cartridgeColorHex by remember { mutableStateOf("#2A2A2D") }
    var cartridgeAccentHex by remember { mutableStateOf("#E87A3E") }
    var customLutPath by remember { mutableStateOf<String?>(null) }

    var selectedParam by remember { mutableStateOf(CreatorParam.EXPOSURE) }
    var wheelPhase by remember { mutableFloatStateOf(0f) }

    fun loadPackIntoEditor(pack: FilmPack, badge: String) {
        val clamped = clampPackToCreatorRanges(pack)
        baselinePack = clamped
        sourceBadge = badge
        name = clamped.name.take(24)
        exposureBias = clamped.exposureBias
        contrast = clamped.contrast
        saturation = clamped.saturation
        warmth = clamped.warmth
        tint = clamped.tint
        liftedBlacks = clamped.liftedBlacks
        grainIntensity = clamped.grainIntensity
        vignette = clamped.vignette
        halation = clamped.halation
        isMonochrome = clamped.isMonochrome
        doubleVisionOffset = clamped.doubleVisionOffset
        vhsScanlines = clamped.vhsScanlines
        directFlashFalloff = clamped.directFlashFalloff
        cartridgeColorHex = clamped.cartridgeColorHex
        cartridgeAccentHex = clamped.cartridgeAccentHex
        customLutPath = clamped.customLutPath
        selectedParam = CreatorParam.EXPOSURE
        wheelPhase = 0f
        importError = null
        stage = CreatorStage.EDITOR
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImporting = true
        importError = null
        scope.launch {
            val imported = importFilmFromUri(context, uri)
            isImporting = false
            if (imported != null) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                loadPackIntoEditor(imported.pack, imported.sourceBadge)
            } else {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                importError = "Could not import file. Select a valid .json film pack or .cube 3D LUT."
            }
        }
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            val enterSlide = slideInHorizontally(tween(210, easing = FastOutSlowInEasing)) {
                if (forward) it / 4 else -it / 4
            } + fadeIn(tween(180))
            val exitSlide = slideOutHorizontally(tween(170, easing = FastOutSlowInEasing)) {
                if (forward) -it / 5 else it / 5
            } + fadeOut(tween(130))
            enterSlide togetherWith exitSlide
        },
        label = "creator_stage_transition",
        modifier = modifier.fillMaxWidth()
    ) { activeStage ->
        when (activeStage) {
            CreatorStage.MENU -> {
                CreatorEntryMenu(
                    builtInCount = builtInPacks.size,
                    isImporting = isImporting,
                    importError = importError,
                    onEditBuiltIn = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        importError = null
                        stage = CreatorStage.PICK_BUILTIN
                    },
                    onImportFilm = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        importError = null
                        filePickerLauncher.launch(arrayOf("*/*"))
                    },
                    onBuildFromScratch = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        loadPackIntoEditor(neutralFilmPack(), "SCRATCH")
                    }
                )
            }

            CreatorStage.PICK_BUILTIN -> {
                CreatorBuiltInPicker(
                    builtInPacks = builtInPacks,
                    onBack = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        stage = CreatorStage.MENU
                    },
                    onPickPack = { pack ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val remixName = "${pack.name} Lab".take(24)
                        loadPackIntoEditor(
                            pack = pack.copy(
                                id = "creator_live_preview",
                                name = remixName,
                                category = "Custom"
                            ),
                            badge = "BASE: ${pack.name.uppercase(Locale.US)}"
                        )
                    }
                )
            }

            CreatorStage.EDITOR -> {
                CreatorEditorBody(
                    sourceBadge = sourceBadge,
                    baselinePack = baselinePack,
                    name = name,
                    onNameChange = { if (it.length <= 24) name = it },
                    exposureBias = exposureBias,
                    contrast = contrast,
                    saturation = saturation,
                    warmth = warmth,
                    tint = tint,
                    liftedBlacks = liftedBlacks,
                    grainIntensity = grainIntensity,
                    vignette = vignette,
                    halation = halation,
                    isMonochrome = isMonochrome,
                    doubleVisionOffset = doubleVisionOffset,
                    vhsScanlines = vhsScanlines,
                    directFlashFalloff = directFlashFalloff,
                    cartridgeColorHex = cartridgeColorHex,
                    cartridgeAccentHex = cartridgeAccentHex,
                    customLutPath = customLutPath,
                    selectedParam = selectedParam,
                    wheelPhase = wheelPhase,
                    onSelectParam = { selectedParam = it },
                    onWheelPhaseChange = { wheelPhase = it },
                    onUpdateParam = { param, rawValue ->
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
                    },
                    onToggleMonochrome = { isMonochrome = !isMonochrome },
                    onBackToMenu = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        stage = CreatorStage.MENU
                    },
                    onSaveAndLoad = onSaveAndLoad
                )
            }
        }
    }
}

@Composable
private fun CreatorEntryMenu(
    builtInCount: Int,
    isImporting: Boolean,
    importError: String?,
    onEditBuiltIn: () -> Unit,
    onImportFilm: () -> Unit,
    onBuildFromScratch: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 4.dp, bottom = 12.dp)
            .testTag("creator_entry_menu"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "CREATE YOUR FILM STOCK",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = palette.accentAmber
            )
            Text(
                text = "Choose how you want to start building a custom emulsion.",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CreatorEntryOptionCard(
                icon = Icons.Rounded.Tune,
                badge = "$builtInCount STOCKS",
                title = "Edit an In-Built Film",
                subtitle = "Start from Fun 800, Flash 600, Portrait 400, or any built-in stock and save your remix.",
                accentColor = LoadedBadgeYellow,
                onClick = onEditBuiltIn,
                modifier = Modifier.testTag("creator_entry_edit_builtin")
            )

            CreatorEntryOptionCard(
                icon = Icons.Rounded.FolderOpen,
                badge = if (isImporting) "LOADING..." else ".JSON / .CUBE",
                title = "Import a Film",
                subtitle = "Pick a .json film pack config or a .cube 3D LUT file from your device storage.",
                accentColor = palette.accentAmber,
                onClick = onImportFilm,
                modifier = Modifier.testTag("creator_entry_import")
            )

            CreatorEntryOptionCard(
                icon = Icons.Rounded.Add,
                badge = "NEUTRAL",
                title = "Build from Scratch",
                subtitle = "Open the lab with clean neutral values and dial every film parameter by hand.",
                accentColor = colorScheme.onBackground,
                onClick = onBuildFromScratch,
                modifier = Modifier.testTag("creator_entry_scratch")
            )
        }

        if (!importError.isNullOrBlank()) {
            Surface(
                color = ShutterRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .border(1.dp, ShutterRed.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .testTag("creator_import_error")
            ) {
                Text(
                    text = importError,
                    style = MaterialTheme.typography.bodySmall,
                    color = ShutterRed,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun CreatorEntryOptionCard(
    icon: ImageVector,
    badge: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "creator_entry_card_scale"
    )
    val colorScheme = MaterialTheme.colorScheme
    val cardTint = if (palette.isDark) {
        Color(0xFF26282E).copy(alpha = 0.76f)
    } else {
        Color(0xFFFCFBF8).copy(alpha = 0.80f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .retCamLiquidGlass(
                shape = RoundedCornerShape(20.dp),
                tint = cardTint,
                isDark = palette.isDark,
                blurRadius = 14.dp,
                refractionHeight = 9.dp,
                refractionAmount = 16.dp,
                shadowRadius = 9.dp,
                shadowAlpha = if (palette.isDark) 0.34f else 0.10f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (accentColor == LoadedBadgeYellow) LoadedBadgeYellow else accentColor,
                    modifier = Modifier.size(23.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = colorScheme.surfaceVariant,
                        shape = CircleShape
                    ) {
                        Text(
                            text = badge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun CreatorBuiltInPicker(
    builtInPacks: List<FilmPack>,
    onBack: () -> Unit,
    onPickPack: (FilmPack) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 12.dp)
            .testTag("creator_builtin_picker"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CreatorBackChip(
                label = "Menu",
                onClick = onBack,
                modifier = Modifier.testTag("creator_picker_back_button")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EDIT AN IN-BUILT FILM",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = palette.accentAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pick a film stock to pre-load its recipe into the lab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            builtInPacks.forEach { pack ->
                Surface(
                    color = colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .clickable { onPickPack(pack) }
                        .testTag("creator_pick_builtin_${pack.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.width(62.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            FilmPackCartridgePreview(
                                pack = pack,
                                isLoaded = false
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = pack.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    color = colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = pack.category.uppercase(Locale.US),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = describeFilmPack(pack),
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorBackChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(colorScheme.surface)
            .border(1.dp, colorScheme.outline.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to $label",
            tint = colorScheme.onSurface,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label.uppercase(Locale.US),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CreatorEditorBody(
    sourceBadge: String,
    baselinePack: FilmPack,
    name: String,
    onNameChange: (String) -> Unit,
    exposureBias: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float,
    tint: Float,
    liftedBlacks: Float,
    grainIntensity: Float,
    vignette: Float,
    halation: Float,
    isMonochrome: Boolean,
    doubleVisionOffset: Float,
    vhsScanlines: Float,
    directFlashFalloff: Float,
    cartridgeColorHex: String,
    cartridgeAccentHex: String,
    customLutPath: String?,
    selectedParam: CreatorParam,
    wheelPhase: Float,
    onSelectParam: (CreatorParam) -> Unit,
    onWheelPhaseChange: (Float) -> Unit,
    onUpdateParam: (CreatorParam, Float) -> Unit,
    onToggleMonochrome: () -> Unit,
    onBackToMenu: () -> Unit,
    onSaveAndLoad: (FilmPack) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val scope = rememberCoroutineScope()

    val params = remember { CreatorParam.entries }
    val paramRowState = rememberLazyListState()
    var activeSampleIndex by remember { mutableIntStateOf(0) }
    var glPreviewView by remember { mutableStateOf<SamplePreviewGLView?>(null) }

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

    fun baselineFor(param: CreatorParam): Float = when (param) {
        CreatorParam.EXPOSURE -> baselinePack.exposureBias
        CreatorParam.CONTRAST -> baselinePack.contrast
        CreatorParam.SATURATION -> baselinePack.saturation
        CreatorParam.WARMTH -> baselinePack.warmth
        CreatorParam.TINT -> baselinePack.tint
        CreatorParam.BLACKS -> baselinePack.liftedBlacks
        CreatorParam.GRAIN -> baselinePack.grainIntensity
        CreatorParam.VIGNETTE -> baselinePack.vignette
        CreatorParam.HALATION -> baselinePack.halation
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
        isMonochrome,
        doubleVisionOffset,
        vhsScanlines,
        directFlashFalloff,
        cartridgeColorHex,
        cartridgeAccentHex,
        customLutPath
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
            isMonochrome = isMonochrome,
            doubleVisionOffset = doubleVisionOffset,
            vhsScanlines = vhsScanlines,
            directFlashFalloff = directFlashFalloff,
            cartridgeColorHex = cartridgeColorHex,
            cartridgeAccentHex = cartridgeAccentHex,
            customLutPath = customLutPath
        )
    }

    // Load the 3 embedded base samples once and upload them once to GPU texture memory
    var baseSamples by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(Unit) {
        baseSamples = FilmSamplePreviewCache.getBaseSamples(context)
    }

    fun packWithParamUpdated(param: CreatorParam, rawValue: Float): FilmPack {
        val clamped = rawValue.coerceIn(param.range.start, param.range.endInclusive)
        return when (param) {
            CreatorParam.EXPOSURE -> draftPack.copy(exposureBias = clamped)
            CreatorParam.CONTRAST -> draftPack.copy(contrast = clamped)
            CreatorParam.SATURATION -> draftPack.copy(saturation = clamped)
            CreatorParam.WARMTH -> draftPack.copy(warmth = clamped)
            CreatorParam.TINT -> draftPack.copy(tint = clamped)
            CreatorParam.BLACKS -> draftPack.copy(liftedBlacks = clamped)
            CreatorParam.GRAIN -> draftPack.copy(grainIntensity = clamped)
            CreatorParam.VIGNETTE -> draftPack.copy(vignette = clamped)
            CreatorParam.HALATION -> draftPack.copy(halation = clamped)
        }
    }

    val activeValue = valueFor(selectedParam)
    val activeBaseline = baselineFor(selectedParam)
    val isActiveModified = selectedParam.isModifiedFrom(activeValue, activeBaseline)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Compact header bar to return to the 3-card Entry Menu + show draft origin badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CreatorBackChip(
                label = "Start Over",
                onClick = onBackToMenu,
                modifier = Modifier.testTag("creator_back_to_menu")
            )

            Surface(
                color = colorScheme.surface,
                shape = CircleShape,
                modifier = Modifier.border(1.dp, colorScheme.outline.copy(alpha = 0.55f), CircleShape)
            ) {
                Text(
                    text = sourceBadge,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = palette.accentAmber,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // 1. Live GPU 3-Sample Polaroid Preview Card (pinned above controls so GLSurfaceView
        //    never clips during scroll and updates at 60fps directly on every dial drag frame)
        LiveGlPolaroidSamplePreview(
            pack = draftPack,
            baseSamples = baseSamples,
            sampleLabels = sampleLabels,
            activeSampleIndex = activeSampleIndex,
            onSelectSample = { targetIndex ->
                val wrapped = ((targetIndex % 3) + 3) % 3
                if (wrapped != activeSampleIndex) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeSampleIndex = wrapped
                    glPreviewView?.setActiveSampleIndex(wrapped)
                }
            },
            onGlViewReady = { view ->
                glPreviewView = view
                if (baseSamples.isNotEmpty()) {
                    view.setSampleBitmaps(baseSamples)
                }
                view.setActiveSampleIndex(activeSampleIndex)
                view.updateFilmPack(draftPack)
            },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 22.dp)
                .testTag("creator_live_preview_card")
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Scrollable controls column below the live GPU preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 2. 3x3 Grid of Liquid Glass Parameter Pills (all 9 emulsion parameters visible at a glance)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 18.dp)
                    .testTag("creator_param_pill_row"),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                params.chunked(3).forEach { rowParams ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        rowParams.forEach { param ->
                            val isSelected = param == selectedParam
                            val paramVal = valueFor(param)
                            val modified = param.isModifiedFrom(paramVal, baselineFor(param))
                            CreatorParameterPill(
                                label = param.label,
                                formattedValue = param.formatValue(paramVal),
                                isSelected = isSelected,
                                isModified = modified,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectParam(param)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("creator_param_pill_${param.id}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(
                color = palette.settingsDivider,
                thickness = 1.dp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Precision Readout + Tick-Mark Scale + Tactile 3D Knurled Metallic Dial Wheel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = selectedParam.label.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                            color = palette.settingsMutedInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedParam.formatValue(activeValue),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            color = palette.settingsAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("creator_active_param_value")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (isActiveModified) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .retCamLiquidGlass(
                                        shape = CircleShape,
                                        tint = if (palette.isDark) Color(0xFF2B2D33).copy(alpha = 0.72f)
                                        else Color(0xFFFDFCFA).copy(alpha = 0.78f),
                                        isDark = palette.isDark,
                                        blurRadius = 8.dp,
                                        refractionHeight = 5.dp,
                                        refractionAmount = 10.dp,
                                        shadowRadius = 4.dp
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpdateParam(selectedParam, activeBaseline)
                                        glPreviewView?.updateFilmPack(
                                            packWithParamUpdated(selectedParam, activeBaseline)
                                        )
                                    }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                    .testTag("creator_reset_param_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset ${selectedParam.label}",
                                    tint = palette.settingsMutedInk,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "RESET",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = palette.settingsMutedInk,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        val bwTint by animateColorAsState(
                            targetValue = when {
                                isMonochrome -> RetCamWarmAmber.copy(alpha = 0.88f)
                                palette.isDark -> Color(0xFF2B2D33).copy(alpha = 0.72f)
                                else -> Color(0xFFFDFCFA).copy(alpha = 0.78f)
                            },
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            label = "creator_bw_bg"
                        )
                        val bwContent by animateColorAsState(
                            targetValue = if (isMonochrome) PureWhite else palette.settingsMutedInk,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            label = "creator_bw_fg"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .retCamLiquidGlass(
                                    shape = CircleShape,
                                    tint = bwTint,
                                    isDark = if (isMonochrome) false else palette.isDark,
                                    accentRimColor = if (isMonochrome) RetCamWarmAmber else null,
                                    blurRadius = 8.dp,
                                    refractionHeight = 5.dp,
                                    refractionAmount = 10.dp,
                                    shadowRadius = 4.dp
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleMonochrome()
                                    glPreviewView?.updateFilmPack(
                                        draftPack.copy(isMonochrome = !isMonochrome)
                                    )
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

                // Precision range ruler + warm amber center indicator above the metallic wheel
                CreatorDialScaleIndicator(
                    value = activeValue,
                    range = selectedParam.range,
                    defaultValue = activeBaseline,
                    accentColor = RetCamWarmAmber,
                    trackColor = palette.settingsMutedInk.copy(alpha = 0.42f),
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(14.dp)
                )

                // Tactile horizontal 3D knurled/ridged metallic dial wheel inside a recessed housing slot
                TactileRidgedMetallicDialWheel(
                    value = activeValue,
                    range = selectedParam.range,
                    defaultValue = activeBaseline,
                    detentStep = selectedParam.detentStep,
                    wheelPhase = wheelPhase,
                    onWheelPhaseChange = onWheelPhaseChange,
                    onValueChange = { next ->
                        // Push directly to the live GLSurfaceView on every drag frame (< 5ms)
                        // with zero debounce, coroutine hop, or Bitmap re-allocation
                        onUpdateParam(selectedParam, next)
                        glPreviewView?.updateFilmPack(packWithParamUpdated(selectedParam, next))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .testTag("creator_ridged_dial_wheel")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4. Pack Name field + Liquid Glass "Save & Load" pill button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Pack Name", style = MaterialTheme.typography.labelMedium) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RetCamWarmAmber,
                        unfocusedBorderColor = palette.settingsBorder,
                        focusedTextColor = palette.settingsInk,
                        unfocusedTextColor = palette.settingsInk,
                        focusedLabelColor = RetCamWarmAmber,
                        unfocusedLabelColor = palette.settingsMutedInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator_pack_name_input")
                )

                val saveInteraction = remember { MutableInteractionSource() }
                val savePressed by saveInteraction.collectIsPressedAsState()
                val saveScale by animateFloatAsState(
                    targetValue = if (savePressed) 0.96f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessHigh
                    ),
                    label = "creator_save_btn_scale"
                )
                val saveTint = if (palette.isDark) {
                    Color(0xFF2E3038).copy(alpha = 0.80f)
                } else {
                    Color(0xFFFDFCFA).copy(alpha = 0.84f)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .graphicsLayer {
                            scaleX = saveScale
                            scaleY = saveScale
                        }
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = saveTint,
                            isDark = palette.isDark,
                            blurRadius = 14.dp,
                            refractionHeight = 8.dp,
                            refractionAmount = 16.dp,
                            shadowRadius = 10.dp,
                            shadowAlpha = if (palette.isDark) 0.36f else 0.13f
                        )
                        .clickable(
                            interactionSource = saveInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val pack = draftPack.copy(
                                    id = "custom_${System.currentTimeMillis()}",
                                    name = safeDisplayName
                                )
                                onSaveAndLoad(pack)
                            }
                        )
                        .testTag("creator_load_button")
                ) {
                    Text(
                        text = "Save & Load",
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        color = palette.settingsInk
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Live OpenGL ES 2.0 Polaroid preview card for the Film Pack Creator.
 * Keeps all 3 sample textures resident in GPU memory and updates uniforms directly on every
 * dial drag event via [SamplePreviewGLView] (`RENDERMODE_WHEN_DIRTY`).
 */
@Composable
private fun LiveGlPolaroidSamplePreview(
    pack: FilmPack,
    baseSamples: List<Bitmap>,
    sampleLabels: List<String>,
    activeSampleIndex: Int,
    onSelectSample: (Int) -> Unit,
    onGlViewReady: (SamplePreviewGLView) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var glViewHolder by remember { mutableStateOf<SamplePreviewGLView?>(null) }
    val latestActiveIndex by rememberUpdatedState(activeSampleIndex)
    val latestOnSelectSample by rememberUpdatedState(onSelectSample)

    DisposableEffect(lifecycleOwner, glViewHolder) {
        val view = glViewHolder
        if (view != null) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> view.safeOnResume()
                    Lifecycle.Event.ON_PAUSE -> view.safeOnPause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                view.safeOnResume()
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                view.releaseResources()
                view.safeOnPause()
            }
        } else {
            onDispose { }
        }
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(8.dp),
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(listOf(PolaroidPaper, PolaroidPaperBottom)))
            .border(
                width = 1.dp,
                color = Color(0xFFDAD5CA),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(10.dp)
            .testTag("film_sample_preview_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Live GPU Polaroid sample viewport (swipe left/right or tap to switch between the 3 scenes)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.38f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF141416))
            ) {
                AndroidView(
                    factory = { ctx ->
                        SamplePreviewGLView(ctx).also { created ->
                            created.isClickable = false
                            created.isFocusable = false
                            glViewHolder = created
                            if (baseSamples.isNotEmpty()) {
                                created.setSampleBitmaps(baseSamples)
                            }
                            created.setActiveSampleIndex(activeSampleIndex)
                            created.updateFilmPack(pack)
                            onGlViewReady(created)
                        }
                    },
                    update = { view ->
                        if (baseSamples.isNotEmpty()) {
                            view.setSampleBitmaps(baseSamples)
                        }
                        view.setActiveSampleIndex(activeSampleIndex)
                        view.updateFilmPack(pack)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("creator_live_gl_surface")
                )

                // Dedicated Compose touch layer above GLSurfaceView for crisp tap & swipe scene switching
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    latestOnSelectSample((latestActiveIndex + 1) % 3)
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            var totalDragX = 0f
                            var hasSwitched = false
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    totalDragX = 0f
                                    hasSwitched = false
                                },
                                onDragEnd = {
                                    totalDragX = 0f
                                    hasSwitched = false
                                },
                                onDragCancel = {
                                    totalDragX = 0f
                                    hasSwitched = false
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    totalDragX += dragAmount
                                    if (!hasSwitched && abs(totalDragX) > 48f) {
                                        hasSwitched = true
                                        val delta = if (totalDragX < 0f) 1 else -1
                                        latestOnSelectSample((latestActiveIndex + delta + 3) % 3)
                                    }
                                }
                            )
                        }
                )

                // Subtle top-left scene counter pill (drawn in Compose above the media-overlay GLSurfaceView)
                val activeLabel = sampleLabels.getOrElse(activeSampleIndex) { "" }.uppercase(Locale.US)
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "0${activeSampleIndex + 1}/03 · $activeLabel",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                        color = PolaroidPaper,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Classic Polaroid bottom chin: film signature on left, 3 tappable scene pills on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = pack.name.uppercase(Locale.US),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = HandwritingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    sampleLabels.forEachIndexed { idx, label ->
                        val active = activeSampleIndex == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) HandwritingInk else PaperMutedInk.copy(alpha = 0.16f)
                                )
                                .clickable { onSelectSample(idx) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("sample_scene_chip_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label.uppercase(Locale.US),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.5.sp,
                                color = if (active) PolaroidPaper else PaperMutedInk,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun neutralFilmPack(): FilmPack = FilmPack(
    id = "creator_live_preview",
    name = "Custom Lab",
    category = "Custom",
    exposureBias = CreatorParam.EXPOSURE.neutralValue,
    contrast = CreatorParam.CONTRAST.neutralValue,
    saturation = CreatorParam.SATURATION.neutralValue,
    warmth = CreatorParam.WARMTH.neutralValue,
    tint = CreatorParam.TINT.neutralValue,
    liftedBlacks = CreatorParam.BLACKS.neutralValue,
    grainIntensity = CreatorParam.GRAIN.neutralValue,
    vignette = CreatorParam.VIGNETTE.neutralValue,
    halation = CreatorParam.HALATION.neutralValue,
    isMonochrome = false
)

private fun clampPackToCreatorRanges(pack: FilmPack): FilmPack = pack.copy(
    exposureBias = pack.exposureBias.coerceIn(CreatorParam.EXPOSURE.range.start, CreatorParam.EXPOSURE.range.endInclusive),
    contrast = pack.contrast.coerceIn(CreatorParam.CONTRAST.range.start, CreatorParam.CONTRAST.range.endInclusive),
    saturation = pack.saturation.coerceIn(CreatorParam.SATURATION.range.start, CreatorParam.SATURATION.range.endInclusive),
    warmth = pack.warmth.coerceIn(CreatorParam.WARMTH.range.start, CreatorParam.WARMTH.range.endInclusive),
    tint = pack.tint.coerceIn(CreatorParam.TINT.range.start, CreatorParam.TINT.range.endInclusive),
    liftedBlacks = pack.liftedBlacks.coerceIn(CreatorParam.BLACKS.range.start, CreatorParam.BLACKS.range.endInclusive),
    grainIntensity = pack.grainIntensity.coerceIn(CreatorParam.GRAIN.range.start, CreatorParam.GRAIN.range.endInclusive),
    vignette = pack.vignette.coerceIn(CreatorParam.VIGNETTE.range.start, CreatorParam.VIGNETTE.range.endInclusive),
    halation = pack.halation.coerceIn(CreatorParam.HALATION.range.start, CreatorParam.HALATION.range.endInclusive)
)

/**
 * Imports either a `.json` RetCam FilmPack config or a standard Adobe `.cube` 3D LUT file
 * from a user-selected SAF [Uri].
 */
private suspend fun importFilmFromUri(context: Context, uri: Uri): ImportedFilmDraft? =
    withContext(Dispatchers.IO) {
        val displayName = resolveDocumentName(context, uri).orEmpty()
        val lowerName = displayName.lowercase(Locale.US)

        // 1. Try .cube 3D LUT first when filename ends with .cube
        if (lowerName.endsWith(".cube")) {
            val importedLut = CubeLutParser.importLutFromUri(context, uri) ?: return@withContext null
            val (title, file) = importedLut
            val pack = neutralFilmPack().copy(
                name = title.ifBlank { displayName.substringBeforeLast('.') }.take(24),
                customLutPath = file.absolutePath
            )
            return@withContext ImportedFilmDraft(
                pack = pack,
                sourceBadge = "LUT: ${pack.name.uppercase(Locale.US)}"
            )
        }

        // 2. Inspect text content for .json film config or .cube LUT without extension
        val rawText = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()?.trim() ?: return@withContext null

        if (rawText.startsWith("{") || rawText.startsWith("[")) {
            val parsedPack = parseFilmPackJson(rawText, fallbackName = displayName.substringBeforeLast('.'))
            if (parsedPack != null) {
                return@withContext ImportedFilmDraft(
                    pack = parsedPack,
                    sourceBadge = "IMPORTED JSON"
                )
            }
        }

        // 3. Fallback: try parsing as a .cube LUT even if file extension was stripped by SAF
        if (rawText.contains("LUT_3D_SIZE", ignoreCase = true)) {
            val importedLut = CubeLutParser.importLutFromUri(context, uri) ?: return@withContext null
            val (title, file) = importedLut
            val pack = neutralFilmPack().copy(
                name = title.ifBlank { "Imported LUT" }.take(24),
                customLutPath = file.absolutePath
            )
            return@withContext ImportedFilmDraft(
                pack = pack,
                sourceBadge = "LUT: ${pack.name.uppercase(Locale.US)}"
            )
        }

        null
    }

private fun parseFilmPackJson(rawJson: String, fallbackName: String): FilmPack? {
    return runCatching {
        val obj: JSONObject = when {
            rawJson.startsWith("[") -> {
                val arr = JSONArray(rawJson)
                if (arr.length() == 0) return null
                arr.getJSONObject(0)
            }
            else -> {
                val root = JSONObject(rawJson)
                val nested = root.optJSONArray("packs")
                    ?: root.optJSONArray("filmPacks")
                    ?: root.optJSONArray("film_packs")
                if (nested != null && nested.length() > 0) nested.getJSONObject(0) else root
            }
        }

        fun optFloat(vararg keys: String): Float? {
            for (k in keys) {
                if (obj.has(k) && !obj.isNull(k)) {
                    val v = obj.optDouble(k, Double.NaN)
                    if (!v.isNaN()) return v.toFloat()
                }
            }
            return null
        }

        val exposure = optFloat("exposureBias", "exposure_bias", "exposure")
        val contrast = optFloat("contrast")
        val saturation = optFloat("saturation")
        val warmth = optFloat("warmth", "temperature")
        val tint = optFloat("tint")
        val blacks = optFloat("liftedBlacks", "lifted_blacks", "blacks")
        val grain = optFloat("grainIntensity", "grain_intensity", "grain")
        val vignette = optFloat("vignette")
        val halation = optFloat("halation")
        val hasKnownParam = listOf(
            exposure, contrast, saturation, warmth, tint, blacks, grain, vignette, halation
        ).any { it != null } || obj.has("isMonochrome") || obj.has("is_monochrome")

        if (!hasKnownParam) return null

        val parsedName = obj.optString("name", "").trim()
            .ifEmpty { fallbackName.trim() }
            .ifEmpty { "Imported Film" }
            .take(24)

        val mono = when {
            obj.has("isMonochrome") -> obj.optBoolean("isMonochrome", false)
            obj.has("is_monochrome") -> obj.optBoolean("is_monochrome", false)
            else -> false
        }

        clampPackToCreatorRanges(
            FilmPack(
                id = "creator_live_preview",
                name = parsedName,
                category = "Custom",
                exposureBias = exposure ?: CreatorParam.EXPOSURE.neutralValue,
                contrast = contrast ?: CreatorParam.CONTRAST.neutralValue,
                saturation = saturation ?: CreatorParam.SATURATION.neutralValue,
                warmth = warmth ?: CreatorParam.WARMTH.neutralValue,
                tint = tint ?: CreatorParam.TINT.neutralValue,
                liftedBlacks = blacks ?: CreatorParam.BLACKS.neutralValue,
                grainIntensity = grain ?: CreatorParam.GRAIN.neutralValue,
                vignette = vignette ?: CreatorParam.VIGNETTE.neutralValue,
                halation = halation ?: CreatorParam.HALATION.neutralValue,
                isMonochrome = mono,
                doubleVisionOffset = optFloat("doubleVisionOffset", "double_vision_offset") ?: 0f,
                vhsScanlines = optFloat("vhsScanlines", "vhs_scanlines") ?: 0f,
                directFlashFalloff = optFloat("directFlashFalloff", "direct_flash_falloff") ?: 0f,
                cartridgeColorHex = obj.optString("cartridgeColorHex", "#2A2A2D").ifBlank { "#2A2A2D" },
                cartridgeAccentHex = obj.optString("cartridgeAccentHex", "#E87A3E").ifBlank { "#E87A3E" }
            )
        )
    }.getOrNull()
}

private fun resolveDocumentName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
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
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "param_pill_scale"
    )
    val glassTint by animateColorAsState(
        targetValue = when {
            isSelected && palette.isDark -> Color(0xFF3E3024).copy(alpha = 0.84f)
            isSelected -> Color(0xFFFCF0E3).copy(alpha = 0.86f)
            palette.isDark -> Color(0xFF26282E).copy(alpha = 0.74f)
            else -> Color(0xFFFDFCFA).copy(alpha = 0.80f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "param_pill_tint"
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isSelected && palette.isDark -> Color(0xFFFFD8B8)
            isSelected -> Color(0xFF6B4E35)
            else -> palette.settingsMutedInk
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "param_pill_label"
    )
    val valueColor by animateColorAsState(
        targetValue = when {
            isSelected -> palette.settingsInk
            isModified -> RetCamWarmAmber
            else -> palette.settingsInk
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "param_pill_val"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = glassTint,
                isDark = palette.isDark,
                accentRimColor = if (isSelected) RetCamWarmAmber else if (isModified) RetCamWarmAmber.copy(alpha = 0.45f) else null,
                blurRadius = 11.dp,
                refractionHeight = 7.dp,
                refractionAmount = 14.dp,
                shadowRadius = if (isSelected) 9.dp else 7.dp,
                shadowAlpha = if (isSelected) 0.16f else if (palette.isDark) 0.30f else 0.10f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected || isModified) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp)
                    .size(if (isSelected) 7.5.dp else 5.5.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) RetCamWarmAmber else RetCamWarmAmber.copy(alpha = 0.72f))
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                color = labelColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formattedValue,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 14.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                softWrap = false
            )
        }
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

        val defaultX = padX + defaultFraction * usableW
        drawCircle(
            color = trackColor.copy(alpha = 0.85f),
            radius = 2.dp.toPx(),
            center = Offset(defaultX, 3.dp.toPx())
        )

        val currentX = padX + valueFraction * usableW
        drawLine(
            color = accentColor,
            start = Offset(defaultX, h - 1.5.dp.toPx()),
            end = Offset(currentX, h - 1.5.dp.toPx()),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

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
 * slot. Dragging left/right rotates the foreshortened cylindrical ridges across the curved barrel
 * and adjusts [value] across the expanded parameter range with crisp haptic detent ticks.
 */
@Composable
internal fun TactileRidgedMetallicDialWheel(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    detentStep: Float,
    wheelPhase: Float,
    onWheelPhaseChange: (Float) -> Unit,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onDetentTick: ((Float) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val latestValue by rememberUpdatedState(value)
    val latestRange by rememberUpdatedState(range)
    val latestDefault by rememberUpdatedState(defaultValue)
    val latestDetentStep by rememberUpdatedState(detentStep)
    val latestPhase by rememberUpdatedState(wheelPhase)
    val latestOnPhaseChange by rememberUpdatedState(onWheelPhaseChange)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnDetentTick by rememberUpdatedState(onDetentTick)

    val outerCorner = if (compact) 10.dp else 14.dp
    val bezelPadH = if (compact) 4.dp else 8.dp
    val bezelPadV = if (compact) 3.dp else 6.dp
    val sweepMultiplier = 1.45f

    Box(
        modifier = modifier
            .shadow(
                elevation = if (compact) 3.dp else 2.dp,
                shape = RoundedCornerShape(outerCorner),
                ambientColor = Color.Black.copy(alpha = 0.42f),
                spotColor = Color.Black.copy(alpha = 0.50f)
            )
            .clip(RoundedCornerShape(outerCorner))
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
                shape = RoundedCornerShape(outerCorner)
            )
            .padding(horizontal = bezelPadH, vertical = bezelPadV)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnValueChange(latestDefault)
                    }
                )
            }
            .pointerInput(sweepMultiplier) {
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
                        val widthPx = size.width.toFloat().coerceAtLeast(140f)
                        val span = (latestRange.endInclusive - latestRange.start).coerceAtLeast(0.001f)
                        val deltaVal = (dragAmount / (widthPx * sweepMultiplier)) * span
                        val nextVal = (workingValue + deltaVal)
                            .coerceIn(latestRange.start, latestRange.endInclusive)

                        val atBoundary = (nextVal == workingValue)
                        workingPhase += if (atBoundary) dragAmount * 0.0045f else dragAmount * 0.0195f
                        latestOnPhaseChange(workingPhase)

                        if (nextVal != workingValue) {
                            workingValue = nextVal
                            val step = latestDetentStep.coerceAtLeast(0.001f)
                            val detentIndex = (workingValue / step).roundToInt()
                            if (detentIndex != lastDetentIndex) {
                                lastDetentIndex = detentIndex
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnDetentTick?.invoke(
                                    ((workingValue - latestRange.start) / span).coerceIn(0f, 1f)
                                )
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
            val slotCorner = (if (compact) 6.dp else 9.dp).toPx()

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
                val drumInsetX = (if (compact) 2.dp else 4.dp).toPx()
                val drumLeft = drumInsetX
                val drumRight = w - drumInsetX
                val drumW = (drumRight - drumLeft).coerceAtLeast(1f)
                val drumCenterX = w * 0.5f
                val drumHalfW = drumW * 0.5f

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
                    val depthFactor = (0.45f + 0.55f * cosT).coerceIn(0.35f, 1f)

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

                    drawRoundRect(
                        color = Color(0xFF625F59).copy(alpha = 0.55f * depthFactor),
                        topLeft = Offset(grooveLeft + grooveWidth * 0.16f, topY + 1.5.dp.toPx()),
                        size = Size(grooveWidth * 0.68f, (chamferBottomY - topY).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(grooveHalfW * 0.8f, grooveHalfW * 0.8f)
                    )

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

                        drawRoundRect(
                            color = Color(0xFF7C7973).copy(alpha = 0.85f * depthFactor),
                            topLeft = Offset(crestCenterX - ridgeHalfW * 0.65f, bottomY - 2.dp.toPx()),
                            size = Size(ridgeHalfW * 1.3f, 5.dp.toPx() * cosT),
                            cornerRadius = CornerRadius(ridgeHalfW * 0.5f, ridgeHalfW * 0.5f)
                        )
                    }
                }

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
