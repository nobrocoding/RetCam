package com.example.ui.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.PrintEntity
import com.example.data.model.AspectFormat
import com.example.data.repository.PrintRepository
import com.example.ui.components.FloatingActionPopupPill
import com.example.ui.components.POLAROID_ASPECT_RATIO
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.CameraDeckSurface
import com.example.ui.theme.CameraSurfaceElevated
import com.example.ui.theme.DisplayHeaderFontFamily
import com.example.ui.theme.HandwritingInk
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PolaroidPaper
import com.example.ui.theme.PolaroidPaperBottom
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShutterRed
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StripeGreen
import com.example.ui.theme.StripePurple
import com.example.ui.theme.StripeRed
import com.example.ui.theme.StripeYellow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
    onOpenPrint: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalRetCamPalette.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 104.dp.toPx() }
    val pullOffset = remember { Animatable(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(1600f) }
    var isDismissed by remember { mutableStateOf(false) }
    var crossedThresholdHaptic by remember { mutableStateOf(false) }
    val latestOnBack by rememberUpdatedState(onBack)

    var printPendingPermanentDelete by remember { mutableStateOf<PrintEntity?>(null) }
    var printsPendingBatchPermanentDelete by remember { mutableStateOf<List<PrintEntity>>(emptyList()) }
    var showEmptyBinConfirm by remember { mutableStateOf(false) }

    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedPrintIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val currentVisiblePrints = if (uiState.isViewingRecycleBin) uiState.deletedPrints else uiState.prints
    val selectedPrints = remember(currentVisiblePrints, selectedPrintIds) {
        currentVisiblePrints.filter { it.id in selectedPrintIds }
    }
    val allVisibleSelected = currentVisiblePrints.isNotEmpty() && selectedPrints.size == currentVisiblePrints.size

    fun exitMultiSelect() {
        isMultiSelectMode = false
        selectedPrintIds = emptySet()
    }

    fun togglePrintSelection(printId: Long) {
        selectedPrintIds = if (printId in selectedPrintIds) {
            selectedPrintIds - printId
        } else {
            selectedPrintIds + printId
        }
    }

    fun enterMultiSelectWith(printId: Long) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        isMultiSelectMode = true
        selectedPrintIds = selectedPrintIds + printId
    }

    LaunchedEffect(uiState.isViewingRecycleBin) {
        exitMultiSelect()
    }

    LaunchedEffect(currentVisiblePrints, isMultiSelectMode) {
        if (!isMultiSelectMode) return@LaunchedEffect
        val validIds = currentVisiblePrints.mapTo(HashSet()) { it.id }
        val pruned = selectedPrintIds.filterTo(HashSet()) { it in validIds }
        if (pruned.size != selectedPrintIds.size) {
            selectedPrintIds = pruned
        }
        if (currentVisiblePrints.isEmpty()) {
            exitMultiSelect()
        }
    }

    // System Back inside Recycle Bin returns to Prints first
    BackHandler(enabled = uiState.isViewingRecycleBin) {
        viewModel.setViewingRecycleBin(false)
    }

    // System Back during Multi-Select exits selection mode before leaving Recycle Bin or Gallery
    BackHandler(enabled = isMultiSelectMode) {
        exitMultiSelect()
    }

    fun settlePullDown(velocityY: Float = 0f) {
        if (isDismissed) return
        val shouldDismiss = pullOffset.value >= dismissThresholdPx ||
            (velocityY > 850f && pullOffset.value >= dismissThresholdPx * 0.4f)
        if (shouldDismiss) {
            isDismissed = true
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            coroutineScope.launch {
                val exitTargetPx = containerHeightPx.coerceAtLeast(dismissThresholdPx * 4f)
                pullOffset.animateTo(
                    targetValue = exitTargetPx,
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                )
                latestOnBack()
            }
        } else {
            crossedThresholdHaptic = false
            coroutineScope.launch {
                pullOffset.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }
    }

    // Nested scroll handoff: when grid/list is scrolled to the very top, pulling down dismisses Gallery
    val pullDownNestedScroll = remember(dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && pullOffset.value > 0f && available.y < 0f) {
                    val next = (pullOffset.value + available.y).coerceAtLeast(0f)
                    val consumedY = next - pullOffset.value
                    coroutineScope.launch { pullOffset.snapTo(next) }
                    if (next < dismissThresholdPx) crossedThresholdHaptic = false
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !isDismissed) {
                    val next = (pullOffset.value + available.y * 0.85f).coerceAtLeast(0f)
                    coroutineScope.launch { pullOffset.snapTo(next) }
                    if (!crossedThresholdHaptic && next >= dismissThresholdPx) {
                        crossedThresholdHaptic = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOffset.value > 0f) {
                    settlePullDown(velocityY = available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // Direct vertical drag modifier for header, handle & empty states
    val directPullDownModifier = Modifier.pointerInput(dismissThresholdPx) {
        detectVerticalDragGestures(
            onVerticalDrag = { change, dragAmount ->
                if (isDismissed) return@detectVerticalDragGestures
                val next = (pullOffset.value + dragAmount * 0.88f).coerceAtLeast(0f)
                if (next > 0f || pullOffset.value > 0f) {
                    change.consume()
                    coroutineScope.launch { pullOffset.snapTo(next) }
                    if (!crossedThresholdHaptic && next >= dismissThresholdPx) {
                        crossedThresholdHaptic = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else if (crossedThresholdHaptic && next < dismissThresholdPx) {
                        crossedThresholdHaptic = false
                    }
                }
            },
            onDragEnd = { settlePullDown() },
            onDragCancel = { settlePullDown() }
        )
    }

    val pullProgress = (pullOffset.value / (containerHeightPx * 0.65f).coerceAtLeast(dismissThresholdPx * 2.4f))
        .coerceIn(0f, 1f)
    val scrimAlpha = (0.42f * (1f - pullProgress)).coerceIn(0f, 0.42f)
    val topPullCorner = (24f * (pullOffset.value / dismissThresholdPx).coerceIn(0f, 1f)).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.height > 0) containerHeightPx = size.height.toFloat()
            }
            .background(Color.Black.copy(alpha = scrimAlpha))
            .testTag("gallery_root_container")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(pullDownNestedScroll)
                .graphicsLayer {
                    translationY = pullOffset.value
                    val scale = 1f - pullProgress * 0.04f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(topStart = topPullCorner, topEnd = topPullCorner))
                .background(palette.settingsBackground)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                }
        ) {
            // 1. Top 4-color rainbow stripe spanning the status bar safe area
            GalleryTopRainbowStripe(modifier = directPullDownModifier)

            // 2. Clean geometric GALLERY header bar (switches seamlessly to Multi-Select bar)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.settingsHeader)
                    .then(directPullDownModifier)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(start = 4.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isMultiSelectMode) {
                        IconButton(
                            onClick = { exitMultiSelect() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("gallery_exit_select_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.gallery_exit_select_desc),
                                tint = palette.settingsInk,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Text(
                            text = stringResource(R.string.gallery_selected_count, selectedPrints.size),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.5.sp,
                            lineHeight = 22.sp,
                            letterSpacing = 1.2.sp,
                            color = palette.settingsInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        HeaderActionPillButton(
                            label = stringResource(
                                if (allVisibleSelected) R.string.gallery_deselect_all
                                else R.string.gallery_select_all
                            ),
                            isHighlighted = allVisibleSelected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedPrintIds = if (allVisibleSelected) {
                                    emptySet()
                                } else {
                                    currentVisiblePrints.mapTo(HashSet()) { it.id }
                                }
                            },
                            modifier = Modifier.testTag("gallery_select_all_button")
                        )
                    } else {
                        IconButton(
                            onClick = {
                                if (uiState.isViewingRecycleBin) {
                                    viewModel.setViewingRecycleBin(false)
                                } else {
                                    onBack()
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("gallery_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.back_to_camera),
                                tint = palette.settingsInk,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (uiState.isViewingRecycleBin) {
                                    stringResource(R.string.gallery_tab_recycle_bin).uppercase(Locale.US)
                                } else {
                                    stringResource(R.string.gallery_title).uppercase(Locale.US)
                                },
                                fontFamily = DisplayHeaderFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 21.sp,
                                lineHeight = 24.sp,
                                letterSpacing = 1.4.sp,
                                color = palette.settingsInk,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("gallery_header_title")
                            )
                            Text(
                                text = if (uiState.isViewingRecycleBin) {
                                    "${uiState.deletedPrints.size} IN BIN"
                                } else {
                                    "${uiState.prints.size} PRINTS"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 13.sp,
                                letterSpacing = 0.8.sp,
                                color = palette.settingsMutedInk,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (currentVisiblePrints.isNotEmpty()) {
                                HeaderActionPillButton(
                                    label = stringResource(R.string.gallery_action_select),
                                    isHighlighted = false,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isMultiSelectMode = true
                                    },
                                    modifier = Modifier.testTag("gallery_select_button")
                                )
                            }

                            if (uiState.recycleBinEnabled) {
                                RecycleBinPillButton(
                                    isViewingRecycleBin = uiState.isViewingRecycleBin,
                                    deletedPrintsCount = uiState.deletedPrints.size,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setViewingRecycleBin(!uiState.isViewingRecycleBin)
                                    }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = palette.settingsDivider, thickness = 1.dp)
            }

            // 3. Subtle centered pull-down handle directly below the header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(directPullDownModifier)
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(palette.headerGrip)
                )
            }

            // 4. Main Gallery Grid or Recycle Bin content + animated Multi-Select Action Bar
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                if (uiState.isViewingRecycleBin) {
                    RecycleBinSection(
                        deletedPrints = uiState.deletedPrints,
                        retentionDays = uiState.recycleBinRetentionDays,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedPrintIds = selectedPrintIds,
                        onToggleSelect = { togglePrintSelection(it.id) },
                        onLongClickSelect = { enterMultiSelectWith(it.id) },
                        onRestore = viewModel::restorePrint,
                        onRequestPermanentDelete = { printPendingPermanentDelete = it },
                        onRequestEmptyBin = { showEmptyBinConfirm = true },
                        emptyStateModifier = directPullDownModifier,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else {
                    if (uiState.availablePackFilters.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = uiState.selectedPackFilter == null,
                                    onClick = { viewModel.selectPackFilter(null) },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.gallery_all_packs),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = uiState.selectedPackFilter == null,
                                        borderColor = palette.settingsBorder,
                                        selectedBorderColor = palette.settingsInk
                                    ),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = palette.settingsCard,
                                        labelColor = palette.settingsMutedInk,
                                        selectedContainerColor = palette.settingsInk,
                                        selectedLabelColor = palette.settingsHeader
                                    )
                                )
                            }
                            items(uiState.availablePackFilters) { packName ->
                                val isSelected = uiState.selectedPackFilter == packName
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.selectPackFilter(packName) },
                                    label = {
                                        Text(
                                            text = packName,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = palette.settingsBorder,
                                        selectedBorderColor = palette.settingsInk
                                    ),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = palette.settingsCard,
                                        labelColor = palette.settingsMutedInk,
                                        selectedContainerColor = palette.settingsInk,
                                        selectedLabelColor = palette.settingsHeader
                                    )
                                )
                            }
                        }
                    }

                    if (uiState.prints.isEmpty()) {
                        EmptyGalleryState(
                            onReturnToCamera = onBack,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(directPullDownModifier)
                        )
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val gridColumns = if (maxWidth >= 600.dp) {
                                GridCells.Adaptive(minSize = 180.dp)
                            } else {
                                GridCells.Fixed(2)
                            }
                            LazyVerticalGrid(
                                columns = gridColumns,
                                contentPadding = PaddingValues(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = 12.dp,
                                    bottom = 16.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 900.dp)
                                    .testTag("gallery_prints_grid")
                            ) {
                                items(uiState.prints, key = { it.id }) { print ->
                                    val isSelected = print.id in selectedPrintIds
                                    GalleryPolaroidTile(
                                        print = print,
                                        isMultiSelectMode = isMultiSelectMode,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (isMultiSelectMode) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                togglePrintSelection(print.id)
                                            } else {
                                                onOpenPrint(print.id)
                                            }
                                        },
                                        onLongClick = {
                                            if (isMultiSelectMode) {
                                                togglePrintSelection(print.id)
                                            } else {
                                                enterMultiSelectWith(print.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // Subtle monospace footer prompt when not in multi-select mode
                        if (!isMultiSelectMode) {
                            Text(
                                text = stringResource(R.string.gallery_tap_to_view_hint),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.2.sp,
                                lineHeight = 16.sp,
                                color = palette.settingsMutedInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 12.dp)
                                    .testTag("gallery_tap_hint")
                            )
                        }
                    }
                }

                // Bottom batch action bar in Multi-Select Mode
                AnimatedVisibility(
                    visible = isMultiSelectMode,
                    enter = slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140))
                ) {
                    GalleryBatchActionBar(
                        isViewingRecycleBin = uiState.isViewingRecycleBin,
                        recycleBinEnabled = uiState.recycleBinEnabled,
                        selectedCount = selectedPrints.size,
                        onMoveToRecycleBin = {
                            if (selectedPrints.isNotEmpty()) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val batch = selectedPrints
                                exitMultiSelect()
                                viewModel.deletePrintsBatch(batch)
                            }
                        },
                        onRestoreSelected = {
                            if (selectedPrints.isNotEmpty()) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val batch = selectedPrints
                                exitMultiSelect()
                                viewModel.restorePrintsBatch(batch)
                            }
                        },
                        onRequestPermanentDeleteSelected = {
                            if (selectedPrints.isNotEmpty()) {
                                printsPendingBatchPermanentDelete = selectedPrints
                            }
                        }
                    )
                }
            }
        }

        FloatingActionPopupPill(
            popup = uiState.actionPopup,
            onDismiss = viewModel::clearActionPopup,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 22.dp, start = 20.dp, end = 20.dp)
        )
    }

    printPendingPermanentDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { printPendingPermanentDelete = null },
            containerColor = palette.settingsCard,
            titleContentColor = palette.settingsInk,
            textContentColor = palette.settingsMutedInk,
            title = { Text(text = stringResource(R.string.permanent_delete_confirm_title)) },
            text = { Text(text = stringResource(R.string.permanent_delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        printPendingPermanentDelete = null
                        viewModel.deletePrintPermanently(target)
                    },
                    modifier = Modifier.testTag("confirm_permanent_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete_permanently),
                        color = ShutterRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { printPendingPermanentDelete = null }) {
                    Text(text = stringResource(R.string.cancel), color = palette.settingsMutedInk)
                }
            }
        )
    }

    if (printsPendingBatchPermanentDelete.isNotEmpty()) {
        val batch = printsPendingBatchPermanentDelete
        val count = batch.size
        AlertDialog(
            onDismissRequest = { printsPendingBatchPermanentDelete = emptyList() },
            containerColor = palette.settingsCard,
            titleContentColor = palette.settingsInk,
            textContentColor = palette.settingsMutedInk,
            title = {
                Text(
                    text = if (count == 1) {
                        stringResource(R.string.permanent_delete_confirm_title)
                    } else {
                        stringResource(R.string.batch_permanent_delete_title, count)
                    }
                )
            },
            text = {
                Text(
                    text = if (count == 1) {
                        stringResource(R.string.permanent_delete_confirm_message)
                    } else {
                        stringResource(R.string.batch_permanent_delete_message, count)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        printsPendingBatchPermanentDelete = emptyList()
                        exitMultiSelect()
                        viewModel.deletePrintsPermanentlyBatch(batch)
                    },
                    modifier = Modifier.testTag("confirm_batch_permanent_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete_permanently),
                        color = ShutterRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { printsPendingBatchPermanentDelete = emptyList() }) {
                    Text(text = stringResource(R.string.cancel), color = palette.settingsMutedInk)
                }
            }
        )
    }

    if (showEmptyBinConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyBinConfirm = false },
            containerColor = palette.settingsCard,
            titleContentColor = palette.settingsInk,
            textContentColor = palette.settingsMutedInk,
            title = { Text(text = stringResource(R.string.empty_bin_confirm_title)) },
            text = { Text(text = stringResource(R.string.empty_bin_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyBinConfirm = false
                        viewModel.emptyRecycleBin()
                    },
                    modifier = Modifier.testTag("confirm_empty_bin_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_empty_bin),
                        color = ShutterRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyBinConfirm = false }) {
                    Text(text = stringResource(R.string.cancel), color = palette.settingsMutedInk)
                }
            }
        )
    }
}

