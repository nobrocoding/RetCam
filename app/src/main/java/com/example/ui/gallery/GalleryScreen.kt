package com.example.ui.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.ui.theme.CameraBezel
import com.example.ui.theme.CameraBodyCream
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.CameraCreamBorder
import com.example.ui.theme.CameraDeckSurface
import com.example.ui.theme.CameraSurfaceElevated
import com.example.ui.theme.EtchedLabel
import com.example.ui.theme.HandwritingInk
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LedAmber
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PaperMutedInk
import com.example.ui.theme.PolaroidPaper
import com.example.ui.theme.PolaroidPaperBottom
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShutterRed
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
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 104.dp.toPx() }
    val pullOffset = remember { Animatable(0f) }
    var isDismissed by remember { mutableStateOf(false) }
    var crossedThresholdHaptic by remember { mutableStateOf(false) }
    val latestOnBack by rememberUpdatedState(onBack)

    var printPendingPermanentDelete by remember { mutableStateOf<PrintEntity?>(null) }
    var showEmptyBinConfirm by remember { mutableStateOf(false) }

    // System Back inside Recycle Bin returns to Prints first
    BackHandler(enabled = uiState.isViewingRecycleBin) {
        viewModel.setViewingRecycleBin(false)
    }

    fun settlePullDown(velocityY: Float = 0f) {
        if (isDismissed) return
        val shouldDismiss = pullOffset.value >= dismissThresholdPx ||
            (velocityY > 850f && pullOffset.value >= dismissThresholdPx * 0.4f)
        if (shouldDismiss) {
            isDismissed = true
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            coroutineScope.launch {
                pullOffset.animateTo(
                    targetValue = (pullOffset.value + 160f).coerceAtLeast(dismissThresholdPx * 2.2f),
                    animationSpec = tween(durationMillis = 150)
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

    // Direct vertical drag modifier for header & empty states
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

    val pullProgress = (pullOffset.value / (dismissThresholdPx * 2.6f)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background.copy(alpha = (1f - pullProgress * 0.42f).coerceIn(0.45f, 1f)))
            .testTag("gallery_root_container")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(pullDownNestedScroll)
                .graphicsLayer {
                    translationY = pullOffset.value
                    val scale = 1f - pullProgress * 0.045f
                    scaleX = scale
                    scaleY = scale
                }
                .background(colorScheme.background)
        ) {
            // Unified tactile rounded header ("Back to camera" + count + compact Recycle Bin pill)
            Surface(
                color = palette.headerSurface,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(directPullDownModifier)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp)
                        .padding(top = 10.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onBack)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("gallery_back_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_to_camera),
                                tint = palette.headerText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.back_to_camera),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 18.sp,
                                color = palette.headerText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            Text(
                                text = if (uiState.isViewingRecycleBin) {
                                    "${uiState.deletedPrints.size} IN BIN"
                                } else {
                                    "${uiState.prints.size} PRINTS"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                letterSpacing = 0.6.sp,
                                color = palette.headerMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(
                                    end = if (uiState.recycleBinEnabled) 0.dp else 8.dp
                                )
                            )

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

                    // Subtle pull-down tactile grip pill
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(34.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(palette.headerGrip)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                if (uiState.isViewingRecycleBin) {
                    RecycleBinSection(
                        deletedPrints = uiState.deletedPrints,
                        onRestore = viewModel::restorePrint,
                        onRequestPermanentDelete = { printPendingPermanentDelete = it },
                        onRequestEmptyBin = { showEmptyBinConfirm = true },
                        emptyStateModifier = directPullDownModifier
                    )
                } else {
                    if (uiState.availablePackFilters.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = uiState.selectedPackFilter == null,
                                    onClick = { viewModel.selectPackFilter(null) },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.gallery_all_packs),
                                            style = MaterialTheme.typography.labelMedium,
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
                            items(uiState.availablePackFilters) { packName ->
                                FilterChip(
                                    selected = uiState.selectedPackFilter == packName,
                                    onClick = { viewModel.selectPackFilter(packName) },
                                    label = {
                                        Text(
                                            text = packName,
                                            style = MaterialTheme.typography.labelMedium,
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
                    }

                    if (uiState.prints.isEmpty()) {
                        EmptyGalleryState(
                            onReturnToCamera = onBack,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(directPullDownModifier)
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 156.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 14.dp,
                                bottom = 28.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("gallery_prints_grid")
                        ) {
                            items(uiState.prints, key = { it.id }) { print ->
                                GalleryPolaroidTile(
                                    print = print,
                                    onClick = { onOpenPrint(print.id) }
                                )
                            }
                        }
                    }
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
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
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
                    Text(text = stringResource(R.string.cancel), color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showEmptyBinConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyBinConfirm = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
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
                    Text(text = stringResource(R.string.cancel), color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun RecycleBinPillButton(
    isViewingRecycleBin: Boolean,
    deletedPrintsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "recycle_pill_scale"
    )
    val shadowElevation by animateDpAsState(
        targetValue = when {
            isViewingRecycleBin || isPressed -> 0.dp
            else -> 2.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "recycle_pill_shadow"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isViewingRecycleBin) colorScheme.onSurface else palette.cameraButtonTop,
        animationSpec = tween(durationMillis = 180),
        label = "recycle_pill_container"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isViewingRecycleBin) colorScheme.onSurface else palette.cameraButtonBorder,
        animationSpec = tween(durationMillis = 180),
        label = "recycle_pill_border"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isViewingRecycleBin -> palette.accentAmber
            deletedPrintsCount > 0 -> ShutterRed
            else -> palette.headerText.copy(alpha = 0.72f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "recycle_pill_icon"
    )
    val textColor by animateColorAsState(
        targetValue = if (isViewingRecycleBin) colorScheme.surface else palette.headerText,
        animationSpec = tween(durationMillis = 180),
        label = "recycle_pill_text"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("gallery_tab_recycle_bin"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(shadowElevation, CircleShape)
                .clip(CircleShape)
                .background(containerColor)
                .border(1.dp, borderColor, CircleShape)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(
                    if (isViewingRecycleBin) R.string.recycle_bin_exit_desc
                    else R.string.recycle_bin_pill_desc
                ),
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = deletedPrintsCount.toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun RecycleBinSection(
    deletedPrints: List<PrintEntity>,
    onRestore: (PrintEntity) -> Unit,
    onRequestPermanentDelete: (PrintEntity) -> Unit,
    onRequestEmptyBin: () -> Unit,
    emptyStateModifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        // Compact 10-day retention subtitle + Empty Bin action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.recycle_bin_banner),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (deletedPrints.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = onRequestEmptyBin,
                    modifier = Modifier.testTag("empty_recycle_bin_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_empty_bin),
                        style = MaterialTheme.typography.labelMedium,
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
                        .background(colorScheme.surface)
                        .border(1.dp, colorScheme.outline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.recycle_bin_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.recycle_bin_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("recycle_bin_list")
            ) {
                items(deletedPrints, key = { it.id }) { print ->
                    RecycleBinPrintRow(
                        print = print,
                        onRestore = { onRestore(print) },
                        onDeleteForever = { onRequestPermanentDelete(print) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecycleBinPrintRow(
    print: PrintEntity,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val daysLeft = PrintRepository.daysRemaining(print.deletedAt)
    val daysLabel = if (daysLeft == 1) "1 day left" else "$daysLeft days left"

    Surface(
        color = colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp))
            .testTag("recycle_bin_item_${print.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mini Polaroid print thumbnail
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(POLAROID_ASPECT_RATIO)
                    .clip(RoundedCornerShape(4.dp))
                    .background(PolaroidPaper)
                    .border(0.75.dp, Color(0xFFDCD6CA), RoundedCornerShape(4.dp))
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
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatTileDate(print.createdAt),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = palette.accentAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = daysLabel.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentAmber,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRestore,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.onSurface,
                            contentColor = colorScheme.surface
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
                            style = MaterialTheme.typography.labelMedium,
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, ShutterRed.copy(alpha = 0.65f)),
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
                            style = MaterialTheme.typography.labelMedium,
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

@Composable
private fun GalleryPolaroidTile(
    print: PrintEntity,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val aspectFormat = print.resolvedAspectFormat
    val isPhotoBooth = aspectFormat == AspectFormat.PHOTO_BOOTH_STRIP

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isPhotoBooth) {
                    Modifier.aspectRatio(POLAROID_ASPECT_RATIO)
                } else {
                    Modifier
                }
            ),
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
                .shadow(10.dp, RoundedCornerShape(4.dp))
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.linearGradient(listOf(PolaroidPaper, PolaroidPaperBottom)))
                .border(1.dp, Color(0xFFDCD6CA), RoundedCornerShape(4.dp))
                .clickable(onClick = onClick)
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
                        bottom = if (isPhotoBooth) 2.dp else margin * 0.65f
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectFormat.photoAspectRatio)
                        .background(CameraBodyDark)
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
                    contentAlignment = if (isPhotoBooth) Alignment.Center else Alignment.CenterStart
                ) {
                    Column(
                        horizontalAlignment = if (isPhotoBooth) Alignment.CenterHorizontally else Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isPhotoBooth) "PHOTO BOOTH" else print.filmPackName.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isPhotoBooth) 6.sp else 8.sp,
                            lineHeight = if (isPhotoBooth) 7.sp else 10.sp,
                            letterSpacing = if (isPhotoBooth) 0.3.sp else 0.6.sp,
                            color = PaperMutedInk,
                            textAlign = if (isPhotoBooth) TextAlign.Center else TextAlign.Start,
                            maxLines = if (isPhotoBooth) 1 else 2,
                            softWrap = !isPhotoBooth,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatTileDate(print.createdAt),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = if (isPhotoBooth) 5.5.sp else 7.5.sp,
                            lineHeight = if (isPhotoBooth) 6.5.sp else 9.sp,
                            color = PaperMutedInk.copy(alpha = 0.78f),
                            textAlign = if (isPhotoBooth) TextAlign.Center else TextAlign.Start,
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
private fun EmptyGalleryState(
    onReturnToCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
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
            color = colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.gallery_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onReturnToCamera,
            colors = ButtonDefaults.buttonColors(
                containerColor = ShutterRed,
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
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun formatTileDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.US)
    return sdf.format(Date(timestamp)).uppercase(Locale.US)
}
