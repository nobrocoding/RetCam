package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FilmPack
import com.example.graphics.FilmShaderRenderer
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.DisplayHeaderFontFamily
import com.example.ui.theme.HandwritingInk
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LoadedBadgeYellow
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PaperMutedInk
import com.example.ui.theme.PolaroidPaper
import com.example.ui.theme.PolaroidPaperBottom
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RetCamOffWhite
import com.example.ui.theme.RetCamShutterRed
import com.example.ui.theme.RetCamWarmAmber
import com.example.ui.theme.SettingsStripeOrange
import com.example.ui.theme.SettingsStripeRed
import com.example.ui.theme.SettingsStripeTeal
import com.example.ui.theme.SettingsStripeYellow
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StripeGreen
import com.example.ui.theme.StripePurple
import com.example.ui.theme.StripeRed
import com.example.ui.theme.StripeYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val SAMPLE_PREVIEW_SIZE_PX = 440
private const val SAMPLE_PORTRAIT_ASSET = "sample_portrait.jpg"
private const val SAMPLE_CAFE_ASSET = "sample_cafe.jpg"

/**
 * In-memory cache holding the 3 base sample photographs (Coastal, Portrait, Café) and
 * recently GPU-shader-graded previews per FilmPack so tapping across cartridges updates
 * all 3 sample scenes instantaneously in real time.
 */
internal object FilmSamplePreviewCache {
    @Volatile
    private var baseBitmaps: List<Bitmap>? = null

    private val gradedLru = LruCache<String, List<Bitmap>>(8)

    fun getBaseSamplesIfCached(): List<Bitmap>? {
        val existing = baseBitmaps ?: return null
        return if (existing.size == 3 && existing.none { it.isRecycled }) existing else null
    }

    suspend fun getBaseSamples(context: Context): List<Bitmap> {
        getBaseSamplesIfCached()?.let { return it }
        return withContext(Dispatchers.IO) {
            getBaseSamplesIfCached()?.let { return@withContext it }
            val coast = decodeScaledResource(context, R.drawable.img_film_preview_base_1796841668368)
            val portrait = decodeScaledAsset(context, SAMPLE_PORTRAIT_ASSET) ?: coast
            val cafe = decodeScaledAsset(context, SAMPLE_CAFE_ASSET) ?: coast
            val list = listOfNotNull(coast, portrait, cafe)
            if (list.size == 3) {
                baseBitmaps = list
            }
            list
        }
    }

    fun getCachedGraded(packId: String): List<Bitmap>? {
        val cached = gradedLru.get(packId) ?: return null
        return if (cached.size == 3 && cached.none { it.isRecycled }) cached else null
    }

    suspend fun getOrRenderGraded(context: Context, pack: FilmPack): List<Bitmap> {
        getCachedGraded(pack.id)?.let { return it }
        val base = getBaseSamples(context)
        if (base.isEmpty()) return emptyList()
        val rendered = FilmShaderRenderer.renderBatchBitmaps(base, pack)
        if (rendered.size == 3) {
            gradedLru.put(pack.id, rendered)
        }
        return rendered
    }

    suspend fun warmUp(context: Context, activePack: FilmPack) {
        withContext(Dispatchers.IO) {
            runCatching {
                getBaseSamples(context)
                getOrRenderGraded(context, activePack)
            }
        }
    }

    private fun decodeScaledResource(context: Context, resId: Int): Bitmap? {
        return runCatching {
            val decoded = BitmapFactory.decodeResource(context.resources, resId) ?: return null
            scaleToSquare(decoded)
        }.getOrNull()
    }

    private fun decodeScaledAsset(context: Context, assetName: String): Bitmap? {
        return runCatching {
            context.assets.open(assetName).use { stream ->
                val decoded = BitmapFactory.decodeStream(stream) ?: return null
                scaleToSquare(decoded)
            }
        }.getOrNull()
    }

    private fun scaleToSquare(source: Bitmap): Bitmap {
        if (source.width == SAMPLE_PREVIEW_SIZE_PX && source.height == SAMPLE_PREVIEW_SIZE_PX) {
            return source
        }
        return Bitmap.createScaledBitmap(source, SAMPLE_PREVIEW_SIZE_PX, SAMPLE_PREVIEW_SIZE_PX, true).also {
            if (it !== source && !source.isRecycled) source.recycle()
        }
    }
}

