package com.example.ui.gallery

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.PrintEntity
import com.example.data.local.PrintMediaExporter
import com.example.ui.components.ActionPopupState
import com.example.ui.components.FloatingActionPopupPill
import com.example.ui.components.LiquidGlassCircleButton
import com.example.ui.components.PolaroidPrintCard
import com.example.ui.components.PrintActionButtonsRow
import com.example.ui.components.retCamLiquidGlass
import com.example.ui.theme.DisplayHeaderFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShutterRed
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val MIN_ZOOM_SCALE = 1f
private const val DOUBLE_TAP_ZOOM_SCALE = 2.5f
private const val MAX_ZOOM_SCALE = 4f
private const val ZOOM_ACTIVE_THRESHOLD = 1.02f

@Composable
fun PrintDetailScreen(
    printId: Long,
    viewModel: GalleryViewModel,
    onBack: () -> Unit
) {
    val galleryState by viewModel.uiState.collectAsStateWithLifecycle()
    val prints = galleryState.prints
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val palette = LocalRetCamPalette.current

    var hasAlignedInitialPage by remember(printId) { mutableStateOf(false) }
    val initialIndex = remember(printId, prints) {
        prints.indexOfFirst { it.id == printId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { prints.size }
    )

    // Align pager once when Room emits the prints list for the opened printId
    LaunchedEffect(prints.size, printId) {
        if (!hasAlignedInitialPage && prints.isNotEmpty()) {
            val idx = prints.indexOfFirst { it.id == printId }
            if (idx >= 0) {
                pagerState.scrollToPage(idx)
            }
            hasAlignedInitialPage = true
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var printPendingDuplicateSave by remember { mutableStateOf<PrintEntity?>(null) }
    var actionPopup by remember { mutableStateOf<ActionPopupState?>(null) }

    fun exportPrintToGallery(target: PrintEntity) {
        coroutineScope.launch {
            val savedUri = PrintMediaExporter.saveCompositeToGallery(context, target)
            if (savedUri != null) {
                viewModel.markPrintExported(target.id)
                if (galleryState.actionPopupsEnabled) {
                    actionPopup = ActionPopupState.OpenInGallery(mediaUri = savedUri)
                }
            } else {
                actionPopup = ActionPopupState.Message(
                    text = "Unable to export print",
                    isError = true
                )
            }
        }
    }

    // Zoom coordination: disable HorizontalPager swiping while active page is zoomed > 1x
    var isCurrentPageZoomed by remember { mutableStateOf(false) }
    var currentZoomScale by remember { mutableFloatStateOf(MIN_ZOOM_SCALE) }
    var zoomResetTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(pagerState.currentPage) {
        isCurrentPageZoomed = false
        currentZoomScale = MIN_ZOOM_SCALE
    }

    val activePrint = prints.getOrNull(pagerState.currentPage)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.settingsBackground)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top 4-color rainbow stripe matching Gallery & Camera
            GalleryTopRainbowStripe()

            // 2. Clean geometric header bar with Liquid Glass Back button, GALLERY title, zoom pill, and counter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCircleButton(
                    onClick = onBack,
                    size = 44.dp,
                    shadowRadius = 8.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_button_desc),
                        tint = palette.settingsInk,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.gallery_title).uppercase(Locale.US),
                    fontFamily = DisplayHeaderFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    lineHeight = 24.sp,
                    letterSpacing = 1.2.sp,
                    color = palette.settingsInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clickable(onClick = onBack)
                        .padding(vertical = 8.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(
                        visible = isCurrentPageZoomed,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150))
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(role = Role.Button) { zoomResetTrigger++ }
                                .testTag("detail_zoom_reset_badge")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .retCamLiquidGlass(
                                        shape = CircleShape,
                                        tint = palette.settingsAccent.copy(alpha = 0.88f),
                                        isDark = false,
                                        accentRimColor = palette.settingsAccent,
                                        blurRadius = 10.dp,
                                        refractionHeight = 6.dp,
                                        refractionAmount = 12.dp,
                                        shadowRadius = 7.dp,
                                        shadowAlpha = 0.24f
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1fx", currentZoomScale),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (prints.isNotEmpty()) {
                        val counterTint = if (palette.isDark) {
                            Color(0xFF282A30).copy(alpha = 0.84f)
                        } else {
                            Color(0xFFFDFCFA).copy(alpha = 0.88f)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .retCamLiquidGlass(
                                    shape = CircleShape,
                                    tint = counterTint,
                                    isDark = palette.isDark,
                                    shadowRadius = 7.dp,
                                    shadowAlpha = if (palette.isDark) 0.34f else 0.12f
                                )
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                                .testTag("gallery_pager_counter")
                        ) {
                            Text(
                                text = "${(pagerState.currentPage + 1).coerceAtMost(prints.size)} / ${prints.size}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                color = palette.settingsInk,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (prints.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // HorizontalPager: swipe active at 1x zoom, locked while zoomed in > 1x for smooth panning
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !isCurrentPageZoomed,
                        beyondViewportPageCount = 1,
                        pageSpacing = 20.dp,
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        key = { index -> prints.getOrNull(index)?.id ?: index.toLong() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .testTag("gallery_detail_pager")
                    ) { page ->
                        val pagePrint = prints[page]
                        val isActivePage = pagerState.currentPage == page
                        ZoomablePolaroidPrintPage(
                            print = pagePrint,
                            isActivePage = isActivePage,
                            resetTrigger = zoomResetTrigger,
                            onZoomChanged = { zoomed, scale ->
                                if (isActivePage) {
                                    isCurrentPageZoomed = zoomed
                                    currentZoomScale = scale
                                }
                            }
                        )
                    }

                    // Action buttons below the card: Delete (red), Share, Save
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 400.dp)
                            .padding(horizontal = 24.dp)
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = when {
                                isCurrentPageZoomed -> stringResource(R.string.detail_pan_hint)
                                prints.size > 1 -> stringResource(R.string.detail_zoom_hint_multi)
                                else -> stringResource(R.string.detail_zoom_hint_single)
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.5.sp,
                            color = palette.settingsMutedInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        PrintActionButtonsRow(
                            onDelete = { if (activePrint != null) showDeleteConfirm = true },
                            onShare = {
                                val target = activePrint ?: return@PrintActionButtonsRow
                                val compositeFile = File(target.compositePath)
                                val shareFile = if (compositeFile.exists()) compositeFile else File(target.imagePath)
                                if (shareFile.exists()) {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        shareFile
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/jpeg"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share Polaroid Print")
                                    )
                                }
                            },
                            onSave = {
                                val target = activePrint ?: return@PrintActionButtonsRow
                                coroutineScope.launch {
                                    if (PrintMediaExporter.isAlreadySavedToGallery(context, target)) {
                                        printPendingDuplicateSave = target
                                    } else {
                                        exportPrintToGallery(target)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        FloatingActionPopupPill(
            popup = actionPopup,
            onDismiss = { actionPopup = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 94.dp, start = 20.dp, end = 20.dp)
        )
    }

    if (showDeleteConfirm && activePrint != null) {
        val targetPrint = activePrint
        val isLastPrint = prints.size <= 1
        val useRecycleBin = galleryState.recycleBinEnabled
        val retentionDays = galleryState.recycleBinRetentionDays
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = palette.settingsCard,
            titleContentColor = palette.settingsInk,
            textContentColor = palette.settingsMutedInk,
            title = {
                Text(
                    text = stringResource(
                        if (useRecycleBin) R.string.delete_confirm_title
                        else R.string.permanent_delete_confirm_title
                    )
                )
            },
            text = {
                Text(
                    text = if (useRecycleBin) {
                        stringResource(R.string.delete_confirm_message_dynamic, retentionDays)
                    } else {
                        stringResource(R.string.permanent_delete_confirm_message)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePrint(
                            print = targetPrint,
                            onDeleted = {
                                if (isLastPrint) {
                                    onBack()
                                } else if (galleryState.actionPopupsEnabled) {
                                    actionPopup = ActionPopupState.Message(
                                        if (useRecycleBin) "Moved to Recycle Bin ($retentionDays days)"
                                        else "Photo deleted"
                                    )
                                }
                            }
                        )
                    },
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(
                        text = stringResource(
                            if (useRecycleBin) R.string.delete_confirm_action
                            else R.string.action_delete_permanently
                        ),
                        color = ShutterRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = palette.settingsMutedInk
                    )
                }
            }
        )
    }

    printPendingDuplicateSave?.let { pendingPrint ->
        AlertDialog(
            onDismissRequest = { printPendingDuplicateSave = null },
            containerColor = palette.settingsCard,
            titleContentColor = palette.settingsInk,
            textContentColor = palette.settingsMutedInk,
            title = {
                Text(text = stringResource(R.string.duplicate_save_title))
            },
            text = {
                Text(text = stringResource(R.string.duplicate_save_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        printPendingDuplicateSave = null
                        exportPrintToGallery(pendingPrint)
                    },
                    modifier = Modifier.testTag("duplicate_save_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_save_again),
                        color = palette.settingsAccent
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { printPendingDuplicateSave = null },
                    modifier = Modifier.testTag("duplicate_save_cancel_button")
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = palette.settingsMutedInk
                    )
                }
            }
        )
    }
}

/**
 * Interactive zoomable Polaroid card page supporting:
 * - Pinch-to-zoom (1x to 4x) with focal centroid tracking
 * - Double-tap toggle zoom (1x <-> 2.5x) centered smoothly around the tapped point
 * - Bounded panning when zoomed in, while leaving single-finger horizontal swipes unconsumed at 1x
 *   so [HorizontalPager] swipes between prints with zero gesture conflict.
 */
@Composable
private fun ZoomablePolaroidPrintPage(
    print: PrintEntity,
    isActivePage: Boolean,
    resetTrigger: Int,
    onZoomChanged: (Boolean, Float) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val scaleAnim = remember(print.id) { Animatable(MIN_ZOOM_SCALE) }
    val offsetAnim = remember(print.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= 1.01f || viewportSize.width <= 0 || viewportSize.height <= 0) {
            return Offset.Zero
        }
        val maxX = ((targetScale - 1f) * viewportSize.width / 2f).coerceAtLeast(0f)
        val maxY = ((targetScale - 1f) * viewportSize.height / 2f).coerceAtLeast(0f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    // Reset zoom immediately when swiping away from this page
    LaunchedEffect(isActivePage) {
        if (!isActivePage && (scaleAnim.value > MIN_ZOOM_SCALE || offsetAnim.value != Offset.Zero)) {
            scaleAnim.snapTo(MIN_ZOOM_SCALE)
            offsetAnim.snapTo(Offset.Zero)
        }
    }

    // Smoothly reset zoom when user taps the header zoom badge
    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0 && isActivePage && scaleAnim.value > MIN_ZOOM_SCALE) {
            launch {
                scaleAnim.animateTo(
                    targetValue = MIN_ZOOM_SCALE,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                offsetAnim.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            onZoomChanged(false, MIN_ZOOM_SCALE)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
            .pointerInput(print.id) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        val isZoomed = scaleAnim.value > 1.05f
                        if (isZoomed) {
                            onZoomChanged(false, MIN_ZOOM_SCALE)
                            coroutineScope.launch {
                                launch {
                                    scaleAnim.animateTo(
                                        targetValue = MIN_ZOOM_SCALE,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                                launch {
                                    offsetAnim.animateTo(
                                        targetValue = Offset.Zero,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        } else {
                            val center = Offset(
                                x = viewportSize.width / 2f,
                                y = viewportSize.height / 2f
                            )
                            val desiredOffset = Offset(
                                x = (center.x - tapOffset.x) * (DOUBLE_TAP_ZOOM_SCALE - 1f),
                                y = (center.y - tapOffset.y) * (DOUBLE_TAP_ZOOM_SCALE - 1f)
                            )
                            val clamped = clampOffset(desiredOffset, DOUBLE_TAP_ZOOM_SCALE)
                            onZoomChanged(true, DOUBLE_TAP_ZOOM_SCALE)
                            coroutineScope.launch {
                                launch {
                                    scaleAnim.animateTo(
                                        targetValue = DOUBLE_TAP_ZOOM_SCALE,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                                launch {
                                    offsetAnim.animateTo(
                                        targetValue = clamped,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        }
                    }
                )
            }
            .pointerInput(print.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var didPinch = false
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val currentScale = scaleAnim.value

                        if (pressedCount >= 2) {
                            didPinch = true
                            val newScale = (currentScale * zoomChange).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
                            val scaleRatio = if (currentScale > 0f) newScale / currentScale else 1f
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val center = Offset(
                                x = viewportSize.width / 2f,
                                y = viewportSize.height / 2f
                            )
                            val focalShift = if (centroid != Offset.Unspecified) {
                                (center - centroid) * (scaleRatio - 1f)
                            } else {
                                Offset.Zero
                            }
                            val nextOffset = clampOffset(
                                raw = offsetAnim.value * scaleRatio + panChange + focalShift,
                                targetScale = newScale
                            )
                            coroutineScope.launch {
                                scaleAnim.snapTo(newScale)
                                offsetAnim.snapTo(nextOffset)
                            }
                            onZoomChanged(newScale > ZOOM_ACTIVE_THRESHOLD, newScale)
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        } else if (currentScale > ZOOM_ACTIVE_THRESHOLD) {
                            // Single-finger panning while zoomed in
                            val nextOffset = clampOffset(
                                raw = offsetAnim.value + panChange,
                                targetScale = currentScale
                            )
                            coroutineScope.launch {
                                offsetAnim.snapTo(nextOffset)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                        // At 1x zoom with 1 finger, leave drag unconsumed so HorizontalPager swipes cleanly
                    } while (event.changes.any { it.pressed })

                    if (didPinch && scaleAnim.value < 1.05f) {
                        onZoomChanged(false, MIN_ZOOM_SCALE)
                        coroutineScope.launch {
                            launch {
                                scaleAnim.animateTo(
                                    targetValue = MIN_ZOOM_SCALE,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                            launch {
                                offsetAnim.animateTo(
                                    targetValue = Offset.Zero,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    }
                }
            }
            .testTag("zoomable_print_viewport_${print.id}"),
        contentAlignment = Alignment.Center
    ) {
        val format = print.resolvedAspectFormat
        val maxCardW = minOf(maxWidth * 0.96f, 380.dp)
        val heightBoundW = maxHeight * format.frameAspectRatio
        val fittedW = minOf(maxCardW, heightBoundW)

        PolaroidPrintCard(
            imagePath = print.imagePath,
            filmPackName = print.filmPackName,
            createdAt = print.createdAt,
            developmentProgress = 1f,
            aspectFormat = format,
            modifier = Modifier
                .width(fittedW)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y
                }
        )
    }
}