@Composable
internal fun GalleryTopRainbowStripe(modifier: Modifier = Modifier) {
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeight = maxOf(statusTopDp, 16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .testTag("gallery_rainbow_stripe")
    ) {
        listOf(StripePurple, StripeGreen, StripeYellow, StripeRed).forEach { stripeColor ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(stripeColor)
            )
        }
    }
}

@Composable
private fun RecycleBinPillButton(
    isViewingRecycleBin: Boolean,
    deletedPrintsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "recycle_pill_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isViewingRecycleBin) palette.settingsInk else palette.settingsHeader,
        animationSpec = tween(durationMillis = 180),
        label = "recycle_pill_container"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isViewingRecycleBin) {
            palette.settingsInk
        } else if (palette.isDark) {
            palette.settingsBorder
        } else {
            palette.settingsInk.copy(alpha = 0.78f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "recycle_pill_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isViewingRecycleBin) palette.settingsHeader else palette.settingsInk,
        animationSpec = tween(durationMillis = 180),
        label = "recycle_pill_content"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("gallery_tab_recycle_bin"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(containerColor)
                    .border(1.2.dp, borderColor, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(
                        if (isViewingRecycleBin) R.string.recycle_bin_exit_desc
                        else R.string.recycle_bin_pill_desc
                    ),
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = deletedPrintsCount.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Signature orange corner indicator dot matching the Gallery mockup
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 1.dp, y = (-1).dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (deletedPrintsCount > 0 || isViewingRecycleBin) palette.settingsAccent else palette.settingsAccent.copy(alpha = 0.85f))
                    .border(1.dp, palette.settingsHeader, CircleShape)
            )
        }
    }
}