/**
 * Eight Shot-inspired Film Packs bottom sheet featuring:
 * - Top horizontal Polaroid preview card swiping/tapping across 3 embedded sample photos
 *   rendered live through the selected film pack's GPU shader (with yellow "LOADED" badge).
 * - Centered film pack name & evocative description.
 * - Horizontal LazyRow of RetCam's custom brand-colored sculpted film cartridges with crisp
 *   white/amber highlight border on the selected roll.
 * - Full-width "Load Film" / "Reload Film" button at the bottom, plus Film Pack Creator tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilmPackSheet(
    visible: Boolean,
    filmPacks: List<FilmPack>,
    packPreviewModels: Map<String, String> = emptyMap(),
    selectedPackId: String,
    onSelectPack: (FilmPack) -> Unit,
    onReloadPack: () -> Unit = {},
    onCreateCustomPack: (FilmPack) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return

    // Fresh SheetState with skipPartiallyExpanded = true so pulling down never pauses halfway
    // and ModalBottomSheet handles its own swipe-down physics directly without double-calling hide().
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var isProgrammaticDismiss by remember { mutableStateOf(false) }

    fun animateDismiss(afterHide: (() -> Unit)? = null) {
        if (isProgrammaticDismiss) return
        isProgrammaticDismiss = true
        scope.launch {
            try {
                sheetState.hide()
            } finally {
                onDismiss()
                afterHide?.invoke()
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val sheetBgColor = if (palette.isDark) CameraBodyDark else RetCamOffWhite
    var activeTab by remember { mutableIntStateOf(0) }
    var focusedPackId by remember(selectedPackId, filmPacks) {
        mutableStateOf(
            filmPacks.firstOrNull { it.id == selectedPackId }?.id
                ?: filmPacks.firstOrNull()?.id.orEmpty()
        )
    }

    val sheetTopShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = {
            if (!isProgrammaticDismiss) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        shape = sheetTopShape,
        containerColor = sheetBgColor,
        contentColor = colorScheme.onBackground,
        dragHandle = {
            // Signature 4-color rainbow stripe flush at the very top edge + pull-down handle pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(sheetTopShape)
                    .background(sheetBgColor),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .testTag("film_sheet_rainbow_stripe")
                ) {
                    listOf(
                        SettingsStripeRed,
                        SettingsStripeOrange,
                        SettingsStripeYellow,
                        SettingsStripeTeal
                    ).forEach { stripeColor ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(stripeColor)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 42.dp, height = 4.5.dp)
                            .clip(CircleShape)
                            .background(colorScheme.outline.copy(alpha = 0.65f))
                    )
                }
            }
        }
    ) {
        val haptics = LocalHapticFeedback.current
        LiquidGlassBackdropContainer(
            backgroundColor = sheetBgColor,
            isDark = palette.isDark,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp)
            ) {
                // Header row: Bold geometric uppercase title on left + Circular Liquid Glass close button on right
                val sheetHeaderTitle = if (activeTab == 0) {
                    stringResource(R.string.film_sheet_title).uppercase(Locale.US)
                } else {
                    stringResource(R.string.film_sheet_title).uppercase(Locale.US)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = sheetHeaderTitle,
                        fontFamily = DisplayHeaderFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 26.sp,
                        letterSpacing = 1.2.sp,
                        color = palette.settingsInk,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("film_sheet_header_title")
                    )

                    LiquidGlassCircleButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            animateDismiss()
                        },
                        size = 40.dp,
                        shadowRadius = 8.dp,
                        modifier = Modifier.testTag("film_sheet_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Film Packs",
                            tint = palette.settingsInk.copy(alpha = 0.80f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Apple / iOS-style Liquid Glass Sliding Segmented Tab Bar: Film Packs | Film Pack Creator
                AppleSlidingSegmentedTabBar(
                    leftLabel = stringResource(R.string.film_tab_packs),
                    rightLabel = stringResource(R.string.film_tab_creator),
                    selectedIndex = activeTab,
                    onSelectIndex = { nextIndex ->
                        if (nextIndex != activeTab) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeTab = nextIndex
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

            val builtInPacks = remember(filmPacks) {
                filmPacks.filter { !it.id.startsWith("custom_") && !it.isPhotoBooth }
            }

            var isSheetSettled by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(240L)
                isSheetSettled = true
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val movingForward = targetState > initialState
                    val slideSpring = spring<IntOffset>(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                    val fadeSpring = spring<Float>(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                    val enter = slideInHorizontally(
                        animationSpec = slideSpring,
                        initialOffsetX = { fullWidth ->
                            if (movingForward) fullWidth / 4 else -fullWidth / 4
                        }
                    ) + fadeIn(animationSpec = fadeSpring)
                    val exit = slideOutHorizontally(
                        animationSpec = slideSpring,
                        targetOffsetX = { fullWidth ->
                            if (movingForward) -fullWidth / 4 else fullWidth / 4
                        }
                    ) + fadeOut(animationSpec = fadeSpring)
                    (enter togetherWith exit).using(
                        SizeTransform(
                            clip = true,
                            sizeAnimationSpec = { _, _ ->
                                spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            }
                        )
                    )
                },
                label = "film_sheet_tab_content",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) { tab ->
                if (tab == 0) {
                    FilmPacksEightShotContent(
                        filmPacks = filmPacks,
                        loadedPackId = selectedPackId,
                        focusedPackId = focusedPackId,
                        isSheetSettled = isSheetSettled,
                        onFocusPack = { focusedPackId = it.id },
                        onLoadPack = { pack ->
                            animateDismiss {
                                onSelectPack(pack)
                            }
                        },
                        onReloadPack = {
                            animateDismiss {
                                onReloadPack()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    FilmPackCreatorContent(
                        builtInPacks = builtInPacks,
                        onSaveAndLoad = { customPack ->
                            animateDismiss {
                                onCreateCustomPack(customPack)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun AppleSlidingSegmentedTabBar(
    leftLabel: String,
    rightLabel: String,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val trackBg = if (palette.isDark) {
        Color(0xFF282A30).copy(alpha = 0.65f)
    } else {
        Color(0xFFE7E5DF).copy(alpha = 0.85f)
    }
    val trackBorder = if (palette.isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color(0xFFD5D2CA).copy(alpha = 0.85f)
    }
    val activePillTint = if (palette.isDark) {
        Color(0xFF42454E).copy(alpha = 0.78f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.90f)
    }

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(trackBg)
            .border(1.dp, trackBorder, CircleShape)
            .padding(3.5.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val segmentWidth = maxWidth / 2f
            val hasValidSize = segmentWidth > 4.dp && maxHeight > 4.dp
            val pillOffsetX by animateDpAsState(
                targetValue = if (selectedIndex == 0) 0.dp else segmentWidth,
                animationSpec = LiquidGlassSpringSpecDp,
                label = "apple_segmented_pill_offset"
            )

            // Smoothly gliding Liquid Glass pill indicator behind the active tab
            if (hasValidSize) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillOffsetX.roundToPx(), 0) }
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = activePillTint,
                            isDark = palette.isDark,
                            blurRadius = 10.dp,
                            refractionHeight = 6.dp,
                            refractionAmount = 12.dp,
                            shadowRadius = 7.dp,
                            shadowAlpha = if (palette.isDark) 0.36f else 0.11f
                        )
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                SheetSegmentTabLabel(
                    label = leftLabel,
                    selected = selectedIndex == 0,
                    onClick = { onSelectIndex(0) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("tab_film_packs")
                )
                SheetSegmentTabLabel(
                    label = rightLabel,
                    selected = selectedIndex == 1,
                    onClick = { onSelectIndex(1) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("tab_film_pack_creator")
                )
            }
        }
    }
}

@Composable
private fun SheetSegmentTabLabel(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val textColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
        animationSpec = LiquidGlassSpringSpecColor,
        label = "segmented_tab_label_color"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(9.5.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun FilmPacksEightShotContent(
    filmPacks: List<FilmPack>,
    loadedPackId: String,
    focusedPackId: String,
    isSheetSettled: Boolean,
    onFocusPack: (FilmPack) -> Unit,
    onLoadPack: (FilmPack) -> Unit,
    onReloadPack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val scope = rememberCoroutineScope()

    val focusedPack = filmPacks.firstOrNull { it.id == focusedPackId }
        ?: filmPacks.firstOrNull()
        ?: FilmPack.FallbackPlaceholder
    val isFocusedLoaded = focusedPack.id == loadedPackId

    val sampleLabels = listOf(
        stringResource(R.string.sample_scene_coast),
        stringResource(R.string.sample_scene_portrait),
        stringResource(R.string.sample_scene_cafe)
    )
    val samplePagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val initialCartridgeIndex = remember(filmPacks) {
        val idx = filmPacks.indexOfFirst { it.id == focusedPackId }
        (idx - 1).coerceAtLeast(0)
    }
    val cartridgeRowState = rememberLazyListState(initialFirstVisibleItemIndex = initialCartridgeIndex)
    val sheetContentScrollState = rememberScrollState()

    // Base ungraded samples (instant RAM hit if warmed) + live GPU-graded samples;
    // uncached decodes & shader renders defer until the sheet slide-in gesture settles.
    var baseSamples by remember {
        mutableStateOf(FilmSamplePreviewCache.getBaseSamplesIfCached().orEmpty())
    }
    var gradedSamples by remember {
        mutableStateOf(FilmSamplePreviewCache.getCachedGraded(focusedPack.id).orEmpty())
    }

    LaunchedEffect(isSheetSettled) {
        if (baseSamples.size < 3 && isSheetSettled) {
            baseSamples = FilmSamplePreviewCache.getBaseSamples(context)
        }
    }

    LaunchedEffect(focusedPack.id, isSheetSettled) {
        val cached = FilmSamplePreviewCache.getCachedGraded(focusedPack.id)
        if (cached != null) {
            gradedSamples = cached
        } else if (isSheetSettled) {
            val rendered = FilmSamplePreviewCache.getOrRenderGraded(context, focusedPack)
            if (rendered.isNotEmpty()) {
                gradedSamples = rendered
            }
        }
    }

    // Keep the currently focused cartridge smoothly scrolled into view after opening settles
    var lastScrolledPackId by remember { mutableStateOf(focusedPack.id) }
    LaunchedEffect(focusedPack.id, filmPacks, isSheetSettled) {
        if (!isSheetSettled || focusedPack.id == lastScrolledPackId) return@LaunchedEffect
        lastScrolledPackId = focusedPack.id
        val idx = filmPacks.indexOfFirst { it.id == focusedPack.id }
        if (idx >= 0) {
            cartridgeRowState.animateScrollToItem(index = (idx - 1).coerceAtLeast(0))
        }
    }

    val displayedSamples = if (gradedSamples.size == 3) gradedSamples else baseSamples

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .verticalScroll(sheetContentScrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Top Sample Preview: vertical 1×4 Photo Booth strip for Photo Booth, or horizontal Polaroid for regular films
        AnimatedContent(
            targetState = focusedPack.isPhotoBooth,
            transitionSpec = {
                val springSpec = spring<Float>(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
                (fadeIn(animationSpec = springSpec) +
                    scaleIn(initialScale = 0.96f, animationSpec = springSpec)) togetherWith
                    (fadeOut(animationSpec = springSpec) +
                        scaleOut(targetScale = 0.96f, animationSpec = springSpec)) using
                    SizeTransform(
                        clip = false,
                        sizeAnimationSpec = { _, _ ->
                            spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        }
                    )
            },
            label = "film_preview_mode_crossfade",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
        ) { isPhotoBoothPack ->
            if (isPhotoBoothPack) {
                PhotoBoothStripSamplePreview(
                    pack = focusedPack,
                    sampleBitmaps = displayedSamples,
                    isLoaded = isFocusedLoaded,
                    onShuffleFrames = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                HorizontalPolaroidSamplePreview(
                    pack = focusedPack,
                    sampleBitmaps = displayedSamples,
                    sampleLabels = sampleLabels,
                    pagerState = samplePagerState,
                    isLoaded = isFocusedLoaded,
                    onSelectSample = { targetIndex ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            samplePagerState.animateScrollToPage(targetIndex)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Centered Film Name & Short Description (smoothly transitions when switching canisters)
        AnimatedContent(
            targetState = focusedPack,
            transitionSpec = {
                val fadeSpring = spring<Float>(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
                (fadeIn(animationSpec = fadeSpring) togetherWith fadeOut(animationSpec = fadeSpring))
                    .using(
                        SizeTransform(
                            clip = false,
                            sizeAnimationSpec = { _, _ ->
                                spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            }
                        )
                    )
            },
            label = "focused_pack_metadata",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) { currentPack ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = currentPack.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 26.sp,
                        color = colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.surface.copy(alpha = 0.72f),
                        modifier = Modifier.border(1.dp, colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Text(
                            text = currentPack.category.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = describeFilmPack(currentPack),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Floating 3D Film Canisters over a subtle curved studio deck (matching the attached render)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .padding(horizontal = 24.dp)
            ) {
                val deckColor = if (palette.isDark) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    Color.Black.copy(alpha = 0.11f)
                }
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, size.height * 0.85f)
                    quadraticTo(
                        size.width * 0.5f,
                        size.height * 0.10f,
                        size.width,
                        size.height * 0.85f
                    )
                }
                drawPath(
                    path = path,
                    color = deckColor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1.25.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
            }

            LazyRow(
                state = cartridgeRowState,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("film_packs_carousel")
            ) {
                itemsIndexed(filmPacks, key = { _, pack -> pack.id }) { _, pack ->
                    val isLoaded = pack.id == loadedPackId
                    val isSelected = pack.id == focusedPack.id

                    CartridgeSelectorItem(
                        pack = pack,
                        isLoaded = isLoaded,
                        isSelected = isSelected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFocusPack(pack)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4. Bottom Primary CTA: Glossy Liquid Glass "Load Film" (amber) or "Reload Film" (red)
        AnimatedContent(
            targetState = Pair(isFocusedLoaded, focusedPack.id),
            transitionSpec = {
                val fadeSpring = spring<Float>(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
                fadeIn(animationSpec = fadeSpring) togetherWith fadeOut(animationSpec = fadeSpring)
            },
            label = "film_cta_button_transition",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) { (loadedState, _) ->
            val ctaInteraction = remember { MutableInteractionSource() }
            val ctaPressed by ctaInteraction.collectIsPressedAsState()
            val ctaScale by animateFloatAsState(
                targetValue = if (ctaPressed) 0.96f else 1f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "load_film_cta_scale"
            )

            if (!loadedState) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .graphicsLayer {
                            scaleX = ctaScale
                            scaleY = ctaScale
                        }
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = RetCamWarmAmber.copy(alpha = 0.90f),
                            isDark = false,
                            accentRimColor = RetCamWarmAmber,
                            blurRadius = 12.dp,
                            refractionHeight = 8.dp,
                            refractionAmount = 16.dp,
                            shadowRadius = 10.dp,
                            shadowAlpha = 0.26f,
                            highlightAlpha = 0.68f
                        )
                        .clickable(
                            interactionSource = ctaInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLoadPack(focusedPack)
                            }
                        )
                        .testTag("load_film_pack_button")
                ) {
                    Text(
                        text = "${stringResource(R.string.load_film_cta)} · ${focusedPack.defaultShotCount} ${if (focusedPack.isPhotoBooth) "STRIPS" else "SHOTS"}",
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        color = PureWhite,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .graphicsLayer {
                            scaleX = ctaScale
                            scaleY = ctaScale
                        }
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = RetCamShutterRed.copy(alpha = 0.90f),
                            isDark = false,
                            accentRimColor = RetCamShutterRed,
                            blurRadius = 12.dp,
                            refractionHeight = 8.dp,
                            refractionAmount = 16.dp,
                            shadowRadius = 10.dp,
                            shadowAlpha = 0.30f,
                            highlightAlpha = 0.68f
                        )
                        .clickable(
                            interactionSource = ctaInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onReloadPack()
                            }
                        )
                        .testTag("reload_film_pack_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${stringResource(R.string.reload_film_cta)} · ${focusedPack.defaultShotCount}/${focusedPack.defaultShotCount}",
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp,
                            color = PureWhite,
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

@Composable
internal fun HorizontalPolaroidSamplePreview(
    pack: FilmPack,
    sampleBitmaps: List<Bitmap>,
    sampleLabels: List<String>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    isLoaded: Boolean,
    onSelectSample: (Int) -> Unit,
    modifier: Modifier = Modifier,
    animateBitmapTransitions: Boolean = true
) {
    val borderColor = if (isLoaded) RetCamWarmAmber.copy(alpha = 0.65f) else Color(0xFFDAD5CA)

    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = -1.6f
            }
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(6.dp),
                ambientColor = Color.Black.copy(alpha = 0.42f),
                spotColor = Color.Black.copy(alpha = 0.50f)
            )
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.linearGradient(listOf(PolaroidPaper, PolaroidPaperBottom)))
            .border(
                width = if (isLoaded) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 12.dp)
            .testTag("film_sample_preview_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Horizontal Polaroid sample viewport (swipe or tap between all 3 GPU-rendered scenes)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.38f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(buildPackPreviewBrush(pack))
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("film_sample_preview_pager")
                ) { pageIndex ->
                    val bitmap = sampleBitmaps.getOrNull(pageIndex)
                    val sampleLabel = sampleLabels.getOrElse(pageIndex) { "Sample ${pageIndex + 1}" }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onSelectSample((pageIndex + 1) % 3)
                            }
                    ) {
                        if (animateBitmapTransitions) {
                            Crossfade(
                                targetState = bitmap,
                                animationSpec = spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "sample_shader_crossfade_$pageIndex"
                            ) { currentBitmap ->
                                val imageBitmap = remember(currentBitmap) {
                                    if (currentBitmap != null && !currentBitmap.isRecycled) {
                                        currentBitmap.asImageBitmap()
                                    } else {
                                        null
                                    }
                                }
                                if (imageBitmap != null) {
                                    Image(
                                        bitmap = imageBitmap,
                                        contentDescription = "${pack.name} preview on $sampleLabel scene",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(buildPackPreviewBrush(pack))
                                    )
                                }
                            }
                        } else {
                            val imageBitmap = remember(bitmap) {
                                if (bitmap != null && !bitmap.isRecycled) {
                                    bitmap.asImageBitmap()
                                } else {
                                    null
                                }
                            }
                            if (imageBitmap != null) {
                                Image(
                                    bitmap = imageBitmap,
                                    contentDescription = "${pack.name} preview on $sampleLabel scene",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(buildPackPreviewBrush(pack))
                                )
                            }
                        }
                    }
                }

                // Subtle top-left scene counter / Photo Booth format badge
                val activeLabel = sampleLabels.getOrElse(pagerState.currentPage) { "" }.uppercase(Locale.US)
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (pack.isPhotoBooth) {
                            "1×4 STRIP · $activeLabel"
                        } else {
                            "0${pagerState.currentPage + 1}/03 · $activeLabel"
                        },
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

                // Glossy amber Liquid Glass "LOADED" pill badge in top-right when viewing the active film pack
                if (isLoaded) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .retCamLiquidGlass(
                                shape = CircleShape,
                                tint = RetCamWarmAmber.copy(alpha = 0.84f),
                                isDark = false,
                                accentRimColor = RetCamWarmAmber,
                                blurRadius = 8.dp,
                                refractionHeight = 5.dp,
                                refractionAmount = 10.dp,
                                shadowRadius = 6.dp,
                                shadowAlpha = 0.24f
                            )
                            .testTag("loaded_pack_badge")
                    ) {
                        Text(
                            text = stringResource(R.string.loaded_badge),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            lineHeight = 11.sp,
                            letterSpacing = 0.9.sp,
                            color = PureWhite,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp)
                        )
                    }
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
                        val active = pagerState.currentPage == idx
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

/**
 * Vertical 1×4 Photo Booth strip preview card shown when [FilmPack.isPhotoBooth] is selected.
 * Matches the vertical footprint of [HorizontalPolaroidSamplePreview] so switching rolls never
 * causes sheet height jumps, while prominently showcasing 4 stacked mini sample frames inside
 * a crisp white photo-booth strip border.
 */
