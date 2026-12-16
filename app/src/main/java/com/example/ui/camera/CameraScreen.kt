package com.example.ui.camera

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.audio.RetCamSoundEngine
import com.example.data.local.PrintEntity
import com.example.data.local.PrintMediaExporter
import com.example.data.model.AspectFormat
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.FilmPack
import com.example.data.model.FlashMode
import com.example.data.model.HistogramData
import com.example.data.model.HistogramMode
import com.example.data.model.LevelOrientation
import com.example.data.model.ProAutomationState
import com.example.data.model.ProCaptureFormat
import com.example.data.model.ProSettings
import com.example.graphics.CameraGLView
import com.example.graphics.CubeLutParser
import com.example.sensor.ShakeDetector
import com.example.sensor.SpiritLevelSensor
import com.example.ui.components.CameraSettingsDialog
import com.example.ui.components.FilmCartridgeSwapOverlay
import com.example.ui.components.FilmPackSheet
import com.example.ui.components.FilmSamplePreviewCache
import com.example.ui.components.FloatingActionPopupPill
import com.example.ui.components.GraduatedHardwareScaleDial
import com.example.ui.components.MinimalistSpiritLevelIndicator
import com.example.ui.components.PackReloadDialog
import com.example.ui.components.PolaroidPrintCard
import com.example.ui.components.PrintActionButtonsRow
import com.example.ui.components.ProCoreControlStrip
import com.example.ui.components.ProCoreSeamDial
import com.example.ui.components.ProToolsBottomSheet
import com.example.ui.components.ProViewfinderOverlays
import com.example.ui.components.SevenSegmentLedCounter
import com.example.ui.components.ViewfinderRuleOfThirdsGrid
import com.example.ui.components.retCamLiquidGlass
import com.example.ui.theme.CameraBezel
import com.example.ui.theme.CameraBodyCream
import com.example.ui.theme.CameraBodyCreamLower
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
import com.example.ui.theme.PolaroidSlotBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RetCamWarmAmber
import com.example.ui.theme.ShutterRed
import com.example.ui.theme.ShutterRedPressed
import com.example.ui.theme.StripeGreen
import com.example.ui.theme.StripePurple
import com.example.ui.theme.StripeRed
import com.example.ui.theme.StripeYellow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    isGalleryOpen: Boolean = false,
    onOpenGallery: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalRetCamPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // Zero-permission SAF document picker for importing Adobe .cube 3D LUTs in Pro Mode
    val cubeLutPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val imported = CubeLutParser.importLutFromUri(context, uri)
                if (imported != null) {
                    viewModel.setCustomLut(imported.first, imported.second.absolutePath)
                } else {
                    viewModel.showStatusMessage("Invalid .cube 3D LUT file", isError = true)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val cameraController = remember(context) { CameraController(context) }
    val soundEngine = remember(context) { RetCamSoundEngine(context) }
    var glViewRef by remember { mutableStateOf<CameraGLView?>(null) }
    var resumeCounter by remember { mutableIntStateOf(0) }
    val isReviewVisible = uiState.ejectedPrint != null

    // Smooth 3D horizontal camera flip + blurred frozen-frame crossfade state
    val flipRotationY = remember { Animatable(0f) }
    val flipOverlayAlpha = remember { Animatable(0f) }
    var flipSnapshotBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isFlippingCamera by remember { mutableStateOf(false) }

    val triggerCameraFlip: (HapticFeedbackType) -> Unit = remember(
        viewModel,
        soundEngine,
        haptics,
        coroutineScope
    ) {
        { hapticType ->
            val currentUi = viewModel.uiState.value
            if (!isFlippingCamera &&
                hasCameraPermission &&
                !currentUi.isCapturing &&
                currentUi.photoBoothSequence == null
            ) {
                isFlippingCamera = true
                haptics.performHapticFeedback(hapticType)
                soundEngine.playSwitchClick(pitch = 1.08f)

                val firstFrameReady = CompletableDeferred<Unit>()
                val snapshotReady = CompletableDeferred<Bitmap?>()
                val activeGlView = glViewRef
                if (activeGlView != null) {
                    activeGlView.captureSnapshotAsync { bmp ->
                        snapshotReady.complete(bmp)
                    }
                } else {
                    snapshotReady.complete(null)
                }

                coroutineScope.launch {
                    try {
                        val capturedSnapshot = withTimeoutOrNull(90L) { snapshotReady.await() }
                        flipSnapshotBitmap = capturedSnapshot

                        // Arm first-frame callback before unbinding/rebinding so the blurred overlay
                        // stays locked in place until the newly flipped lens paints its first live frame
                        glViewRef?.setOnNextStreamFirstFrameListener {
                            firstFrameReady.complete(Unit)
                        }

                        // Cover the viewfinder with the soft blurred frozen frame immediately (zero black flash)
                        flipOverlayAlpha.snapTo(1f)
                        flipRotationY.snapTo(0f)

                        // Rebind CameraX in parallel while the 300ms 3D horizontal flip plays
                        viewModel.toggleLensFacing()

                        flipRotationY.animateTo(
                            targetValue = 180f,
                            animationSpec = tween(
                                durationMillis = 300,
                                easing = FastOutSlowInEasing
                            )
                        )
                        flipRotationY.snapTo(0f)

                        // Hold the blurred crossfade overlay until the new camera stream renders its first frame
                        withTimeoutOrNull(1100L) { firstFrameReady.await() }

                        // Smoothly crossfade from the soft blurred snapshot into the live camera stream
                        flipOverlayAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = 180,
                                easing = FastOutSlowInEasing
                            )
                        )
                    } finally {
                        glViewRef?.setOnNextStreamFirstFrameListener(null)
                        flipRotationY.snapTo(0f)
                        flipOverlayAlpha.snapTo(0f)
                        flipSnapshotBitmap = null
                        isFlippingCamera = false
                    }
                }
            }
        }
    }

    DisposableEffect(cameraController, soundEngine) {
        onDispose {
            glViewRef?.setOnNextStreamFirstFrameListener(null)
            flipSnapshotBitmap = null
            cameraController.shutdown()
            soundEngine.release()
        }
    }

    // Front-camera screen flash: temporarily boost window brightness to max (1.0f) and restore cleanly
    DisposableEffect(uiState.frontScreenFlashActive, context) {
        val window = context.findActivity()?.window
        if (uiState.frontScreenFlashActive && window != null) {
            val previousBrightness = window.attributes.screenBrightness
            val attrs = window.attributes
            attrs.screenBrightness = 1.0f
            window.attributes = attrs
            onDispose {
                val restoreAttrs = window.attributes
                restoreAttrs.screenBrightness = previousBrightness
                window.attributes = restoreAttrs
            }
        } else {
            onDispose { }
        }
    }

    DisposableEffect(lifecycleOwner, glViewRef) {
        var wasPaused = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glViewRef?.safeOnResume()
                    if (wasPaused) {
                        wasPaused = false
                        resumeCounter += 1
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    wasPaused = true
                    glViewRef?.safeOnPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val histogramActive = uiState.proModeEnabled && uiState.proSettings.histogramMode != HistogramMode.OFF

    // Bind CameraX ONLY when permission, lens facing, GL surface, or review/lifecycle changes.
    // Toggling Pro Mode ON/OFF or changing any Pro control NEVER unbinds or breaks ImageCapture.
    LaunchedEffect(
        hasCameraPermission,
        glViewRef,
        uiState.lensFacing,
        isReviewVisible,
        resumeCounter
    ) {
        val glView = glViewRef ?: return@LaunchedEffect
        if (hasCameraPermission && !isReviewVisible) {
            glView.safeOnResume()
            cameraController.bind(
                lifecycleOwner = lifecycleOwner,
                surfaceProvider = glView.surfaceProvider,
                lensFacing = uiState.lensFacing,
                flashMode = uiState.flashMode,
                enableHistogram = histogramActive,
                onHistogramUpdate = { data -> viewModel.onHistogramUpdate(data) },
                onCapabilitiesReady = { caps -> viewModel.onCapabilitiesReady(caps) },
                onZoomRangeChanged = { minZ, maxZ -> viewModel.onZoomRangeChanged(minZ, maxZ) },
                onLensResolved = { resolved -> viewModel.onLensResolved(resolved) },
                onBound = {
                    cameraController.setZoomRatio(uiState.zoomRatio)
                    cameraController.setHistogramEnabled(histogramActive)
                    glView.setFilmPack(uiState.selectedFilmPack)
                    glView.setProState(uiState.proModeEnabled, uiState.proSettings, uiState.isMfDragging)
                    cameraController.applyProSettings(uiState.proModeEnabled, uiState.proSettings)
                },
                onError = { message -> viewModel.showStatusMessage(message) }
            )
        }
    }

    LaunchedEffect(histogramActive) {
        cameraController.setHistogramEnabled(histogramActive)
    }
    LaunchedEffect(uiState.selectedFilmPack, glViewRef) {
        glViewRef?.setFilmPack(uiState.selectedFilmPack)
    }
    LaunchedEffect(uiState.proModeEnabled, uiState.proSettings, uiState.isMfDragging, glViewRef) {
        glViewRef?.setProState(uiState.proModeEnabled, uiState.proSettings, uiState.isMfDragging)
    }
    LaunchedEffect(uiState.proModeEnabled, uiState.proSettings, uiState.proCapabilities) {
        cameraController.applyProSettings(uiState.proModeEnabled, uiState.proSettings)
    }
    LaunchedEffect(uiState.flashMode) {
        cameraController.updateFlashMode(uiState.flashMode)
    }
    LaunchedEffect(uiState.zoomRatio) {
        cameraController.setZoomRatio(uiState.zoomRatio)
    }
    LaunchedEffect(uiState.isSoundMuted) {
        soundEngine.isMuted = uiState.isSoundMuted
    }
    // Pre-warm Film Packs sample thumbnails & active film shader grading off main thread
    LaunchedEffect(uiState.selectedFilmPack.id) {
        delay(650L)
        FilmSamplePreviewCache.warmUp(context, uiState.selectedFilmPack)
    }

    // Hardware Electronic Spirit Level (pitch & roll) active across both Normal & Pro Mode when enabled
    val spiritLevelActive = uiState.showSpiritLevel && !isReviewVisible
    DisposableEffect(spiritLevelActive, context) {
        if (!spiritLevelActive) {
            onDispose { }
        } else {
            val sensor = SpiritLevelSensor(context) { orientation ->
                viewModel.onLevelOrientationChanged(orientation)
            }
            sensor.start()
            onDispose {
                sensor.stop()
            }
        }
    }

    // Real SensorManager TYPE_ACCELEROMETER shake detection while developing
    val isDevelopingPrint = uiState.ejectedPrint != null &&
        (uiState.ejectedPrint?.developmentProgress ?: 1f) < 1f

    DisposableEffect(isDevelopingPrint, context) {
        if (!isDevelopingPrint) {
            onDispose { }
        } else {
            val detector = ShakeDetector(context) { intensity ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.onPhoneShaken(intensity)
            }
            detector.start()
            onDispose {
                detector.stop()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.cameraBody)
    ) {
        val headerSwipeThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
        val verticalSwipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
        var lastPackSwipeDirection by remember { mutableIntStateOf(1) }
        val latestCyclePack by rememberUpdatedState { delta: Int ->
            lastPackSwipeDirection = delta
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.cycleFilmPack(delta)
        }
        val canHandleHomeVerticalSwipe = !isGalleryOpen &&
            !isReviewVisible &&
            !uiState.isCapturing &&
            uiState.photoBoothSequence == null &&
            !uiState.showSettingsDialog &&
            !uiState.showFilmPackSheet &&
            !uiState.showProToolsSheet &&
            !uiState.showReloadDialog &&
            !isFlippingCamera
        val latestCanHandleVerticalSwipe by rememberUpdatedState(canHandleHomeVerticalSwipe)
        val latestOnSwipeUpOpenGallery by rememberUpdatedState {
            if (latestCanHandleVerticalSwipe) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick(pitch = 1.04f)
                onOpenGallery()
            }
        }
        val latestOnSwipeDownOpenFilmPacks by rememberUpdatedState {
            if (latestCanHandleVerticalSwipe) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick(pitch = 0.98f)
                viewModel.openFilmPackSheet()
            }
        }

        // Hoisted vertical swipe state: always reset on initial composition, on return from
        // Gallery/Film Packs, and in both onDragEnd and onDragCancel so repeated swipes never stall.
        var totalDragY by remember { mutableFloatStateOf(0f) }
        var hasTriggered by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            totalDragY = 0f
            hasTriggered = false
        }
        LaunchedEffect(isGalleryOpen, uiState.showFilmPackSheet) {
            if (!isGalleryOpen && !uiState.showFilmPackSheet) {
                totalDragY = 0f
                hasTriggered = false
            }
        }

        // 3-Zone Tactile Analog Camera Body:
        // 0. Full-width thin 4-color horizontal rainbow stripe across top edge
        // 1. Cream/Graphite top header bar (RETCAM + PRO switch, optional RAW+JPG/C1/C2 + Live Histogram, Settings gear)
        // 2. Matte dark charcoal (#1E1E20) middle bay (active film name or Pro HUD + rounded viewfinder + Pro Core Strip)
        // 3. Cream/Graphite bottom camera body (molded seam lines, Gallery + 8 SHOTS counter, 4 labeled buttons + concentric red shutter, engraved footer)
        // Home Screen Vertical Swipes: Swipe Up -> Gallery, Swipe Down -> Film Packs sheet
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            totalDragY = 0f
                            hasTriggered = false
                        },
                        onDragEnd = {
                            totalDragY = 0f
                            hasTriggered = false
                        },
                        onDragCancel = {
                            totalDragY = 0f
                            hasTriggered = false
                        },
                        onVerticalDrag = { _, dragAmount ->
                            if (!hasTriggered && latestCanHandleVerticalSwipe) {
                                totalDragY += dragAmount
                                if (totalDragY <= -verticalSwipeThresholdPx) {
                                    hasTriggered = true
                                    latestOnSwipeUpOpenGallery()
                                } else if (totalDragY > 80f) {
                                    hasTriggered = true
                                    latestOnSwipeDownOpenFilmPacks()
                                }
                            }
                        }
                    )
                }
        ) {
            val screenMaxWidth = maxWidth
            val screenMaxHeight = maxHeight
            val isVeryNarrow = screenMaxWidth < 340.dp
            val isNarrowWidth = screenMaxWidth < 370.dp
            val isCompactHeight = screenMaxHeight < 700.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Zone 0: Full-width thin 4-color horizontal rainbow stripe (purple, green, yellow, red)
                TopHorizontalRainbowStripe()

                // Zone 1: Warm Off-White/Cream (#F8F7F4 Light / #1C1D20 Dark) Top Housing
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.headerSurface)
                ) {
                    val headerHPad = if (isNarrowWidth) 14.dp else 18.dp
                    val headerTopPad = if (isCompactHeight) 8.dp else 12.dp
                    val headerBottomPad = if (isCompactHeight) 6.dp else 10.dp
                    val wordmarkMaxW = when {
                        isVeryNarrow -> 108.dp
                        isNarrowWidth -> 124.dp
                        else -> 138.dp
                    }
                    val wordmarkHeight = when {
                        isVeryNarrow -> 16.dp
                        isNarrowWidth -> 18.dp
                        else -> 20.dp
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = headerHPad,
                                end = headerHPad,
                                top = headerTopPad,
                                bottom = headerBottomPad
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: Bold RETCAM wordmark + inline PRO Liquid Glass pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isNarrowWidth) 8.dp else 10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_retcam_wordmark),
                                contentDescription = stringResource(R.string.brand_header),
                                contentScale = ContentScale.Fit,
                                colorFilter = ColorFilter.tint(palette.cameraBodyText),
                                modifier = Modifier
                                    .widthIn(max = wordmarkMaxW)
                                    .height(wordmarkHeight)
                                    .testTag("brand_header_wordmark")
                            )
                            ProModeHeaderTogglePill(
                                enabled = uiState.proModeEnabled,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(
                                        pitch = if (uiState.proModeEnabled) 0.94f else 1.08f
                                    )
                                    viewModel.toggleProMode()
                                }
                            )
                        }

                        // Right: Frosted Liquid Glass circular Settings gear button
                        val settingsDesc = stringResource(R.string.settings_button_desc)
                        val settingsInteraction = remember { MutableInteractionSource() }
                        val settingsPressed by settingsInteraction.collectIsPressedAsState()
                        val settingsScale by animateFloatAsState(
                            targetValue = if (settingsPressed) 0.91f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessHigh
                            ),
                            label = "settings_btn_scale"
                        )
                        val settingsGlassTint = if (palette.isDark) {
                            Color(0xFF2B2D34).copy(alpha = 0.56f)
                        } else {
                            Color.White.copy(alpha = 0.44f)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(if (isNarrowWidth) 42.dp else 46.dp)
                                .graphicsLayer {
                                    scaleX = settingsScale
                                    scaleY = settingsScale
                                }
                                .retCamLiquidGlass(
                                    shape = CircleShape,
                                    tint = settingsGlassTint,
                                    isDark = palette.isDark,
                                    shadowRadius = if (settingsPressed) 3.dp else 8.dp,
                                    shadowAlpha = if (palette.isDark) 0.36f else 0.14f,
                                    highlightAlpha = 0.72f
                                )
                                .clickable(
                                    interactionSource = settingsInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick()
                                    viewModel.openSettingsDialog()
                                }
                                .testTag("camera_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = settingsDesc,
                                tint = palette.cameraBodyText.copy(alpha = 0.92f),
                                modifier = Modifier.size(if (isVeryNarrow) 20.dp else 22.dp)
                            )
                        }
                    }
                }

                // Zone 2 + Zone 3 + Seam-Straddling Scroller Dial inside a shared Layout so the
                // dial cleanly straddles the horizontal seam (50% dark bay, 50% camera deck) with
                // elevated zIndex and unclipped drag/tap hit-testing across both halves.
                val targetPhotoAspect = if (uiState.selectedFilmPack.isPhotoBooth) {
                    AspectFormat.WIDE_4_3.photoAspectRatio
                } else {
                    uiState.aspectFormat.photoAspectRatio
                }
                val animatedAspectRatio by animateFloatAsState(
                    targetValue = targetPhotoAspect,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "viewfinder_aspect_ratio"
                )

                val showNormalFlankingRow = hasCameraPermission &&
                    !uiState.proModeEnabled &&
                    uiState.photoBoothSequence == null &&
                    uiState.filmSwapAnimation == null
                val showSeamDial = showNormalFlankingRow || uiState.proModeEnabled
                val seamDialWidth = when {
                    isVeryNarrow -> 148.dp
                    isNarrowWidth -> 160.dp
                    else -> 182.dp
                }

                val reservedControlsHeight = if (uiState.proModeEnabled) 340.dp else 296.dp
                val maxViewfinderHeight = (screenMaxHeight - reservedControlsHeight).coerceAtLeast(220.dp)
                val vfHorizontalPad = if (isNarrowWidth) 12.dp else 14.dp
                val maxAllowedWidth = minOf(screenMaxWidth - vfHorizontalPad * 2, 420.dp)
                val targetVfWidth = minOf(maxAllowedWidth, maxViewfinderHeight * animatedAspectRatio)
                val targetVfHeight = targetVfWidth / animatedAspectRatio

                val deckHPad = if (isVeryNarrow) 12.dp else if (isNarrowWidth) 14.dp else 18.dp
                val deckTopPad = if (showSeamDial) {
                    if (isCompactHeight) 24.dp else 28.dp
                } else {
                    if (isCompactHeight) 10.dp else 14.dp
                }
                val deckBottomPad = if (isCompactHeight) 10.dp else 14.dp
                val circleGlassSize = when {
                    isVeryNarrow -> 42.dp
                    isNarrowWidth -> 44.dp
                    else -> 46.dp
                }
                val widePillWidth = when {
                    isVeryNarrow -> 86.dp
                    isNarrowWidth -> 96.dp
                    else -> 104.dp
                }
                val widePillHeight = when {
                    isVeryNarrow -> 40.dp
                    else -> 44.dp
                }
                val shutterButtonSize = when {
                    isVeryNarrow -> 74.dp
                    isNarrowWidth || isCompactHeight -> 80.dp
                    else -> 88.dp
                }

                Layout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    content = {
                        // Child 0 — Zone 2: Matte Dark Charcoal Viewfinder & Flanking Controls Bay
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.viewfinderBay)
                                .padding(
                                    top = if (isCompactHeight) 6.dp else 10.dp,
                                    bottom = if (showSeamDial) 0.dp else if (isCompactHeight) 6.dp else 10.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 6.dp)
                        ) {
                            AnimatedVisibility(
                                visible = !uiState.proModeEnabled || uiState.selectedFilmPack.isPhotoBooth,
                                enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                                exit = fadeOut(tween(110)) + shrinkVertically(tween(140)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .pointerInput(Unit) {
                                                    val touchSlop = viewConfiguration.touchSlop
                                                    awaitEachGesture {
                                                        val down = awaitFirstDown(requireUnconsumed = false)
                                                        var totalDx = 0f
                                                        var totalDy = 0f
                                                        var horizontalLocked = false
                                                        var triggered = false
                                                        while (true) {
                                                            val event = awaitPointerEvent()
                                                            val pressedCount = event.changes.count { it.pressed }
                                                            if (pressedCount == 0 || pressedCount >= 2) break
                                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                                ?: event.changes.first()
                                                            if (!change.pressed) break
                                                            val delta = change.position - change.previousPosition
                                                            totalDx += delta.x
                                                            totalDy += delta.y
                                                            if (!horizontalLocked) {
                                                                val absX = abs(totalDx)
                                                                val absY = abs(totalDy)
                                                                if (absY > touchSlop && absY >= absX) {
                                                                    break
                                                                }
                                                                if (absX > touchSlop && absX > absY * 1.15f) {
                                                                    horizontalLocked = true
                                                                }
                                                            }
                                                            if (horizontalLocked) {
                                                                if (change.positionChanged()) change.consume()
                                                                if (!triggered && abs(totalDx) >= headerSwipeThresholdPx) {
                                                                    val dir = if (totalDx < 0f) 1 else -1
                                                                    latestCyclePack(dir)
                                                                    triggered = true
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .clickable {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    viewModel.openFilmPackSheet()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                                .testTag("active_film_label_above_viewfinder"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AnimatedContent(
                                                targetState = uiState.selectedFilmPack,
                                                transitionSpec = {
                                                    val dir = if (lastPackSwipeDirection >= 0) 1 else -1
                                                    (slideInHorizontally(tween(180)) { dir * it / 3 } + fadeIn(tween(150)))
                                                        .togetherWith(
                                                            slideOutHorizontally(tween(160)) { -dir * it / 3 } + fadeOut(tween(120))
                                                        )
                                                },
                                                label = "active_film_label_transition"
                                            ) { pack ->
                                                Text(
                                                    text = if (pack.isPhotoBooth) {
                                                        "PHOTO BOOTH"
                                                    } else {
                                                        pack.name.uppercase(Locale.US)
                                                    },
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 15.sp,
                                                    letterSpacing = 1.2.sp,
                                                    color = PolaroidPaper.copy(alpha = 0.84f),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Subtle Aspect Ratio toggle in the dark margin end slot in Normal Mode
                                        if (!uiState.proModeEnabled && !uiState.selectedFilmPack.isPhotoBooth) {
                                            ViewfinderMarginAspectPill(
                                                label = uiState.aspectFormat.shortLabel,
                                                isHighlighted = uiState.showFormatBadge,
                                                enabled = !uiState.isCapturing && uiState.photoBoothSequence == null,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundEngine.playSwitchClick(pitch = 0.96f)
                                                    viewModel.cycleAspectFormat()
                                                },
                                                modifier = Modifier.align(Alignment.CenterEnd)
                                            )
                                        }
                                    }

                                    if (uiState.selectedFilmPack.isPhotoBooth) {
                                        PhotoBoothModeTogglePill(
                                            isAutoMode = uiState.photoBoothAutoMode,
                                            enabled = !uiState.isCapturing && uiState.photoBoothSequence == null,
                                            onSelectAutoMode = { auto ->
                                                if (auto != uiState.photoBoothAutoMode) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundEngine.playSwitchClick(pitch = if (auto) 1.06f else 0.96f)
                                                    viewModel.setPhotoBoothAutoMode(auto)
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            // Live Rounded-Square Viewfinder centered snugly inside the matte charcoal bay
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = vfHorizontalPad),
                                contentAlignment = Alignment.Center
                            ) {
                                val targetWidth = targetVfWidth
                                val targetHeight = targetVfHeight

                                RoundedSquareViewfinder(
                                    hasCameraPermission = hasCameraPermission,
                                    flashMode = uiState.flashMode,
                                    showFlashBadge = uiState.showFlashBadge,
                                    aspectFormat = uiState.aspectFormat,
                                    isPhotoBooth = uiState.selectedFilmPack.isPhotoBooth,
                                    photoBoothAutoMode = uiState.photoBoothAutoMode,
                                    manualPhotoBoothShotsTaken = uiState.manualPhotoBoothShotsTaken,
                                    onClearManualPhotoBooth = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        soundEngine.playSwitchClick(pitch = 0.88f)
                                        viewModel.clearManualPhotoBoothShots()
                                    },
                                    photoBoothSequence = uiState.photoBoothSequence,
                                    filmSwapAnimation = uiState.filmSwapAnimation,
                                    zoomRatio = uiState.zoomRatio,
                                    minZoomRatio = uiState.minZoomRatio,
                                    maxZoomRatio = uiState.maxZoomRatio,
                                    shutterFlashVisible = uiState.shutterFlashVisible,
                                    proModeEnabled = uiState.proModeEnabled,
                                    proSettings = uiState.proSettings,
                                    proCapabilities = uiState.proCapabilities,
                                    histogramData = uiState.histogramData,
                                    showGrid = uiState.showGrid,
                                    showSpiritLevel = uiState.showSpiritLevel,
                                    levelOrientation = uiState.levelOrientation,
                                    focusLoupeActive = uiState.isMfDragging,
                                    proAutomationState = uiState.proAutomationState,
                                    onCycleHistogramMode = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.cycleHistogramMode()
                                    },
                                    onCycleCaptureFormat = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        soundEngine.playSwitchClick(pitch = 1.04f)
                                        viewModel.cycleCaptureFormat()
                                    },
                                    onCycleAspectFormat = {
                                        if (!uiState.selectedFilmPack.isPhotoBooth) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            soundEngine.playSwitchClick(pitch = 0.96f)
                                            viewModel.cycleAspectFormat()
                                        }
                                    },
                                    onCycleFocusMode = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        soundEngine.playSwitchClick(pitch = 1.04f)
                                        viewModel.cycleFocusMode()
                                    },
                                    onCyclePhysicalLens = {},
                                    onUpdateSpotMeter = { _, _ -> },
                                    onStopProAutomation = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.stopProAutomation()
                                    },
                                    onZoomChange = { zoom -> viewModel.setZoomRatio(zoom) },
                                    onZoomDetentTick = { normZoom ->
                                        soundEngine.playZoomDetentTick(normZoom)
                                    },
                                    onTapToFocus = { tapOffset, widthPx, heightPx ->
                                        cameraController.focusAtPoint(
                                            x = tapOffset.x,
                                            y = tapOffset.y,
                                            viewWidth = widthPx,
                                            viewHeight = heightPx,
                                            afLocked = uiState.proModeEnabled && uiState.proSettings.afLocked
                                        )
                                    },
                                    flipRotationY = flipRotationY.value,
                                    flipOverlayAlpha = flipOverlayAlpha.value,
                                    flipSnapshotBitmap = flipSnapshotBitmap,
                                    onDoubleTapFlipCamera = {
                                        triggerCameraFlip(HapticFeedbackType.LongPress)
                                    },
                                    onSwipeFilmPack = { delta ->
                                        latestCyclePack(delta)
                                    },
                                    onSwipeUpOpenGallery = {
                                        latestOnSwipeUpOpenGallery()
                                    },
                                    onSwipeDownOpenFilmPacks = {
                                        latestOnSwipeDownOpenFilmPacks()
                                    },
                                    onCartridgeLatchRelease = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        soundEngine.playCartridgeLatchRelease()
                                    },
                                    onCartridgeSnap = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        soundEngine.playCartridgeSnapIn()
                                    },
                                    onFilmSwapFinished = { eventId ->
                                        viewModel.onFilmSwapAnimationComplete(eventId)
                                    },
                                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    onGlViewReady = { view ->
                                        glViewRef = view
                                        view.setFilmPack(uiState.selectedFilmPack)
                                        view.setProState(uiState.proModeEnabled, uiState.proSettings, uiState.isMfDragging)
                                    },
                                    onGlViewDispose = { view ->
                                        view.releaseResources()
                                        if (glViewRef === view) glViewRef = null
                                    },
                                    modifier = Modifier.size(width = targetWidth, height = targetHeight)
                                )
                            }

                            // Normal Mode (PRO OFF): Compact single-layer 8 LED shot counter cleanly inside
                            // the dark bay on the right, leaving center clear for the seam-straddling zoom dial
                            AnimatedVisibility(
                                visible = showNormalFlankingRow,
                                enter = fadeIn(tween(150)) + expandVertically(tween(160), expandFrom = Alignment.Bottom),
                                exit = fadeOut(tween(120)) + shrinkVertically(tween(140), shrinkTowards = Alignment.Bottom),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val dialHPad = if (isNarrowWidth) 10.dp else 14.dp
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = dialHPad)
                                        .padding(bottom = 3.dp)
                                        .height(32.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Spacer(modifier = Modifier.weight(1f))
                                    Spacer(modifier = Modifier.width(seamDialWidth))
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        Box(
                                            modifier = Modifier.layout { measurable, constraints ->
                                                val placeable = measurable.measure(
                                                    constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                                                )
                                                val slotH = 32.dp.roundToPx()
                                                layout(placeable.width, slotH) {
                                                    placeable.placeRelative(0, (slotH - placeable.height) / 2)
                                                }
                                            }
                                        ) {
                                            SevenSegmentLedCounter(
                                                count = uiState.remainingShots,
                                                flickerTriggerId = uiState.ledFlickerTriggerId,
                                                contentDesc = stringResource(R.string.shot_counter_desc),
                                                compactSingleLayer = true,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundEngine.playSwitchClick(pitch = 0.94f)
                                                    viewModel.openReloadDialog()
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Pro Mode (PRO ON): 5 Liquid Glass Parameter Pills + Flanking AUTO/Tools & 8 LED Counter
                            AnimatedVisibility(
                                visible = uiState.proModeEnabled,
                                enter = fadeIn(tween(150)) + expandVertically(tween(180), expandFrom = Alignment.Bottom),
                                exit = fadeOut(tween(120)) + shrinkVertically(tween(160), shrinkTowards = Alignment.Bottom),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 440.dp)
                            ) {
                                ProCoreControlStrip(
                                    settings = uiState.proSettings,
                                    capabilities = uiState.proCapabilities,
                                    selectedControl = uiState.selectedCoreControl,
                                    remainingShots = uiState.remainingShots,
                                    shotFlickerTriggerId = uiState.ledFlickerTriggerId,
                                    shotCounterDesc = stringResource(R.string.shot_counter_desc),
                                    onShotCounterClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        soundEngine.playSwitchClick(pitch = 0.94f)
                                        viewModel.openReloadDialog()
                                    },
                                    onSelectControl = { control ->
                                        soundEngine.playSwitchClick(pitch = 1.02f)
                                        viewModel.selectCoreControl(control)
                                    },
                                    onToggleAuto = { control ->
                                        soundEngine.playSwitchClick(pitch = 0.96f)
                                        viewModel.toggleCoreControlAuto(control)
                                    },
                                    onUpdateSettings = viewModel::updateProSettings,
                                    onMfDraggingChanged = viewModel::setMfDragging,
                                    onOpenProTools = {
                                        soundEngine.playSwitchClick(pitch = 1.04f)
                                        viewModel.openProToolsSheet()
                                    },
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }

                        // Child 1 — Zone 3: Tactile Vintage Off-White (#F8F7F4) / Dark Gunmetal Bottom Camera Deck
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(palette.cameraBody, palette.cameraBodyLower)
                                    )
                                )
                        ) {
                            val seamShadow = palette.seamShadow
                            val seamHighlight = palette.seamHighlight
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawLine(
                                    color = if (palette.isDark) Color.White.copy(alpha = 0.10f) else seamShadow,
                                    start = Offset(0f, 0.5f),
                                    end = Offset(size.width, 0.5f),
                                    strokeWidth = 1.dp.toPx()
                                )
                                val midY = size.height * 0.48f
                                drawLine(
                                    color = seamShadow.copy(alpha = if (palette.isDark) 0.85f else 0.55f),
                                    start = Offset(0f, midY),
                                    end = Offset(size.width, midY),
                                    strokeWidth = 1.dp.toPx()
                                )
                                drawLine(
                                    color = seamHighlight,
                                    start = Offset(0f, midY + 1.1.dp.toPx()),
                                    end = Offset(size.width, midY + 1.1.dp.toPx()),
                                    strokeWidth = 0.8.dp.toPx()
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 440.dp)
                                    .align(Alignment.Center)
                                    .navigationBarsPadding()
                                    .padding(horizontal = deckHPad)
                                    .padding(top = deckTopPad, bottom = deckBottomPad),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left Column: Flash (top) + Layered 2-Photo Gallery Pill (bottom)
                                val (flashIcon, flashActive) = when (uiState.flashMode) {
                                    FlashMode.AUTO -> Icons.Rounded.FlashAuto to true
                                    FlashMode.ON -> Icons.Rounded.Bolt to true
                                    FlashMode.OFF -> Icons.Rounded.FlashOff to false
                                }
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp)
                                ) {
                                    DeckLiquidGlassCircleButton(
                                        icon = flashIcon,
                                        contentDescription = stringResource(R.string.flash_mode_desc),
                                        iconTint = if (uiState.flashMode == FlashMode.ON) palette.accentAmber
                                        else if (flashActive) palette.cameraButtonIcon
                                        else palette.cameraBodyMuted,
                                        buttonSize = circleGlassSize,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            soundEngine.playSwitchClick(pitch = 1.05f)
                                            viewModel.toggleFlashMode()
                                        },
                                        testTag = "flash_toggle_button"
                                    )

                                    GalleryLayeredLiquidGlassPill(
                                        recentPrints = uiState.recentPrints,
                                        pillWidth = widePillWidth,
                                        pillHeight = widePillHeight,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            soundEngine.playSwitchClick(pitch = 1.04f)
                                            onOpenGallery()
                                        }
                                    )
                                }

                                // Center: Classic Red Ridged Circular Shutter Button
                                RedTactileShutterButton(
                                    enabled = !uiState.isCapturing || uiState.proAutomationState != null,
                                    isEmpty = uiState.remainingShots == 0 && hasCameraPermission,
                                    shutterSize = shutterButtonSize,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (!hasCameraPermission) {
                                            permissionLauncher.launch(Manifest.permission.CAMERA)
                                        } else {
                                            viewModel.onShutterClicked(
                                                onCountdownTick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundEngine.playCountdownTick()
                                                },
                                                onShutterFired = {
                                                    soundEngine.playShutterClick()
                                                },
                                                onEjectionStarted = {
                                                    soundEngine.playFilmEjection()
                                                },
                                                onExportProFormat = { ungradedBitmap, captureFormat, fileBase ->
                                                    when (captureFormat) {
                                                        ProCaptureFormat.RAW_DNG -> {
                                                            val (uri, isDng) = cameraController.exportRawDngOrFallback(
                                                                displayNameBase = fileBase,
                                                                ungradedSensorBitmap = ungradedBitmap
                                                            )
                                                            when {
                                                                isDng && uri != null -> "Saved RAW DNG to Pictures/RetCam/RAW"
                                                                uri != null -> "Saved lossless RAW master to Pictures/RetCam/RAW"
                                                                else -> "Saved Polaroid print"
                                                            }
                                                        }
                                                        ProCaptureFormat.JPEG -> null
                                                    }
                                                }
                                            ) { format, flashMode ->
                                                cameraController.captureBitmap(format, flashMode)
                                            }
                                        }
                                    }
                                )

                                // Right Column: Wide Film Cassette Pill (top) + Flip Camera Circle (bottom)
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp)
                                ) {
                                    FilmCassetteLiquidGlassPill(
                                        contentDescription = stringResource(R.string.film_pack_selector_desc),
                                        pillWidth = widePillWidth,
                                        pillHeight = widePillHeight,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            soundEngine.playSwitchClick(pitch = 1.0f)
                                            viewModel.openFilmPackSheet()
                                        }
                                    )

                                    DeckLiquidGlassCircleButton(
                                        icon = Icons.Rounded.Sync,
                                        contentDescription = stringResource(R.string.switch_camera_desc),
                                        iconTint = palette.cameraButtonIcon,
                                        buttonSize = circleGlassSize,
                                        onClick = {
                                            triggerCameraFlip(HapticFeedbackType.TextHandleMove)
                                        },
                                        testTag = "switch_camera_button"
                                    )
                                }
                            }
                        }

                        // Child 2 — Centered Scroller Wheel Pill straddling the horizontal seam (zIndex 5f)
                        Box(modifier = Modifier.zIndex(5f)) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showSeamDial,
                                enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(160)),
                                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.94f, animationSpec = tween(140))
                            ) {
                                if (uiState.proModeEnabled) {
                                    ProCoreSeamDial(
                                        settings = uiState.proSettings,
                                        capabilities = uiState.proCapabilities,
                                        selectedControl = uiState.selectedCoreControl,
                                        onToggleAuto = { control ->
                                            soundEngine.playSwitchClick(pitch = 0.96f)
                                            viewModel.toggleCoreControlAuto(control)
                                        },
                                        onUpdateSettings = viewModel::updateProSettings,
                                        onMfDraggingChanged = viewModel::setMfDragging,
                                        modifier = Modifier
                                            .width(seamDialWidth)
                                            .height(44.dp)
                                    )
                                } else {
                                    NormalModeZoomDial(
                                        zoomRatio = uiState.zoomRatio,
                                        minZoomRatio = uiState.minZoomRatio,
                                        maxZoomRatio = uiState.maxZoomRatio,
                                        onZoomChange = { zoom -> viewModel.setZoomRatio(zoom) },
                                        onZoomDetentTick = { normZoom ->
                                            soundEngine.playZoomDetentTick(normZoom)
                                        },
                                        modifier = Modifier
                                            .width(seamDialWidth)
                                            .height(44.dp)
                                    )
                                }
                            }
                        }
                    }
                ) { measurables, constraints ->
                    val zone2Placeable = measurables[0].measure(
                        constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
                    )
                    val remainingHeight = (constraints.maxHeight - zone2Placeable.height).coerceAtLeast(0)
                    val zone3Placeable = measurables[1].measure(
                        Constraints.fixed(width = constraints.maxWidth, height = remainingHeight)
                    )
                    val dialPlaceable = measurables.getOrNull(2)?.measure(
                        constraints.copy(minWidth = 0, minHeight = 0)
                    )

                    layout(constraints.maxWidth, constraints.maxHeight) {
                        zone2Placeable.placeRelative(0, 0, zIndex = 0f)
                        zone3Placeable.placeRelative(0, zone2Placeable.height, zIndex = 0f)
                        if (dialPlaceable != null && dialPlaceable.width > 0 && dialPlaceable.height > 0) {
                            val dialX = (constraints.maxWidth - dialPlaceable.width) / 2
                            val dialY = (zone2Placeable.height - dialPlaceable.height / 2)
                                .coerceIn(0, (constraints.maxHeight - dialPlaceable.height).coerceAtLeast(0))
                            dialPlaceable.placeRelative(dialX, dialY, zIndex = 5f)
                        }
                    }
                }
            }
        }

        // Ejection & Developing Screen overlay (kept in composition via persistent AnimatedVisibility so exit never snaps)
        var lastEjectedPrint by remember { mutableStateOf<EjectedPrintState?>(null) }
        var printPendingDuplicateSave by remember { mutableStateOf<PrintEntity?>(null) }
        if (uiState.ejectedPrint != null) {
            lastEjectedPrint = uiState.ejectedPrint
        }
        fun exportEjectedPrint(target: PrintEntity) {
            coroutineScope.launch {
                val savedUri = PrintMediaExporter.saveCompositeToGallery(context, target)
                if (savedUri != null) {
                    viewModel.markPrintExported(target.id)
                    viewModel.showOpenInGalleryPopup(savedUri)
                } else {
                    viewModel.showStatusMessage("Unable to export print", isError = true)
                }
            }
        }
        AnimatedVisibility(
            visible = uiState.ejectedPrint != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 10 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it / 8 }
        ) {
            val ejected = uiState.ejectedPrint ?: lastEjectedPrint
            if (ejected != null) {
                EjectionDevelopScreen(
                    state = ejected,
                    recycleBinEnabled = uiState.recycleBinEnabled,
                    recycleBinRetentionDays = uiState.recycleBinRetentionDays,
                    onBackToCamera = viewModel::dismissEjectedPrint,
                    onSavePrintToDevice = {
                        if (ejected.isProcessingGpu || ejected.print.id <= 0L) return@EjectionDevelopScreen
                        coroutineScope.launch {
                            if (PrintMediaExporter.isAlreadySavedToGallery(context, ejected.print)) {
                                printPendingDuplicateSave = ejected.print
                            } else {
                                exportEjectedPrint(ejected.print)
                            }
                        }
                    },
                    onSharePrint = {
                        if (ejected.isProcessingGpu || ejected.print.id <= 0L) return@EjectionDevelopScreen
                        val compositeFile = File(ejected.print.compositePath)
                        val shareFile = if (compositeFile.exists()) compositeFile else File(ejected.print.imagePath)
                        if (shareFile.exists()) {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                shareFile
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Polaroid Print"))
                        }
                    },
                    onDeletePrint = viewModel::deleteEjectedPrint
                )
            }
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
                            exportEjectedPrint(pendingPrint)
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

        // Front-camera full-screen pure white (#FFFFFF) screen flash overlay at max brightness
        AnimatedVisibility(
            visible = uiState.frontScreenFlashActive,
            enter = fadeIn(tween(25)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .testTag("front_screen_flash_overlay")
            )
        }

        // Lightweight floating "Open in Gallery" / action pop-up pill
        FloatingActionPopupPill(
            popup = uiState.actionPopup,
            onDismiss = viewModel::clearStatusMessage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 22.dp, start = 20.dp, end = 20.dp)
        )
    }

    // Persistent ModalBottomSheets driven by boolean visible state so hide() exit animations complete cleanly
    ProToolsBottomSheet(
        visible = uiState.showProToolsSheet && uiState.proModeEnabled,
        settings = uiState.proSettings,
        capabilities = uiState.proCapabilities,
        selectedTab = uiState.selectedProTab,
        hasPresetC1 = uiState.hasPresetC1,
        hasPresetC2 = uiState.hasPresetC2,
        onSelectTab = { tab ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            soundEngine.playSwitchClick(pitch = 1.02f)
            viewModel.selectProTab(tab)
        },
        onUpdateSettings = viewModel::updateProSettings,
        onMfDraggingChanged = viewModel::setMfDragging,
        onSelectPhysicalLens = {},
        onImportCubeLut = {},
        onClearCubeLut = {},
        onSavePreset = { slot ->
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            soundEngine.playSwitchClick(pitch = 1.12f)
            viewModel.saveProPreset(slot)
        },
        onLoadPreset = { slot ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            soundEngine.playSwitchClick(pitch = 0.98f)
            viewModel.loadProPreset(slot)
        },
        onResetPro = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            soundEngine.playSwitchClick(pitch = 0.90f)
            viewModel.resetProSettings()
        },
        onDismiss = viewModel::dismissProToolsSheet
    )

    FilmPackSheet(
        visible = uiState.showFilmPackSheet,
        filmPacks = uiState.filmPacks,
        packPreviewModels = uiState.packPreviewModels,
        selectedPackId = uiState.selectedFilmPack.id,
        onSelectPack = { viewModel.selectFilmPack(it) },
        onReloadPack = viewModel::reloadFilmPack,
        onCreateCustomPack = viewModel::addAndLoadCustomPack,
        onDismiss = viewModel::dismissFilmPackSheet
    )

    if (uiState.showReloadDialog) {
        PackReloadDialog(
            remainingShots = uiState.remainingShots,
            maxShots = uiState.maxShots,
            activePackName = uiState.selectedFilmPack.name,
            onReloadConfirm = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.reloadFilmPack()
            },
            onDismiss = viewModel::dismissReloadDialog
        )
    }

    AnimatedVisibility(
        visible = uiState.showSettingsDialog,
        enter = slideInHorizontally(animationSpec = tween(240)) { it / 3 } + fadeIn(tween(200)),
        exit = slideOutHorizontally(animationSpec = tween(200)) { it / 3 } + fadeOut(tween(160))
    ) {
        CameraSettingsDialog(
            themeMode = uiState.themeMode,
            inverseLightGlass = uiState.inverseLightLiquidGlass,
            isSoundMuted = uiState.isSoundMuted,
            actionPopupsEnabled = uiState.actionPopupsEnabled,
            recycleBinEnabled = uiState.recycleBinEnabled,
            recycleBinRetentionDays = uiState.recycleBinRetentionDays,
            showGrid = uiState.showGrid,
            showSpiritLevel = uiState.showSpiritLevel,
            allFilmPacks = uiState.allFilmPacks,
            hiddenFilmPackIds = uiState.hiddenFilmPackIds,
            onSelectThemeMode = { mode ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick()
                viewModel.setThemeMode(mode)
            },
            onToggleInverseLightGlass = { enabled ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick()
                viewModel.setInverseLightLiquidGlass(enabled)
            },
            onToggleMute = { muted ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.isMuted = muted
                viewModel.setSoundMuted(muted)
                if (!muted) {
                    soundEngine.playSwitchClick()
                }
            },
            onToggleActionPopups = { enabled ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick()
                viewModel.setActionPopupsEnabled(enabled)
            },
            onToggleRecycleBin = { enabled ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick()
                viewModel.setRecycleBinEnabled(enabled)
            },
            onSelectRecycleBinRetentionDays = { days ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick(pitch = 1.04f)
                viewModel.setRecycleBinRetentionDays(days)
            },
            onToggleGrid = { enabled ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick()
                viewModel.setShowGrid(enabled)
            },
            onToggleSpiritLevel = { enabled ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick()
                viewModel.setShowSpiritLevel(enabled)
            },
            onToggleFilmPackVisibility = { packId, visible ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick(pitch = if (visible) 1.04f else 0.94f)
                viewModel.setFilmPackVisible(packId, visible)
            },
            onShowAllFilmPacks = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick(pitch = 1.06f)
                viewModel.showAllFilmPacks()
            },
            onDismiss = viewModel::dismissSettingsDialog
        )
    }
}

