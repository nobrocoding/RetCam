package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.FilmPack
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.HandwritingInk
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LoadedBadgeYellow
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PaperMutedInk
import com.example.ui.theme.PolaroidPaper
import com.example.ui.theme.PolaroidPaperBottom
import java.io.File
import java.util.Locale

/**
 * Dark charcoal (#1E1E20) Film Packs bottom sheet featuring:
 * - "Film Packs" header
 * - Segmented tabs: "Film Packs" | "Film Pack Creator"
 * - Category filters + horizontal carousel of 23 Polaroid preview cards (active pack has yellow "LOADED" badge)
 * - Pack name + description below, plus interactive Film Pack Creator tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilmPackSheet(
    filmPacks: List<FilmPack>,
    packPreviewModels: Map<String, String> = emptyMap(),
    selectedPackId: String,
    onSelectPack: (FilmPack) -> Unit,
    onCreateCustomPack: (FilmPack) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var focusedPackId by remember(selectedPackId, filmPacks) {
        mutableStateOf(
            filmPacks.firstOrNull { it.id == selectedPackId }?.id
                ?: filmPacks.firstOrNull()?.id.orEmpty()
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.background,
        contentColor = colorScheme.onBackground,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colorScheme.outline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // Centered "Film Packs" Header
            Text(
                text = stringResource(R.string.film_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colorScheme.onBackground,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Segmented Tabs: Film Packs | Film Pack Creator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SheetSegmentTab(
                    label = stringResource(R.string.film_tab_packs),
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_film_packs")
                )
                SheetSegmentTab(
                    label = stringResource(R.string.film_tab_creator),
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_film_pack_creator")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (activeTab == 0) {
                FilmPacksCarouselContent(
                    filmPacks = filmPacks,
                    packPreviewModels = packPreviewModels,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { cat ->
                        selectedCategory = cat
                        val filtered = if (cat == null) filmPacks else filmPacks.filter { it.category == cat }
                        if (filtered.none { it.id == focusedPackId }) {
                            filtered.firstOrNull()?.let { focusedPackId = it.id }
                        }
                    },
                    loadedPackId = selectedPackId,
                    focusedPackId = focusedPackId,
                    onFocusPack = { focusedPackId = it.id },
                    onLoadPack = { pack ->
                        onSelectPack(pack)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f, fill = false)
                )
            } else {
                FilmPackCreatorContent(
                    onSaveAndLoad = { customPack ->
                        onCreateCustomPack(customPack)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}

@Composable
private fun SheetSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp)
        )
    }
}

@Composable
private fun FilmPacksCarouselContent(
    filmPacks: List<FilmPack>,
    packPreviewModels: Map<String, String>,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit,
    loadedPackId: String,
    focusedPackId: String,
    onFocusPack: (FilmPack) -> Unit,
    onLoadPack: (FilmPack) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val categories = remember(filmPacks) { filmPacks.map { it.category }.distinct() }
    val visiblePacks = remember(filmPacks, selectedCategory) {
        if (selectedCategory == null) filmPacks else filmPacks.filter { it.category == selectedCategory }
    }
    val focusedPack = visiblePacks.firstOrNull { it.id == focusedPackId }
        ?: visiblePacks.firstOrNull()
        ?: FilmPack.FallbackPlaceholder
    val isFocusedLoaded = focusedPack.id == loadedPackId

    val carouselState = rememberLazyListState()
    val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState)
    LaunchedEffect(selectedCategory, loadedPackId) {
        val loadedIndex = visiblePacks.indexOfFirst { it.id == loadedPackId }
        if (loadedIndex >= 0) {
            carouselState.scrollToItem(loadedIndex)
        } else {
            carouselState.scrollToItem(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Horizontal category filter pills
        if (categories.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = {
                            Text(
                                text = "All (${filmPacks.size})",
                                style = MaterialTheme.typography.labelSmall,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colorScheme.surface,
                            labelColor = colorScheme.onSurfaceVariant,
                            selectedContainerColor = colorScheme.onBackground,
                            selectedLabelColor = colorScheme.background
                        )
                    )
                }
                items(categories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        label = {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelSmall,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colorScheme.surface,
                            labelColor = colorScheme.onSurfaceVariant,
                            selectedContainerColor = colorScheme.onBackground,
                            selectedLabelColor = colorScheme.background
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Horizontal carousel of Polaroid preview cards with smooth snap fling and breathing room
        LazyRow(
            state = carouselState,
            flingBehavior = snapFlingBehavior,
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("film_packs_carousel")
        ) {
            items(visiblePacks, key = { it.id }) { pack ->
                val isLoaded = pack.id == loadedPackId
                val isFocused = pack.id == focusedPack.id

                CarouselPolaroidPreviewCard(
                    pack = pack,
                    previewModel = packPreviewModels[pack.id],
                    isLoaded = isLoaded,
                    isFocused = isFocused,
                    onClick = {
                        if (isFocused && !isLoaded) {
                            onLoadPack(pack)
                        } else {
                            onFocusPack(pack)
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Pack name + description below carousel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Text(
                    text = focusedPack.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp,
                    color = colorScheme.onBackground,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = CircleShape,
                    color = colorScheme.surface,
                    modifier = Modifier.border(1.dp, colorScheme.outline, CircleShape)
                ) {
                    Text(
                        text = focusedPack.category.uppercase(Locale.US),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = describeFilmPack(focusedPack),
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 20.sp,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (!isFocusedLoaded) {
                val ctaInteraction = remember { MutableInteractionSource() }
                val ctaPressed by ctaInteraction.collectIsPressedAsState()
                val ctaScale by animateFloatAsState(
                    targetValue = if (ctaPressed) 0.96f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessHigh
                    ),
                    label = "load_pack_cta_scale"
                )
                Button(
                    onClick = { onLoadPack(focusedPack) },
                    interactionSource = ctaInteraction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LoadedBadgeYellow,
                        contentColor = CameraBodyDark
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .height(48.dp)
                        .graphicsLayer {
                            scaleX = ctaScale
                            scaleY = ctaScale
                        }
                        .testTag("load_film_pack_button")
                ) {
                    Text(
                        text = "${stringResource(R.string.load_pack_cta)} · ${focusedPack.defaultShotCount} ${if (focusedPack.isPhotoBooth) "STRIPS" else "SHOTS"}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colorScheme.surface,
                    modifier = Modifier.border(1.dp, palette.accentAmber.copy(alpha = 0.7f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = "CURRENTLY LOADED",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.accentAmber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CarouselPolaroidPreviewCard(
    pack: FilmPack,
    previewModel: String?,
    isLoaded: Boolean,
    isFocused: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.93f
            isFocused -> 1f
            else -> 0.955f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "carousel_card_scale"
    )
    val cardElevation by animateDpAsState(
        targetValue = when {
            isPressed -> 4.dp
            isFocused -> 14.dp
            else -> 6.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "carousel_card_elevation"
    )
    val borderColor = when {
        isLoaded -> LoadedBadgeYellow
        isFocused -> PolaroidPaper.copy(alpha = 0.78f)
        else -> Color(0xFFDAD5CA)
    }

    Box(
        modifier = Modifier
            .width(176.dp)
            .aspectRatio(POLAROID_ASPECT_RATIO)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .shadow(elevation = cardElevation, shape = RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.linearGradient(listOf(PolaroidPaper, PolaroidPaperBottom)))
            .border(
                width = if (isLoaded || isFocused) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)
            .testTag("film_pack_item_${pack.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1:1 preview window rendering the locally cached/embedded film sample with smooth crossfade
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(buildPackPreviewBrush(pack))
            ) {
                if (!previewModel.isNullOrBlank()) {
                    val imageData: Any = if (previewModel.startsWith("/")) {
                        File(previewModel)
                    } else {
                        previewModel
                    }
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageData)
                            .crossfade(280)
                            .memoryCacheKey("film_preview_${pack.id}")
                            .build(),
                        contentDescription = "${pack.name} film look preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Subtle instant placeholder while the local preview finishes caching on first launch
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (pack.isPhotoBooth) {
                            val stripW = size.width * 0.42f
                            val stripH = size.height * 0.88f
                            val left = (size.width - stripW) / 2f
                            val top = (size.height - stripH) / 2f
                            drawRect(
                                color = PolaroidPaper,
                                topLeft = Offset(left, top),
                                size = Size(stripW, stripH)
                            )
                            val pad = stripW * 0.11f
                            val frameW = stripW - pad * 2f
                            val frameH = (stripH - pad * 6.5f) / 4f
                            for (i in 0 until 4) {
                                val fy = top + pad + i * (frameH + pad * 0.8f)
                                drawRect(
                                    color = Color(0xFF2B2825).copy(alpha = 0.85f - i * 0.08f),
                                    topLeft = Offset(left + pad, fy),
                                    size = Size(frameW, frameH)
                                )
                            }
                        } else {
                            val center = Offset(size.width * 0.68f, size.height * 0.32f)
                            drawCircle(
                                color = PolaroidPaper.copy(alpha = 0.45f),
                                radius = size.minDimension * 0.14f,
                                center = center
                            )
                        }
                    }
                }

                // Crisp yellow "LOADED" pill badge anchored cleanly inside top-right corner
                if (isLoaded) {
                    Surface(
                        shape = CircleShape,
                        color = LoadedBadgeYellow,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Classic Polaroid chin with film pack title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = pack.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 17.sp,
                        color = HandwritingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pack.category.uppercase(Locale.US),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.5.sp,
                        lineHeight = 11.sp,
                        letterSpacing = 0.5.sp,
                        color = PaperMutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FilmPackCreatorContent(
    onSaveAndLoad: (FilmPack) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf("Custom Lab") }
    var exposureBias by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1.05f) }
    var saturation by remember { mutableFloatStateOf(1.0f) }
    var warmth by remember { mutableFloatStateOf(0.1f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var liftedBlacks by remember { mutableFloatStateOf(0.06f) }
    var grainIntensity by remember { mutableFloatStateOf(0.18f) }
    var vignette by remember { mutableFloatStateOf(0.22f) }
    var halation by remember { mutableFloatStateOf(0.10f) }
    var isMonochrome by remember { mutableStateOf(false) }
    var doubleVisionOffset by remember { mutableFloatStateOf(0f) }
    var vhsScanlines by remember { mutableFloatStateOf(0f) }

    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 24) name = it },
            label = { Text("Pack Name", style = MaterialTheme.typography.labelMedium) },
            singleLine = true,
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

        CreatorSlider("Exposure", exposureBias, -1.0f..1.0f) { exposureBias = it }
        CreatorSlider("Contrast", contrast, 0.7f..1.5f) { contrast = it }
        CreatorSlider("Saturation", saturation, 0f..1.6f) { saturation = it }
        CreatorSlider("Warmth", warmth, -0.5f..0.5f) { warmth = it }
        CreatorSlider("Tint", tint, -0.3f..0.3f) { tint = it }
        CreatorSlider("Lifted Blacks", liftedBlacks, 0f..0.25f) { liftedBlacks = it }
        CreatorSlider("Grain", grainIntensity, 0f..0.5f) { grainIntensity = it }
        CreatorSlider("Vignette", vignette, 0f..0.6f) { vignette = it }
        CreatorSlider("Halation", halation, 0f..0.35f) { halation = it }
        CreatorSlider("Double Vision", doubleVisionOffset, 0f..0.04f) { doubleVisionOffset = it }
        CreatorSlider("VHS Scanlines", vhsScanlines, 0f..1f) { vhsScanlines = it }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Monochrome B&W",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onBackground
            )
            Switch(
                checked = isMonochrome,
                onCheckedChange = { isMonochrome = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colorScheme.onSecondary,
                    checkedTrackColor = palette.accentAmber
                )
            )
        }

        Button(
            onClick = {
                val safeName = name.trim().ifEmpty { "Custom Lab" }
                val pack = FilmPack(
                    id = "custom_${System.currentTimeMillis()}",
                    name = safeName,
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
                    vhsScanlines = vhsScanlines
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
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun CreatorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = colorScheme.onBackground)
            Text(
                text = String.format(Locale.US, "%.2f", value),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentAmber
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.accentAmber,
                activeTrackColor = palette.accentAmber,
                inactiveTrackColor = colorScheme.surfaceVariant
            )
        )
    }
}

private fun describeFilmPack(pack: FilmPack): String {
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