@Composable
private fun PhotoBoothStripSamplePreview(
    pack: FilmPack,
    sampleBitmaps: List<Bitmap>,
    isLoaded: Boolean,
    onShuffleFrames: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    var frameOffset by remember(pack.id) { mutableIntStateOf(0) }

    val stageBrush = if (palette.isDark) {
        Brush.verticalGradient(
            listOf(Color(0xFF1A1B1F), Color(0xFF121316))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFEBE6DD), Color(0xFFDFD9CE))
        )
    }
    val stageBorderColor = when {
        isLoaded -> LoadedBadgeYellow
        palette.isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.Black.copy(alpha = 0.08f)
    }

    // 4-frame sequence cycling cleanly across all 3 embedded sample scenes
    val frameOrder = remember(frameOffset) {
        listOf(
            (frameOffset + 1) % 3, // Portrait
            (frameOffset + 2) % 3, // Café
            (frameOffset + 0) % 3, // Coastal
            (frameOffset + 1) % 3  // Close-up alternate frame
        )
    }

    Box(
        modifier = modifier
            .aspectRatio(1.22f)
            .clip(RoundedCornerShape(12.dp))
            .background(stageBrush)
            .border(
                width = if (isLoaded) 2.dp else 1.dp,
                color = stageBorderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                frameOffset = (frameOffset + 1) % 3
                onShuffleFrames()
            }
            .testTag("photo_booth_strip_preview_card")
    ) {
        // Top-left 1×4 format pill
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.56f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Text(
                text = "1×4 STRIP",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 8.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = PolaroidPaper,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp)
            )
        }

        // Top-right yellow "LOADED" badge when Photo Booth is the active pack
        if (isLoaded) {
            Surface(
                shape = CircleShape,
                color = LoadedBadgeYellow,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .border(0.75.dp, CameraBodyDark.copy(alpha = 0.22f), CircleShape)
                    .testTag("loaded_pack_badge")
            ) {
                Text(
                    text = stringResource(R.string.loaded_badge),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 0.9.sp,
                    color = CameraBodyDark,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp)
                )
            }
        }

        // Centered tactile vertical 1×4 Photo Booth strip with crisp white border
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .padding(vertical = 10.dp)
                .aspectRatio(0.35f, matchHeightConstraintsFirst = true)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(4.dp),
                    ambientColor = Color.Black.copy(alpha = 0.50f),
                    spotColor = Color.Black.copy(alpha = 0.60f)
                )
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), PolaroidPaper)))
                .border(
                    width = 0.75.dp,
                    color = Color(0xFFDAD5CA),
                    shape = RoundedCornerShape(4.dp)
                )
                .padding(start = 5.dp, end = 5.dp, top = 5.dp, bottom = 5.dp)
                .testTag("photo_booth_strip_frame_column")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.5.dp)
                ) {
                    frameOrder.forEachIndexed { slotIndex, sampleIndex ->
                        val bitmap = sampleBitmaps.getOrNull(sampleIndex)
                        val isAlternateCrop = slotIndex == 3

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(buildPackPreviewBrush(pack))
                                .border(
                                    width = 0.5.dp,
                                    color = Color.Black.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(1.5.dp)
                                )
                        ) {
                            Crossfade(
                                targetState = bitmap,
                                animationSpec = spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "booth_strip_frame_$slotIndex"
                            ) { currentBitmap ->
                                val imageBitmap = remember(currentBitmap) {
                                    if (currentBitmap != null && !currentBitmap.isRecycled) {
                                        currentBitmap.asImageBitmap()
                                    } else {
                                        null
                                    }
                                }
                                if (imageBitmap != null) {
                                    Image(
                                        bitmap = imageBitmap,
                                        contentDescription = "${pack.name} strip frame ${slotIndex + 1} of 4",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                if (isAlternateCrop) {
                                                    scaleX = -1.16f
                                                    scaleY = 1.16f
                                                }
                                            }
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(buildPackPreviewBrush(pack))
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Subtle classic strip stamp in the bottom white chin
                Text(
                    text = "RETCAM · 4X",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 6.5.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = HandwritingInk.copy(alpha = 0.75f),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Subtle interactive hint in bottom-right corner of the studio stage
        Text(
            text = "4 SHOTS · TAP TO CYCLE",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            color = if (palette.isDark) Color.White.copy(alpha = 0.44f) else Color.Black.copy(alpha = 0.44f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun CartridgeSelectorItem(
    pack: FilmPack,
    isLoaded: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val itemScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.90f
            isSelected -> 1.12f
            else -> 0.88f
        },
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cartridge_item_scale"
    )
    val itemOffsetY by animateDpAsState(
        targetValue = if (isSelected) (-6).dp else 2.dp,
        animationSpec = LiquidGlassSpringSpecDp,
        label = "cartridge_item_lift"
    )
    val dotSize by animateDpAsState(
        targetValue = if (isSelected) 7.dp else 5.dp,
        animationSpec = LiquidGlassSpringSpecDp,
        label = "cartridge_dot_size"
    )
    val dotColor by animateColorAsState(
        targetValue = when {
            isSelected && isLoaded -> RetCamWarmAmber
            isSelected -> if (palette.isDark) PureWhite else palette.settingsInk
            isLoaded -> RetCamWarmAmber.copy(alpha = 0.55f)
            else -> colorScheme.outline.copy(alpha = 0.45f)
        },
        animationSpec = LiquidGlassSpringSpecColor,
        label = "cartridge_dot_color"
    )

    Column(
        modifier = Modifier
            .width(86.dp)
            .offset { IntOffset(0, itemOffsetY.roundToPx()) }
            .graphicsLayer {
                scaleX = itemScale
                scaleY = itemScale
                alpha = if (isSelected) 1f else 0.84f
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag("film_pack_item_${pack.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        FilmPackCartridgePreview(
            pack = pack,
            isLoaded = isLoaded
        )
        Text(
            text = if (pack.isPhotoBooth) "Photo Booth" else pack.name,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) colorScheme.onBackground else colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(dotColor)
        )
    }
}

internal fun describeFilmPack(pack: FilmPack): String {
    if (pack.isPhotoBooth) {
        return "4-shot timed countdown sequence composited into a classic vertical 1×4 photo booth strip."
    }
    val traits = mutableListOf<String>()
    traits += when {
        pack.isMonochrome && pack.warmth > 0.1f -> "Warm sepia-toned B&W"
        pack.isMonochrome -> "Classic monochrome B&W"
        pack.saturation >= 1.25f -> "Vivid color saturation"
        pack.saturation <= 0.96f -> "Soft pastel color"
        else -> "Balanced color palette"
    }
    if (pack.warmth >= 0.14f && !pack.isMonochrome) traits += "golden warmth"
    else if (pack.warmth <= -0.08f) traits += "cool emerald-cyan tone"
    if (pack.contrast >= 1.20f) traits += "punchy contrast"
    if (pack.liftedBlacks >= 0.08f) traits += "milky lifted shadows"
    if (pack.grainIntensity >= 0.28f) traits += "rich analog grain"
    if (pack.halation >= 0.14f) traits += "warm halation"
    if (pack.doubleVisionOffset >= 0.015f) traits += "prism double-vision"
    if (pack.vhsScanlines >= 0.2f) traits += "retro VHS scanlines"
    if (pack.directFlashFalloff > 0.05f) traits += "direct-flash center pop & dark fall-off"
    return traits.joinToString(" · ").replaceFirstChar { it.uppercase(Locale.US) }
}

private fun buildPackPreviewBrush(pack: FilmPack): Brush {
    if (pack.isPhotoBooth) {
        return Brush.verticalGradient(listOf(Color(0xFF343238), Color(0xFF1F1E22)))
    }
    if (pack.isMonochrome) {
        val rTint = (0.55f + pack.warmth * 0.4f).coerceIn(0.45f, 0.72f)
        val bTint = (0.55f - pack.warmth * 0.45f).coerceIn(0.32f, 0.58f)
        return Brush.verticalGradient(
            listOf(
                Color(rTint, 0.54f, bTint),
                Color(rTint * 0.52f, 0.28f, bTint * 0.52f),
                Color(0.14f + pack.liftedBlacks, 0.13f + pack.liftedBlacks, 0.12f + pack.liftedBlacks)
            )
        )
    }
    val warmR = (0.48f + pack.warmth * 0.55f).coerceIn(0.18f, 0.96f)
    val warmG = (0.54f - pack.tint * 0.50f).coerceIn(0.18f, 0.94f)
    val warmB = (0.62f - pack.warmth * 0.65f).coerceIn(0.18f, 0.96f)
    val sky = Color(warmR, warmG, warmB)
    val horizon = Color(
        (warmR + 0.24f).coerceAtMost(0.98f),
        (warmG + 0.16f).coerceAtMost(0.95f),
        (warmB + 0.06f).coerceAtMost(0.92f)
    )
    val lift = (0.12f + pack.liftedBlacks * 0.9f).coerceIn(0.10f, 0.38f)
    val ground = Color(lift, lift * 0.97f, lift * 0.94f)
    return Brush.verticalGradient(listOf(sky, horizon, ground))
}