/**
 * Full-width 4-color horizontal rainbow stripe (purple, green, yellow, red) spanning the top edge
 * of the camera housing across the status bar safe area.
 */
@Composable
private fun TopHorizontalRainbowStripe() {
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeight = maxOf(statusTopDp, 16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .testTag("top_rainbow_stripe")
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
private fun ProModeHeaderTogglePill(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalRetCamPalette.current
    val toggleDesc = stringResource(R.string.pro_mode_toggle_desc)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "pro_pill_scale"
    )
    val pillTint by animateColorAsState(
        targetValue = when {
            enabled -> RetCamWarmAmber.copy(alpha = 0.84f)
            palette.isDark -> Color(0xFF2B2D34).copy(alpha = 0.56f)
            else -> Color.White.copy(alpha = 0.44f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_pill_tint"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            enabled -> PureWhite
            palette.isDark -> Color(0xFFA7AAB4)
            else -> palette.cameraBodyMuted
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_pill_text"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = toggleDesc }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = pillTint,
                isDark = if (enabled) false else palette.isDark,
                accentRimColor = if (enabled) RetCamWarmAmber else null,
                shadowRadius = if (enabled) 9.dp else 6.dp,
                shadowAlpha = if (enabled) 0.28f else if (palette.isDark) 0.28f else 0.12f,
                highlightAlpha = if (enabled) 0.74f else 0.70f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 5.dp)
            .testTag("pro_mode_toggle_pill")
    ) {
        Text(
            text = stringResource(R.string.pro_mode_label),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            letterSpacing = 0.8.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun DeckLiquidGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    iconTint: Color,
    onClick: () -> Unit,
    testTag: String,
    buttonSize: Dp = 46.dp
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "deck_circle_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 7.dp,
        animationSpec = tween(durationMillis = 100),
        label = "deck_circle_shadow"
    )
    val animatedTint by animateColorAsState(
        targetValue = iconTint,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "deck_circle_tint"
    )
    val glassTint = if (palette.isDark) {
        Color(0xFF2B2D33).copy(alpha = 0.56f)
    } else {
        Color.White.copy(alpha = 0.44f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(buttonSize)
            .scale(scale)
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = glassTint,
                isDark = palette.isDark,
                shadowRadius = shadowDp + 1.dp,
                shadowAlpha = if (palette.isDark) 0.36f else 0.14f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (fadeIn(tween(150)) + scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                )) togetherWith (fadeOut(tween(110)) + scaleOut(targetScale = 0.72f))
            },
            label = "deck_circle_icon_transition"
        ) { activeIcon ->
            Icon(
                imageVector = activeIcon,
                contentDescription = contentDescription,
                tint = animatedTint,
                modifier = Modifier.size(buttonSize * 0.48f)
            )
        }
    }
}

@Composable
private fun GalleryLayeredLiquidGlassPill(
    recentPrints: List<PrintEntity>,
    pillWidth: Dp,
    pillHeight: Dp,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "gallery_layered_scale"
    )
    val glassTint = if (palette.isDark) {
        Color(0xFF2B2D33).copy(alpha = 0.56f)
    } else {
        Color.White.copy(alpha = 0.44f)
    }
    val latestPrint = recentPrints.firstOrNull()
    val previousPrint = recentPrints.getOrNull(1)
    val galleryDesc = stringResource(R.string.gallery_shortcut_desc)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = pillWidth, height = pillHeight)
            .scale(scale)
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = glassTint,
                isDark = palette.isDark,
                shadowRadius = if (isPressed) 3.dp else 7.dp,
                shadowAlpha = if (palette.isDark) 0.34f else 0.14f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = galleryDesc }
            .testTag("gallery_shortcut_button")
    ) {
        if (latestPrint != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                // Previous print tucked slightly lower and behind to the right inside the glass pill
                if (previousPrint != null) {
                    val prevRequest = remember(previousPrint.imagePath) {
                        ImageRequest.Builder(context)
                            .data(File(previousPrint.imagePath))
                            .size(140)
                            .crossfade(true)
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = 20.dp, y = 4.dp)
                            .size(width = 34.dp, height = 36.dp)
                            .shadow(2.dp, RoundedCornerShape(4.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .background(PolaroidPaper)
                            .border(0.8.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                            .padding(2.dp)
                            .clip(RoundedCornerShape(2.5.dp))
                    ) {
                        AsyncImage(
                            model = prevRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Most recent print popped forward / up with crisp white Polaroid frame & elevation
                val latestRequest = remember(latestPrint.imagePath) {
                    ImageRequest.Builder(context)
                        .data(File(latestPrint.imagePath))
                        .size(160)
                        .crossfade(true)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .zIndex(2f)
                        .offset(x = if (previousPrint != null) (-8).dp else 0.dp, y = (-1).dp)
                        .size(width = 38.dp, height = 42.dp)
                        .shadow(4.dp, RoundedCornerShape(5.dp))
                        .clip(RoundedCornerShape(5.dp))
                        .background(PureWhite)
                        .border(0.8.dp, Color.White, RoundedCornerShape(5.dp))
                        .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 5.dp)
                ) {
                    AsyncImage(
                        model = latestRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(2.5.dp))
                    )
                }
            }

            // Curved convex glass dome sheen arcing over the enclosed Polaroid stack
            Box(
                modifier = Modifier
                    .zIndex(4f)
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to PureWhite.copy(alpha = if (palette.isDark) 0.16f else 0.28f),
                            0.42f to PureWhite.copy(alpha = 0.04f),
                            0.65f to Color.Transparent
                        )
                    )
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = palette.cameraButtonIcon.copy(alpha = 0.85f),
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun FilmCassetteLiquidGlassPill(
    contentDescription: String,
    pillWidth: Dp,
    pillHeight: Dp,
    onClick: () -> Unit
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
        label = "film_cassette_scale"
    )
    val glassTint = if (palette.isDark) {
        Color(0xFF2B2D33).copy(alpha = 0.56f)
    } else {
        Color.White.copy(alpha = 0.44f)
    }
    val iconColor = palette.cameraButtonIcon

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = pillWidth, height = pillHeight)
            .scale(scale)
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = glassTint,
                isDark = palette.isDark,
                shadowRadius = if (isPressed) 3.dp else 7.dp,
                shadowAlpha = if (palette.isDark) 0.34f else 0.14f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription }
            .testTag("film_pack_selector_button")
    ) {
        // Crisp 35mm / cassette cartridge vector silhouette matching the render
        Canvas(modifier = Modifier.size(width = 34.dp, height = 22.dp)) {
            val w = size.width
            val h = size.height
            val strokeW = 1.65.dp.toPx()

            // Outer cassette shell
            drawRoundRect(
                color = iconColor,
                topLeft = Offset(1f, 1f),
                size = Size(w - 2f, h - 2f),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = strokeW)
            )
            // Inner upper label window
            drawRoundRect(
                color = iconColor,
                topLeft = Offset(w * 0.15f, h * 0.22f),
                size = Size(w * 0.70f, h * 0.38f),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )
            // Left and right tape reels inside window
            val reelY = h * 0.41f
            val reelR = h * 0.11f
            drawCircle(
                color = iconColor,
                radius = reelR,
                center = Offset(w * 0.32f, reelY),
                style = Stroke(width = 1.25.dp.toPx())
            )
            drawCircle(
                color = iconColor,
                radius = reelR,
                center = Offset(w * 0.68f, reelY),
                style = Stroke(width = 1.25.dp.toPx())
            )
            // Bottom grip lip
            drawLine(
                color = iconColor,
                start = Offset(w * 0.22f, h - 1f),
                end = Offset(w * 0.28f, h * 0.76f),
                strokeWidth = 1.2.dp.toPx()
            )
            drawLine(
                color = iconColor,
                start = Offset(w * 0.78f, h - 1f),
                end = Offset(w * 0.72f, h * 0.76f),
                strokeWidth = 1.2.dp.toPx()
            )
            drawLine(
                color = iconColor,
                start = Offset(w * 0.28f, h * 0.76f),
                end = Offset(w * 0.72f, h * 0.76f),
                strokeWidth = 1.2.dp.toPx()
            )
        }
    }
}