@Composable
private fun HeaderActionPillButton(
    label: String,
    isHighlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val containerColor by animateColorAsState(
        targetValue = if (isHighlighted) palette.settingsInk else palette.settingsHeader,
        animationSpec = tween(durationMillis = 160),
        label = "header_pill_container"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isHighlighted) palette.settingsHeader else palette.settingsInk,
        animationSpec = tween(durationMillis = 160),
        label = "header_pill_content"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isHighlighted -> palette.settingsInk
            palette.isDark -> palette.settingsBorder
            else -> palette.settingsInk.copy(alpha = 0.65f)
        },
        animationSpec = tween(durationMillis = 160),
        label = "header_pill_border"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .clip(CircleShape)
                .background(containerColor)
                .border(1.2.dp, borderColor, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SelectionCheckBadge(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val fillColor by animateColorAsState(
        targetValue = if (isSelected) palette.settingsAccent else Color.Black.copy(alpha = 0.36f),
        animationSpec = tween(durationMillis = 150),
        label = "selection_badge_fill"
    )
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(fillColor)
            .border(1.8.dp, PureWhite, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun GalleryBatchActionBar(
    isViewingRecycleBin: Boolean,
    recycleBinEnabled: Boolean,
    selectedCount: Int,
    onMoveToRecycleBin: () -> Unit,
    onRestoreSelected: () -> Unit,
    onRequestPermanentDeleteSelected: () -> Unit
) {
    val palette = LocalRetCamPalette.current
    val hasSelection = selectedCount > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.settingsHeader)
            .testTag("gallery_batch_action_bar"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalDivider(color = palette.settingsDivider, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isViewingRecycleBin) {
                Button(
                    onClick = onRestoreSelected,
                    enabled = hasSelection,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.settingsInk,
                        contentColor = palette.settingsHeader,
                        disabledContainerColor = palette.settingsBorder,
                        disabledContentColor = palette.settingsMutedInk
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("gallery_batch_restore_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestoreFromTrash,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.gallery_batch_restore, selectedCount),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onRequestPermanentDeleteSelected,
                    enabled = hasSelection,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ShutterRed,
                        contentColor = PureWhite,
                        disabledContainerColor = palette.settingsBorder,
                        disabledContentColor = palette.settingsMutedInk
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 48.dp)
                        .testTag("gallery_batch_delete_permanent_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.gallery_batch_delete_permanently, selectedCount),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                val useBin = recycleBinEnabled
                Button(
                    onClick = if (useBin) onMoveToRecycleBin else onRequestPermanentDeleteSelected,
                    enabled = hasSelection,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ShutterRed,
                        contentColor = PureWhite,
                        disabledContainerColor = palette.settingsBorder,
                        disabledContentColor = palette.settingsMutedInk
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(
                            if (useBin) "gallery_batch_move_to_bin_button"
                            else "gallery_batch_delete_permanent_button"
                        )
                ) {
                    Icon(
                        imageVector = if (useBin) Icons.Rounded.DeleteOutline else Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (useBin) R.string.gallery_batch_move_to_bin
                            else R.string.gallery_batch_delete_permanently,
                            selectedCount
                        ),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RecycleBinSection(
    deletedPrints: List<PrintEntity>,
    retentionDays: Int,
    isMultiSelectMode: Boolean,
    selectedPrintIds: Set<Long>,
    onToggleSelect: (PrintEntity) -> Unit,
    onLongClickSelect: (PrintEntity) -> Unit,
    onRestore: (PrintEntity) -> Unit,
    onRequestPermanentDelete: (PrintEntity) -> Unit,
    onRequestEmptyBin: () -> Unit,
    emptyStateModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    Column(modifier = modifier.fillMaxSize()) {
        // Compact retention subtitle + Empty Bin action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.recycle_bin_banner_dynamic, retentionDays),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = palette.settingsMutedInk,
                modifier = Modifier.weight(1f)
            )
            if (deletedPrints.isNotEmpty() && !isMultiSelectMode) {
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = onRequestEmptyBin,
                    modifier = Modifier.testTag("empty_recycle_bin_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_empty_bin),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ShutterRed,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (deletedPrints.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(emptyStateModifier)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(palette.settingsCard)
                        .border(1.dp, palette.settingsBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = palette.settingsMutedInk,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.recycle_bin_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.settingsInk
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.recycle_bin_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.settingsMutedInk,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 10.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("recycle_bin_list")
            ) {
                items(deletedPrints, key = { it.id }) { print ->
                    val isSelected = print.id in selectedPrintIds
                    RecycleBinPrintRow(
                        print = print,
                        retentionDays = retentionDays,
                        isMultiSelectMode = isMultiSelectMode,
                        isSelected = isSelected,
                        onToggleSelect = { onToggleSelect(print) },
                        onLongClickSelect = { onLongClickSelect(print) },
                        onRestore = { onRestore(print) },
                        onDeleteForever = { onRequestPermanentDelete(print) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecycleBinPrintRow(
    print: PrintEntity,
    retentionDays: Int,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onLongClickSelect: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRetCamPalette.current
    val daysLeft = PrintRepository.daysRemaining(print.deletedAt, retentionDays)
    val daysLabel = if (daysLeft == 1) "1 day left" else "$daysLeft days left"
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) palette.settingsAccent else palette.settingsBorder,
        animationSpec = tween(durationMillis = 150),
        label = "bin_row_border"
    )
    val containerColor = if (isSelected) {
        palette.settingsAccent.copy(alpha = if (palette.isDark) 0.14f else 0.08f)
    } else {
        palette.settingsCard
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = if (palette.isDark) 2.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = {
                    if (isMultiSelectMode) onToggleSelect()
                },
                onLongClick = {
                    if (isMultiSelectMode) onToggleSelect() else onLongClickSelect()
                }
            )
            .testTag("recycle_bin_item_${print.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isMultiSelectMode) {
                SelectionCheckBadge(isSelected = isSelected)
            }

            // Mini Polaroid print thumbnail
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(POLAROID_ASPECT_RATIO)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PolaroidPaper)
                    .border(0.75.dp, Color(0xFFDCD6CA), RoundedCornerShape(3.dp))
                    .padding(4.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(print.imagePath))
                        .crossfade(true)
                        .build(),
                    contentDescription = "Deleted print taken with ${print.filmPackName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(CameraBodyDark)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = print.filmPackName,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    color = palette.settingsInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatGalleryCaptionDate(print.createdAt),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = palette.settingsMutedInk,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = palette.settingsAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = daysLabel.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.settingsAccent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (!isMultiSelectMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRestore,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.settingsInk,
                                contentColor = palette.settingsHeader
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_print_button_${print.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestoreFromTrash,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_restore),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onDeleteForever,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ShutterRed
                            ),
                            border = BorderStroke(1.dp, ShutterRed.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("permanent_delete_button_${print.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_delete),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryPolaroidTile(
    print: PrintEntity,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRetCamPalette.current
    val aspectFormat = print.resolvedAspectFormat
    val isPhotoBooth = aspectFormat == AspectFormat.PHOTO_BOOTH_STRIP
    val captionText = remember(print.filmPackName, print.createdAt, isPhotoBooth) {
        val label = if (isPhotoBooth) "PHOTO BOOTH" else print.filmPackName.uppercase(Locale.US)
        "$label • ${formatGalleryCaptionDate(print.createdAt)}"
    }
    val tileScale by animateFloatAsState(
        targetValue = if (isSelected) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "gallery_tile_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) palette.settingsAccent else Color(0xFFDFDAD0),
        animationSpec = tween(durationMillis = 150),
        label = "gallery_tile_border"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isPhotoBooth) {
                    Modifier.aspectRatio(POLAROID_ASPECT_RATIO)
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                scaleX = tileScale
                scaleY = tileScale
            },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .then(
                    if (isPhotoBooth) {
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(aspectFormat.frameAspectRatio, matchHeightConstraintsFirst = true)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectFormat.frameAspectRatio)
                    }
                )
                .shadow(
                    elevation = if (palette.isDark) 10.dp else 7.dp,
                    shape = RoundedCornerShape(2.dp),
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.22f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.25f)
                )
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.linearGradient(listOf(PolaroidPaper, PolaroidPaperBottom)))
                .border(
                    width = if (isSelected) 2.5.dp else 0.75.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(2.dp)
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .testTag("gallery_print_card_${print.id}")
        ) {
            val margin = maxWidth * aspectFormat.sideMarginRatio
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = margin,
                        end = margin,
                        top = margin,
                        bottom = if (isPhotoBooth) 2.dp else margin * 0.55f
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectFormat.photoAspectRatio)
                        .background(CameraBodyDark)
                        .border(0.5.dp, Color(0xFFD0CBC0))
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(print.imagePath))
                            .crossfade(true)
                            .build(),
                        contentDescription = "Instant print taken with ${print.filmPackName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = if (isPhotoBooth) 2.dp else 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = captionText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = if (isPhotoBooth) 6.sp else 9.5.sp,
                        lineHeight = if (isPhotoBooth) 7.5.sp else 12.sp,
                        letterSpacing = if (isPhotoBooth) 0.2.sp else 0.45.sp,
                        color = HandwritingInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.settingsAccent.copy(alpha = 0.14f))
                )
            }

            if (isMultiSelectMode) {
                SelectionCheckBadge(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .testTag("gallery_select_badge_${print.id}")
                )
            }
        }
    }
}

@Composable
private fun EmptyGalleryState(
    onReturnToCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(148.dp)) {
            val cardW = size.width * 0.56f
            val cardH = cardW / POLAROID_ASPECT_RATIO
            val cx = size.width / 2f
            val cy = size.height / 2f

            rotate(-12f, pivot = Offset(cx, cy)) {
                val left = cx - cardW * 0.62f
                val top = cy - cardH * 0.48f
                drawRoundRect(
                    color = PolaroidPaperBottom.copy(alpha = 0.78f),
                    topLeft = Offset(left, top),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                val pad = cardW * 0.08f
                drawRect(
                    color = CameraSurfaceElevated,
                    topLeft = Offset(left + pad, top + pad),
                    size = Size(cardW - pad * 2f, cardW - pad * 2f)
                )
            }

            rotate(7f, pivot = Offset(cx, cy)) {
                val left = cx - cardW * 0.36f
                val top = cy - cardH * 0.5f
                drawRoundRect(
                    color = PolaroidPaper,
                    topLeft = Offset(left, top),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                val pad = cardW * 0.08f
                drawRect(
                    color = CameraDeckSurface,
                    topLeft = Offset(left + pad, top + pad),
                    size = Size(cardW - pad * 2f, cardW - pad * 2f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.gallery_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = palette.settingsInk
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.gallery_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.settingsMutedInk,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onReturnToCamera,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.settingsAccent,
                contentColor = PureWhite
            ),
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag("empty_gallery_camera_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.back_to_camera).uppercase(Locale.US),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun formatGalleryCaptionDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM", Locale.US)
    return sdf.format(Date(timestamp)).uppercase(Locale.US)
}