private data class FocusTapIndicator(
    val offset: Offset,
    val id: Long
)

@Composable
private fun ViewfinderMarginAspectPill(
    label: String,
    isHighlighted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            LedAmber.copy(alpha = 0.22f)
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "margin_aspect_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            LedAmber.copy(alpha = 0.85f)
        } else {
            Color.White.copy(alpha = 0.22f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "margin_aspect_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (isHighlighted) LedAmber else PolaroidPaper.copy(alpha = 0.88f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "margin_aspect_text"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("active_aspect_badge")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(bgColor)
                .border(0.85.dp, borderColor, CircleShape)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.6.sp,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun RoundedSquareViewfinder(
    hasCameraPermission: Boolean,
    flashMode: FlashMode,
    showFlashBadge: Boolean,
    aspectFormat: AspectFormat,
    isPhotoBooth: Boolean,
    photoBoothAutoMode: Boolean,
    manualPhotoBoothShotsTaken: Int,
    onClearManualPhotoBooth: () -> Unit,
    photoBoothSequence: PhotoBoothSequenceState?,
    filmSwapAnimation: FilmSwapAnimationState?,
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    shutterFlashVisible: Boolean,
    proModeEnabled: Boolean,
    proSettings: ProSettings,
    proCapabilities: CameraHardwareCapabilities,
    histogramData: HistogramData,
    showGrid: Boolean,
    showSpiritLevel: Boolean,
    levelOrientation: LevelOrientation,
    focusLoupeActive: Boolean,
    proAutomationState: ProAutomationState?,
    onCycleHistogramMode: () -> Unit,
    onCycleCaptureFormat: () -> Unit,
    onCycleAspectFormat: () -> Unit,
    onCycleFocusMode: () -> Unit,
    onCyclePhysicalLens: () -> Unit,
    onUpdateSpotMeter: (Float, Float) -> Unit,
    onStopProAutomation: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onZoomDetentTick: (Float) -> Unit,
    onTapToFocus: (Offset, Float, Float) -> Unit,
    onDoubleTapFlipCamera: () -> Unit,
    onSwipeFilmPack: (Int) -> Unit,
    onSwipeUpOpenGallery: () -> Unit,
    onSwipeDownOpenFilmPacks: () -> Unit,
    onCartridgeLatchRelease: () -> Unit,
    onCartridgeSnap: () -> Unit,
    onFilmSwapFinished: (Long) -> Unit,
    onRequestPermission: () -> Unit,
    onGlViewReady: (CameraGLView) -> Unit,
    onGlViewDispose: (CameraGLView) -> Unit,
    flipRotationY: Float = 0f,
    flipOverlayAlpha: Float = 0f,
    flipSnapshotBitmap: Bitmap? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val swipeThresholdPx = with(LocalDensity.current) { 54.dp.toPx() }
    val verticalSwipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val emptyClipRect = remember { Rect(0, 0, 0, 0) }

    var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }
    var focusTap by remember { mutableStateOf<FocusTapIndicator?>(null) }

    val latestZoom by rememberUpdatedState(zoomRatio)
    val latestMinZoom by rememberUpdatedState(minZoomRatio)
    val latestMaxZoom by rememberUpdatedState(maxZoomRatio)
    val latestOnZoomChange by rememberUpdatedState(onZoomChange)
    val latestOnZoomDetentTick by rememberUpdatedState(onZoomDetentTick)
    val latestOnTapToFocus by rememberUpdatedState(onTapToFocus)
    val latestOnDoubleTapFlip by rememberUpdatedState(onDoubleTapFlipCamera)
    val latestOnSwipeFilmPack by rememberUpdatedState(onSwipeFilmPack)
    val latestOnSwipeUpOpenGallery by rememberUpdatedState(onSwipeUpOpenGallery)
    val latestOnSwipeDownOpenFilmPacks by rememberUpdatedState(onSwipeDownOpenFilmPacks)
    val latestIsCountingDown by rememberUpdatedState(photoBoothSequence != null)

    val normalizedFlip = flipRotationY.coerceIn(0f, 180f)
    val isActivelyFlipping = normalizedFlip > 0.01f && normalizedFlip < 179.99f
    // Map [0°, 180°] -> [0°..90°] then [-90°..0°] so the second half rotates back in right-side up
    val visualRotationY = if (normalizedFlip <= 90f) normalizedFlip else normalizedFlip - 180f
    val flipDepthScale = if (isActivelyFlipping) {
        1f - sin(Math.toRadians(normalizedFlip.toDouble())).toFloat().coerceAtLeast(0f) * 0.06f
    } else {
        1f
    }

    val palette = LocalRetCamPalette.current
    Box(
        modifier = modifier
            .graphicsLayer {
                if (isActivelyFlipping) {
                    rotationY = visualRotationY
                    scaleX = flipDepthScale
                    scaleY = flipDepthScale
                    cameraDistance = 14f * density
                }
            }
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = Color.Black.copy(alpha = 0.30f),
                spotColor = Color.Black.copy(alpha = 0.30f)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(PolaroidSlotBlack)
            .border(
                width = if (palette.isDark && !proModeEnabled) 1.5.dp else 2.5.dp,
                color = if (palette.isDark && !proModeEnabled) Color(0xFF3E4148) else Color(0xFF28282C),
                shape = RoundedCornerShape(20.dp)
            )
            .then(
                if (palette.isDark && !proModeEnabled) {
                    Modifier.padding(3.5.dp).clip(RoundedCornerShape(17.dp))
                } else {
                    Modifier
                }
            )
            .onSizeChanged { viewfinderSize = it }
            .testTag("polaroid_viewfinder_frame")
    ) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    CameraGLView(ctx).also { onGlViewReady(it) }
                },
                update = { view ->
                    // Prevent SurfaceView punch-through from peeking behind the 3D-rotated blurred card
                    val shouldHideSurfaceDuring3DFlip = isActivelyFlipping && flipOverlayAlpha >= 0.98f
                    val desiredClip = if (shouldHideSurfaceDuring3DFlip) emptyClipRect else null
                    if (view.clipBounds != desiredClip) {
                        view.clipBounds = desiredClip
                    }
                },
                onRelease = { view ->
                    view.clipBounds = null
                    onGlViewDispose(view)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_camera_gl_viewfinder")
            )

            // Soft blurred crossfade overlay held through the 3D flip until the new lens delivers its first live frame
            if (flipOverlayAlpha > 0.005f) {
                val snapshot = flipSnapshotBitmap
                val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(18.dp)
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = flipOverlayAlpha }
                        .background(PolaroidSlotBlack)
                        .testTag("camera_flip_blur_overlay")
                ) {
                    if (snapshot != null && !snapshot.isRecycled) {
                        Image(
                            bitmap = snapshot.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(blurModifier)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.22f))
                        )
                    }
                }
            }

            // Live viewfinder gesture surface:
            // - Single tap: CameraX tap-to-focus + subtle focus square animation
            // - Double tap: Flip front/rear camera
            // - Pinch (detectTransformGestures): Smooth 1x–8x zoom synced with bottom tick-bar + haptics
            // - Horizontal swipe left/right: Cycle film packs with subtle haptic tick
            // - Vertical swipe up/down: Open Gallery (swipe up) or Film Packs sheet (swipe down)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset ->
                                if (latestIsCountingDown) return@detectTapGestures
                                val w = viewfinderSize.width.toFloat()
                                val h = viewfinderSize.height.toFloat()
                                if (w > 0f && h > 0f) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    focusTap = FocusTapIndicator(
                                        offset = offset,
                                        id = System.nanoTime()
                                    )
                                    latestOnTapToFocus(offset, w, h)
                                }
                            },
                            onDoubleTap = {
                                if (latestIsCountingDown) return@detectTapGestures
                                focusTap = null
                                latestOnDoubleTapFlip()
                            }
                        )
                    }
                    // 2-finger-only pinch-to-zoom (never swallows 1-finger horizontal or vertical swipes)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var workingZoom = latestZoom
                            fun normalizedForTick(z: Float): Float {
                                val minZ = latestMinZoom.coerceAtLeast(0.2f)
                                val maxZ = latestMaxZoom.coerceAtLeast(minZ)
                                if (maxZ <= minZ + 0.05f) return 0f
                                val span = kotlin.math.ln(maxZ / minZ)
                                return (kotlin.math.ln((z / minZ).coerceAtLeast(1f)) / span).coerceIn(0f, 1f)
                            }
                            var lastHapticTick = (normalizedForTick(workingZoom) * 28f).roundToInt()
                            var activePinch = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) break
                                if (pressedCount >= 2 && !latestIsCountingDown) {
                                    val minZ = latestMinZoom.coerceAtLeast(0.2f)
                                    val maxZ = latestMaxZoom.coerceAtLeast(minZ)
                                    if (!activePinch) {
                                        activePinch = true
                                        workingZoom = latestZoom.coerceIn(minZ, maxZ)
                                        lastHapticTick = (normalizedForTick(workingZoom) * 28f).roundToInt()
                                    }
                                    val zoomChange = event.calculateZoom()
                                    if (abs(zoomChange - 1f) > 0.004f && maxZ > minZ + 0.05f) {
                                        workingZoom = (workingZoom * zoomChange).coerceIn(minZ, maxZ)
                                        val norm = normalizedForTick(workingZoom)
                                        val tick = (norm * 28f).roundToInt()
                                        if (tick != lastHapticTick) {
                                            lastHapticTick = tick
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnZoomDetentTick(norm)
                                        }
                                        latestOnZoomChange(workingZoom)
                                    }
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        }
                    }
                    // Axis-locked 1-finger horizontal swipe cycles film packs; vertical drags yield immediately to parent
                    .pointerInput(Unit) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var totalDragX = 0f
                            var totalDragY = 0f
                            var horizontalLocked = false
                            var hasTriggeredHorizontal = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0 || pressedCount >= 2) break
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.first()
                                if (!change.pressed) break
                                if (latestIsCountingDown) break
                                val delta = change.position - change.previousPosition
                                totalDragX += delta.x
                                totalDragY += delta.y
                                if (!horizontalLocked) {
                                    val absX = abs(totalDragX)
                                    val absY = abs(totalDragY)
                                    if (absY > touchSlop && absY >= absX) {
                                        // Vertical drag: leave unconsumed so parent detectVerticalDragGestures fires reliably
                                        break
                                    }
                                    if (absX > touchSlop && absX > absY * 1.15f) {
                                        horizontalLocked = true
                                    }
                                }
                                if (horizontalLocked) {
                                    if (change.positionChanged()) change.consume()
                                    if (!hasTriggeredHorizontal && abs(totalDragX) >= swipeThresholdPx) {
                                        val deltaPack = if (totalDragX < 0f) 1 else -1
                                        hasTriggeredHorizontal = true
                                        latestOnSwipeFilmPack(deltaPack)
                                    }
                                }
                            }
                        }
                    }
                    .testTag("viewfinder_gesture_layer")
            )

            // Subtle animated tap-to-focus reticle square
            focusTap?.let { indicator ->
                FocusSquareAnimation(
                    indicator = indicator,
                    onFinished = {
                        if (focusTap?.id == indicator.id) {
                            focusTap = null
                        }
                    }
                )
            }

            // Global Viewfinder Composition Aids (3x3 Grid & Minimalist Spirit Level) across Normal & Pro Mode
            val overlaysClear = photoBoothSequence == null && filmSwapAnimation == null
            AnimatedVisibility(
                visible = showGrid && overlaysClear,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                ViewfinderRuleOfThirdsGrid(modifier = Modifier.fillMaxSize())
            }

            AnimatedVisibility(
                visible = showSpiritLevel && overlaysClear,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                MinimalistSpiritLevelIndicator(
                    orientation = levelOrientation,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Live Pro Mode HUD Overlays (Tinted Glass HUD card, Intervalometer/AEB progress)
            AnimatedVisibility(
                visible = proModeEnabled && overlaysClear,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                ProViewfinderOverlays(
                    zoomRatio = zoomRatio,
                    aspectFormat = aspectFormat,
                    proSettings = proSettings,
                    capabilities = proCapabilities,
                    histogramData = histogramData,
                    levelOrientation = levelOrientation,
                    focusLoupeActive = focusLoupeActive,
                    automationState = proAutomationState,
                    onCycleHistogramMode = onCycleHistogramMode,
                    onCycleCaptureFormat = onCycleCaptureFormat,
                    onCycleAspectFormat = onCycleAspectFormat,
                    onCycleFocusMode = onCycleFocusMode,
                    onCyclePhysicalLens = onCyclePhysicalLens,
                    onUpdateSpotMeter = onUpdateSpotMeter,
                    onStopAutomation = onStopProAutomation,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Transient flash mode feedback pill (aspect ratio badge lives cleanly in #1E1E20 margin above viewfinder)
            val topPillText = if (showFlashBadge) {
                when (flashMode) {
                    FlashMode.ON -> "FLASH ON"
                    FlashMode.AUTO -> "FLASH AUTO"
                    FlashMode.OFF -> "FLASH OFF"
                }
            } else {
                null
            }
            val topCenterPillTopPad = if (proModeEnabled) 44.dp else 12.dp
            androidx.compose.animation.AnimatedVisibility(
                visible = topPillText != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(300)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topCenterPillTopPad, start = 16.dp, end = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.64f),
                    modifier = Modifier.testTag("active_flash_badge")
                ) {
                    Text(
                        text = topPillText.orEmpty(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (flashMode == FlashMode.ON) LedAmber else PureWhite,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            // Photo Booth active capture mode pill at top of viewfinder (cleared from Pro corner badges & automation banner)
            androidx.compose.animation.AnimatedVisibility(
                visible = isPhotoBooth &&
                    photoBoothSequence == null &&
                    filmSwapAnimation == null &&
                    proAutomationState == null &&
                    topPillText == null,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topCenterPillTopPad, start = 16.dp, end = 16.dp)
            ) {
                if (!photoBoothAutoMode) {
                    ManualPhotoBoothProgressPill(
                        shotsTaken = manualPhotoBoothShotsTaken,
                        onClear = onClearManualPhotoBooth
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .border(1.dp, LedAmber.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .testTag("photo_booth_auto_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(LedAmber)
                            )
                            Text(
                                text = "AUTO · 4-SHOT TIMER",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = PureWhite,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 4-shot Photo Booth countdown overlay inside the viewfinder
            if (photoBoothSequence != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.24f))
                        .testTag("photo_booth_countdown_hud"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (photoBoothSequence.countdownSeconds > 0) {
                            Text(
                                text = photoBoothSequence.countdownSeconds.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 68.sp,
                                color = PureWhite
                            )
                        } else if (photoBoothSequence.isInterShotPause) {
                            Text(
                                text = "NEXT POSE",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = 2.sp,
                                color = LedAmber
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repeat(photoBoothSequence.totalShots) { idx ->
                                    val shotNum = idx + 1
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    shotNum < photoBoothSequence.currentShotIndex -> LedAmber
                                                    shotNum == photoBoothSequence.currentShotIndex -> PureWhite
                                                    else -> Color.White.copy(alpha = 0.28f)
                                                }
                                            )
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "SHOT ${photoBoothSequence.currentShotIndex}/${photoBoothSequence.totalShots}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            }
        } else {
            CameraPermissionPlaceholder(onGrantClick = onRequestPermission)
        }

        // Tactile cartridge-swap / reload animation inside the viewfinder bay
        filmSwapAnimation?.let { swap ->
            FilmCartridgeSwapOverlay(
                swapState = swap,
                swapDirection = swap.swapDirection,
                onLatchRelease = onCartridgeLatchRelease,
                onCartridgeSnap = onCartridgeSnap,
                onFinished = { onFilmSwapFinished(swap.eventId) }
            )
        }

        // Crisp exposure flash feedback (no blocking loading spinner — instant ejection!)
        androidx.compose.animation.AnimatedVisibility(
            visible = shutterFlashVisible,
            enter = fadeIn(tween(30)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
private fun PhotoBoothModeTogglePill(
    isAutoMode: Boolean,
    enabled: Boolean,
    onSelectAutoMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedIndex = if (isAutoMode) 1 else 0

    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF141416),
        modifier = modifier
            .width(156.dp)
            .height(30.dp)
            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
            .testTag("photo_booth_mode_toggle")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            val segmentWidth = maxWidth / 2
            val pillOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "photo_booth_mode_offset"
            )

            // Smooth Apple-style sliding amber pill indicator
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(LedAmber)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PhotoBoothModeSegment(
                    label = stringResource(R.string.photo_booth_mode_manual),
                    selected = !isAutoMode,
                    enabled = enabled,
                    onClick = { onSelectAutoMode(false) },
                    testTag = "photo_booth_mode_manual",
                    modifier = Modifier.weight(1f)
                )
                PhotoBoothModeSegment(
                    label = stringResource(R.string.photo_booth_mode_auto),
                    selected = isAutoMode,
                    enabled = enabled,
                    onClick = { onSelectAutoMode(true) },
                    testTag = "photo_booth_mode_auto",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PhotoBoothModeSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val textColor by animateColorAsState(
        targetValue = if (selected) CameraBodyDark else PolaroidPaper.copy(alpha = if (enabled) 0.80f else 0.40f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "photo_booth_segment_text"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.9.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ManualPhotoBoothProgressPill(
    shotsTaken: Int,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.68f),
        modifier = modifier
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .testTag("photo_booth_manual_progress_pill")
    ) {
        Row(
            modifier = Modifier.padding(
                start = 11.dp,
                end = if (shotsTaken > 0) 5.dp else 11.dp,
                top = 5.dp,
                bottom = 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            repeat(4) { idx ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                idx < shotsTaken -> LedAmber
                                idx == shotsTaken -> PureWhite
                                else -> Color.White.copy(alpha = 0.25f)
                            }
                        )
                )
            }
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "SHOT $shotsTaken/4",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = PureWhite,
                maxLines = 1,
                softWrap = false
            )
            if (shotsTaken > 0) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onClear)
                        .testTag("photo_booth_clear_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.photo_booth_clear_desc),
                        tint = PureWhite,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusSquareAnimation(
    indicator: FocusTapIndicator,
    onFinished: () -> Unit
) {
    val scale = remember(indicator.id) { Animatable(1.38f) }
    val alpha = remember(indicator.id) { Animatable(0f) }

    LaunchedEffect(indicator.id) {
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        alpha.animateTo(0.95f, tween(110))
        delay(560L)
        alpha.animateTo(0f, tween(260))
        onFinished()
    }

    val boxSizeDp = 64.dp
    val halfBoxPx = with(LocalDensity.current) { (boxSizeDp / 2).toPx() }

    Canvas(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (indicator.offset.x - halfBoxPx).roundToInt(),
                    y = (indicator.offset.y - halfBoxPx).roundToInt()
                )
            }
            .size(boxSizeDp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            }
            .testTag("focus_reticle_indicator")
    ) {
        val strokePx = 2.dp.toPx()
        val cornerLen = size.minDimension * 0.26f
        val color = LedAmber
        val w = size.width
        val h = size.height

        // Crisp subtle square outline + analog corner brackets
        drawRoundRect(
            color = PureWhite.copy(alpha = 0.35f),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = 1.dp.toPx())
        )
        // Top-left corner
        drawLine(color, Offset(0f, cornerLen), Offset(0f, 0f), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(color, Offset(0f, 0f), Offset(cornerLen, 0f), strokeWidth = strokePx, cap = StrokeCap.Round)
        // Top-right corner
        drawLine(color, Offset(w - cornerLen, 0f), Offset(w, 0f), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(color, Offset(w, 0f), Offset(w, cornerLen), strokeWidth = strokePx, cap = StrokeCap.Round)
        // Bottom-left corner
        drawLine(color, Offset(0f, h - cornerLen), Offset(0f, h), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(color, Offset(0f, h), Offset(cornerLen, h), strokeWidth = strokePx, cap = StrokeCap.Round)
        // Bottom-right corner
        drawLine(color, Offset(w - cornerLen, h), Offset(w, h), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(color, Offset(w, h - cornerLen), Offset(w, h), strokeWidth = strokePx, cap = StrokeCap.Round)
        // Center dot
        drawCircle(color = color.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(w / 2f, h / 2f))
    }
}

@Composable
private fun NormalModeZoomDial(
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    onZoomChange: (Float) -> Unit,
    onZoomDetentTick: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeMin = minZoomRatio.takeIf { it.isFinite() && it > 0f }?.coerceIn(0.2f, 1f) ?: 1f
    val safeMax = maxZoomRatio.takeIf { it.isFinite() && it >= safeMin }?.coerceAtMost(8f) ?: 8f
    val canZoom = safeMax > safeMin + 0.05f
    val ratioSpan = (safeMax / safeMin).coerceAtLeast(1.01f)
    val lnSpan = kotlin.math.ln(ratioSpan)
    val clampedZoom = zoomRatio.coerceIn(safeMin, safeMax)
    val normalizedZoom = if (canZoom) {
        (kotlin.math.ln((clampedZoom / safeMin).coerceIn(1f, ratioSpan)) / lnSpan).coerceIn(0f, 1f)
    } else {
        0f
    }
    val centerLabel = String.format(Locale.US, "%.1fx", clampedZoom)

    // Keep 2x step spacing balanced (~37% of dial width) so ultra-wide stops (e.g. 0.5x/0.6x) & 2.0x frame cleanly
    val trackSpanMultiplier = if (canZoom) {
        (0.37f / (kotlin.math.ln(2f) / lnSpan)).coerceIn(1.22f, 1.75f)
    } else {
        1.35f
    }

    val zoomStops = remember(safeMin, safeMax, canZoom, lnSpan) {
        if (!canZoom) {
            listOf(com.example.ui.components.DialStop(0f, String.format(Locale.US, "%.1fx", safeMin)))
        } else {
            val stops = mutableListOf<com.example.ui.components.DialStop>()
            if (safeMin < 0.94f) {
                stops += com.example.ui.components.DialStop(
                    norm = 0f,
                    label = String.format(Locale.US, "%.1fx", safeMin)
                )
            }
            val standardStops = listOf(1.0f, 1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f)
            standardStops.forEach { stop ->
                if (stop in safeMin..safeMax) {
                    val norm = (kotlin.math.ln(stop / safeMin) / lnSpan).coerceIn(0f, 1f)
                    if (stops.none { abs(it.norm - norm) < 0.07f }) {
                        stops += com.example.ui.components.DialStop(
                            norm = norm,
                            label = String.format(Locale.US, "%.1fx", stop)
                        )
                    }
                }
            }
            if (stops.none { abs(it.norm - 1f) < 0.07f }) {
                stops += com.example.ui.components.DialStop(
                    norm = 1f,
                    label = String.format(Locale.US, "%.1fx", safeMax)
                )
            }
            stops
        }
    }

    GraduatedHardwareScaleDial(
        normalizedValue = normalizedZoom,
        centerLabel = centerLabel,
        stops = zoomStops,
        accentColor = PureWhite,
        indicatorColor = LedAmber,
        trackSpanMultiplier = trackSpanMultiplier,
        clampTicksToBounds = true,
        onScrub = { newNorm ->
            if (canZoom) {
                val mappedZoom = (safeMin * kotlin.math.exp(newNorm.coerceIn(0f, 1f) * lnSpan))
                    .coerceIn(safeMin, safeMax)
                onZoomChange(mappedZoom)
                val linearNorm = ((mappedZoom - safeMin) / (safeMax - safeMin)).coerceIn(0f, 1f)
                onZoomDetentTick(linearNorm)
            }
        },
        onDoubleTap = {
            onZoomChange(1.0f.coerceIn(safeMin, safeMax))
        },
        modifier = modifier
            .testTag("zoom_tick_bar")
            .semantics {
                contentDescription = "Zoom $centerLabel"
            }
    )
}

@Composable
private fun CameraPermissionPlaceholder(onGrantClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraBodyDark)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            tint = LedAmber,
            modifier = Modifier.size(36.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.camera_permission_title),
            style = MaterialTheme.typography.titleMedium,
            color = PolaroidPaper,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.camera_permission_rationale),
            style = MaterialTheme.typography.bodyMedium,
            color = EtchedLabel,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onGrantClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = ShutterRed,
                contentColor = PureWhite
            ),
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag("grant_camera_permission_button")
        ) {
            Text(
                text = stringResource(R.string.camera_permission_grant),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun RedTactileShutterButton(
    enabled: Boolean,
    isEmpty: Boolean,
    onClick: () -> Unit,
    shutterSize: Dp = 86.dp
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val domeScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.89f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "red_shutter_scale"
    )
    val collarShadow by animateDpAsState(
        targetValue = if (isPressed && enabled) 4.dp else 10.dp,
        animationSpec = tween(durationMillis = 100),
        label = "red_shutter_collar_shadow"
    )
    val domeShadow by animateDpAsState(
        targetValue = if (isPressed && enabled) 1.dp else 5.dp,
        animationSpec = tween(durationMillis = 100),
        label = "red_shutter_dome_shadow"
    )

    // Raised tactile collar surrounding the iconic large red circular shutter button
    Box(
        modifier = Modifier
            .size(shutterSize)
            .shadow(
                elevation = collarShadow,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.22f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.60f else 0.24f),
                clip = false
            )
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(palette.shutterCollarTop, palette.shutterCollarBottom)))
            .border(
                width = 1.5.dp,
                color = if (palette.isDark) Color(0xFF4F535C) else palette.cameraButtonBorder,
                shape = CircleShape
            )
            .padding(if (palette.isDark) 5.dp else 6.dp)
            .then(
                if (palette.isDark) {
                    Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0C0D0F))
                        .padding(2.dp)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        // Iconic concentric-ridged red circular shutter dome matching the tactile Polaroid mockup
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(domeScale)
                .shadow(
                    elevation = domeShadow,
                    shape = CircleShape,
                    ambientColor = ShutterRed.copy(alpha = 0.38f),
                    spotColor = Color.Black.copy(alpha = 0.30f)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = when {
                            isEmpty -> listOf(Color(0xFF7D7B78), Color(0xFF5A5855))
                            isPressed -> listOf(ShutterRedPressed, Color(0xFF8F1E16))
                            else -> listOf(Color(0xFFEA463B), ShutterRed, Color(0xFFB3251C))
                        }
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.18f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!isEmpty) {
                // Machined concentric grooves etched across the red shutter dome
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension / 2f
                    val ringFractions = listOf(0.84f, 0.72f, 0.60f, 0.48f, 0.36f)
                    ringFractions.forEach { frac ->
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.22f),
                            radius = maxR * frac,
                            center = center,
                            style = Stroke(width = 1.35.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.12f),
                            radius = maxR * frac - 1.2.dp.toPx(),
                            center = center,
                            style = Stroke(width = 0.7.dp.toPx())
                        )
                    }
                }
            } else {
                Text(
                    text = "LOAD",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Ejection & Developing Screen:
 * - Top white rounded header with "Back to camera"
 * - Dark charcoal (#1E1E20) background with a horizontal ejection slot at top
 * - Polaroid print slides down out of the slot starting milky/washed-out and clearing
 * - "Shake to develop faster" text below while developing, and Delete / Share / Save buttons once ready
 */
@Composable
private fun EjectionDevelopScreen(
    state: EjectedPrintState,
    recycleBinEnabled: Boolean,
    recycleBinRetentionDays: Int,
    onBackToCamera: () -> Unit,
    onSavePrintToDevice: () -> Unit,
    onSharePrint: () -> Unit,
    onDeletePrint: () -> Unit
) {
    BackHandler(onBack = onBackToCamera)

    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 92.dp.toPx() }
    val dismissDragY = remember(state.sessionKey) { Animatable(0f) }

    val ejectProgress = remember(state.sessionKey) { Animatable(0f) }
    val ejectSettleScale = remember(state.sessionKey) { Animatable(0.94f) }
    LaunchedEffect(state.sessionKey) {
        // Realistic motorized roller ejection: quick initial motor grab -> steady feed -> soft roller stop
        launch {
            ejectProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 920,
                    easing = CubicBezierEasing(0.18f, 0.88f, 0.24f, 1.0f)
                )
            )
        }
        launch {
            ejectSettleScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 260f
                )
            )
        }
    }

    val shakeWobble = remember { Animatable(0f) }
    LaunchedEffect(state.shakePulseCount) {
        if (state.shakePulseCount > 0) {
            shakeWobble.animateTo(3.0f, tween(55, easing = FastOutSlowInEasing))
            shakeWobble.animateTo(-2.4f, tween(65, easing = FastOutSlowInEasing))
            shakeWobble.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    val isFullyDeveloped = state.developmentProgress >= 0.995f && !state.isProcessingGpu
    val smoothProgress by animateFloatAsState(
        targetValue = state.developmentProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "eject_dev_progress"
    )
    val percent = (smoothProgress * 100f).roundToInt().coerceIn(0, 100)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .pointerInput(state.sessionKey) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        val next = (dismissDragY.value + dragAmount).coerceAtLeast(0f)
                        if (next > 0f) {
                            change.consume()
                            coroutineScope.launch {
                                dismissDragY.snapTo(next)
                            }
                        }
                    },
                    onDragEnd = {
                        if (dismissDragY.value >= dismissThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBackToCamera()
                        } else {
                            coroutineScope.launch {
                                dismissDragY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            dismissDragY.animateTo(0f, spring())
                        }
                    }
                )
            }
            .testTag("ejection_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        // Top rounded header with "Back to camera"
        Surface(
            color = palette.headerSurface,
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onBackToCamera)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("ejection_done_button"),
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
                        color = palette.headerText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Dark charcoal (#1E1E20) ejection bay with horizontal slot at top; responds smoothly to swipe-down dismiss
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .graphicsLayer {
                    val drag = dismissDragY.value
                    translationY = drag * 0.65f
                    val progress = (drag / 560f).coerceIn(0f, 0.35f)
                    scaleX = 1f - progress * 0.22f
                    scaleY = 1f - progress * 0.22f
                    alpha = 1f - progress * 0.9f
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Horizontal ejection slot with recessed mechanical lip
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(PolaroidSlotBlack)
                    .border(1.5.dp, CameraBezel, RoundedCornerShape(50))
            )

            // Slot-clipped bay so the Polaroid physically slides out from inside the ejection slot
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val printFormat = state.print.resolvedAspectFormat
                val maxCardW = minOf(maxWidth * 0.92f, 360.dp)
                val heightBoundW = maxHeight * printFormat.frameAspectRatio
                val fittedW = minOf(maxCardW, heightBoundW)

                val containerHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
                val travelPx = (containerHeightPx * 0.95f).coerceAtLeast(360f)
                val slideOffsetY = ((1f - ejectProgress.value) * -travelPx).roundToInt()
                val entranceTilt = (1f - ejectProgress.value) * -1.4f
                val cardAlpha = (0.35f + ejectProgress.value * 0.65f).coerceIn(0f, 1f)

                PolaroidPrintCard(
                    imagePath = state.print.imagePath,
                    filmPackName = state.print.filmPackName,
                    createdAt = state.print.createdAt,
                    developmentProgress = state.developmentProgress,
                    aspectFormat = printFormat,
                    pendingBitmap = state.pendingBitmap,
                    modifier = Modifier
                        .width(fittedW)
                        .offset { IntOffset(0, slideOffsetY) }
                        .graphicsLayer {
                            rotationZ = shakeWobble.value + entranceTilt
                            scaleX = ejectSettleScale.value
                            scaleY = ejectSettleScale.value
                            alpha = cardAlpha
                        }
                )

                // Soft under-slot emergence shadow that fades as the print clears the rollers
                val slotShadowAlpha = ((1f - ejectProgress.value) * 0.55f + 0.12f).coerceIn(0f, 0.67f)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.92f)
                        .height(18.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    colorScheme.background.copy(alpha = slotShadowAlpha),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            // Smooth crossfade + rise from "Shake to develop faster" into Delete / Share / Save
            AnimatedContent(
                targetState = isFullyDeveloped,
                transitionSpec = {
                    (fadeIn(tween(320, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
                        (fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 5 })
                },
                label = "eject_bottom_controls",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
            ) { developed ->
                if (!developed) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = palette.accentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.developing_hint)} · $percent%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onBackground,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LinearProgressIndicator(
                            progress = { smoothProgress },
                            color = palette.accentAmber,
                            trackColor = colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(4.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                } else {
                    PrintActionButtonsRow(
                        onDelete = { showDeleteConfirm = true },
                        onShare = onSharePrint,
                        onSave = onSavePrintToDevice
                    )
                }
            }
        }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(
                        if (recycleBinEnabled) R.string.delete_confirm_title
                        else R.string.permanent_delete_confirm_title
                    )
                )
            },
            text = {
                Text(
                    text = if (recycleBinEnabled) {
                        stringResource(R.string.delete_confirm_message_dynamic, recycleBinRetentionDays)
                    } else {
                        stringResource(R.string.permanent_delete_confirm_message)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePrint()
                    },
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(
                        text = stringResource(
                            if (recycleBinEnabled) R.string.delete_confirm_action
                            else R.string.action_delete_permanently
                        ),
                        color = ShutterRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(text = stringResource(R.string.cancel), color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
