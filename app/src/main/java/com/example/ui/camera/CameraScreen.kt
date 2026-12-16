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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.example.ui.components.LiquidGlassBackdropContainer
import com.example.ui.components.LiquidGlassCircleButton
import com.example.ui.components.PackReloadDialog
import com.example.ui.components.PolaroidPrintCard
import com.example.ui.components.PrintActionButtonsRow
import com.example.ui.components.ProCoreControlStrip
import com.example.ui.components.ProToolsBottomSheet
import com.example.ui.components.ProTopBarHistogram
import com.example.ui.components.ProViewfinderOverlays
import com.example.ui.components.SevenSegmentLedCounter
import com.example.ui.components.TactileRidgedMetallicDialWheel
import com.example.ui.components.retCamLiquidGlass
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
import com.example.ui.theme.PolaroidSlotBlack
import com.example.ui.theme.PureWhite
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

    // Hardware Electronic Spirit Level (pitch & roll) active only when enabled in Pro Mode
    val spiritLevelActive = uiState.proModeEnabled && uiState.proSettings.showSpiritLevel && !isReviewVisible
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

                // Zone 1: Tactile Top Header Bar (balanced 3-slot Row so RETCAM and Histogram NEVER overlap on any screen size)
                LiquidGlassBackdropContainer(
                    backgroundColor = palette.headerSurface,
                    isDark = palette.isDark,
                    showAmbientSheen = false,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val headerHPad = if (isNarrowWidth) 10.dp else 14.dp
                    val headerVPad = if (isCompactHeight) 7.dp else 10.dp
                    val histogramW = when {
                        isVeryNarrow -> 46.dp
                        isNarrowWidth -> 54.dp
                        screenMaxWidth < 405.dp -> 64.dp
                        else -> 72.dp
                    }
                    val histogramH = if (isNarrowWidth) 34.dp else 38.dp
                    val settingsTouchSize = if (isNarrowWidth) 38.dp else 44.dp
                    val wordmarkMaxW = when {
                        isVeryNarrow -> 96.dp
                        isNarrowWidth -> 114.dp
                        else -> 144.dp
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = if (isCompactHeight) 56.dp else 64.dp)
                                .padding(horizontal = headerHPad, vertical = headerVPad),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left slot (equal weight to right slot so center wordmark stays dead-center)
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                // Pro Mode: compact capture format (JPG / RAW) & Custom Presets (C1 / C2)
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = uiState.proModeEnabled,
                                    enter = fadeIn(tween(150)) + expandVertically(tween(160), expandFrom = Alignment.CenterVertically),
                                    exit = fadeOut(tween(120)) + shrinkVertically(tween(140), shrinkTowards = Alignment.CenterVertically)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        // Compact Capture format chip (JPG / RAW) with spring animations
                                        val isRawFormat = uiState.proSettings.captureFormat == ProCaptureFormat.RAW_DNG
                                        val formatInteraction = remember { MutableInteractionSource() }
                                        val formatPressed by formatInteraction.collectIsPressedAsState()
                                        val formatScale by animateFloatAsState(
                                            targetValue = if (formatPressed) 0.92f else 1f,
                                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                                            label = "pro_format_chip_scale"
                                        )
                                        val formatBg by animateColorAsState(
                                            targetValue = if (isRawFormat) palette.accentAmber.copy(alpha = 0.16f) else Color.Transparent,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            label = "pro_format_chip_bg"
                                        )
                                        val formatBorder by animateColorAsState(
                                            targetValue = if (isRawFormat) palette.accentAmber else palette.cameraBodyText.copy(alpha = 0.78f),
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            label = "pro_format_chip_border"
                                        )
                                        val formatTextColor by animateColorAsState(
                                            targetValue = if (isRawFormat) palette.accentAmber else palette.cameraBodyText,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            label = "pro_format_chip_text"
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .graphicsLayer {
                                                    scaleX = formatScale
                                                    scaleY = formatScale
                                                }
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(formatBg)
                                                .border(
                                                    width = 1.15.dp,
                                                    color = formatBorder,
                                                    shape = RoundedCornerShape(7.dp)
                                                )
                                                .clickable(
                                                    interactionSource = formatInteraction,
                                                    indication = null,
                                                    role = Role.Button
                                                ) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundEngine.playSwitchClick(pitch = 1.04f)
                                                    viewModel.cycleCaptureFormat()
                                                }
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                                .testTag("pro_format_chip")
                                        ) {
                                            AnimatedContent(
                                                targetState = uiState.proSettings.captureFormat.label,
                                                transitionSpec = {
                                                    (fadeIn(tween(140)) + scaleIn(
                                                        initialScale = 0.88f,
                                                        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
                                                    )) togetherWith (fadeOut(tween(100)) + scaleOut(targetScale = 0.88f))
                                                },
                                                label = "pro_format_label_transition"
                                            ) { fmtLabel ->
                                                Text(
                                                    text = fmtLabel,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.4.sp,
                                                    color = formatTextColor,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }

                                        // C1 / C2 custom preset chips (tap to load, long-press to save)
                                        Row(horizontalArrangement = Arrangement.spacedBy(if (isNarrowWidth) 4.dp else 5.dp)) {
                                            TopBarPresetPill(
                                                label = "C1",
                                                hasSaved = uiState.hasPresetC1,
                                                onTap = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundEngine.playSwitchClick(pitch = 0.98f)
                                                    viewModel.loadProPreset(1)
                                                },
                                                onLongPress = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    soundEngine.playSwitchClick(pitch = 1.12f)
                                                    viewModel.saveProPreset(1)
                                                },
                                                testTag = "pro_top_preset_c1"
                                            )
                                            TopBarPresetPill(
                                                label = "C2",
                                                hasSaved = uiState.hasPresetC2,
                                                onTap = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    soundEngine.playSwitchClick(pitch = 0.98f)
                                                    viewModel.loadProPreset(2)
                                                },
                                                onLongPress = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    soundEngine.playSwitchClick(pitch = 1.12f)
                                                    viewModel.saveProPreset(2)
                                                },
                                                testTag = "pro_top_preset_c2"
                                            )
                                        }
                                    }
                                }
                            }

                            // Center slot: Custom RETCAM retro wordmark + tactile PRO toggle pill directly below
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                val wordmarkHeight = when {
                                    isVeryNarrow -> 15.dp
                                    isNarrowWidth -> 17.dp
                                    else -> 19.dp
                                }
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

                            // Right slot (equal weight to left slot): Live Histogram (in Pro Mode) + Settings gear icon
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(if (isNarrowWidth) 2.dp else 4.dp)
                                ) {
                                    AnimatedVisibility(
                                        visible = uiState.proModeEnabled,
                                        enter = fadeIn(tween(150)) + expandVertically(tween(160), expandFrom = Alignment.CenterVertically),
                                        exit = fadeOut(tween(120)) + shrinkVertically(tween(140), shrinkTowards = Alignment.CenterVertically)
                                    ) {
                                        ProTopBarHistogram(
                                            data = uiState.histogramData,
                                            mode = uiState.proSettings.histogramMode,
                                            width = histogramW,
                                            height = histogramH,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.cycleHistogramMode()
                                            }
                                        )
                                    }

                                    LiquidGlassCircleButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            soundEngine.playSwitchClick()
                                            viewModel.openSettingsDialog()
                                        },
                                        size = settingsTouchSize,
                                        shadowRadius = 8.dp,
                                        modifier = Modifier.testTag("camera_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = stringResource(R.string.settings_button_desc),
                                            tint = palette.cameraBodyText.copy(alpha = 0.88f),
                                            modifier = Modifier.size(if (isVeryNarrow) 20.dp else 22.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (palette.isDark) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color(0xFF2D3036))
                            )
                        }
                    }
                }

                // Zone 2: Full-Width Matte Dark Charcoal (#1E1E20 Light / #121315 Dark) Viewfinder & Control Bay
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(palette.viewfinderBay)
                        .padding(
                            top = if (isCompactHeight) 6.dp else 10.dp,
                            bottom = if (isCompactHeight) 6.dp else 10.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                // Matte Dark Charcoal Margin Row Above Viewfinder:
                // Active film stock label + Aspect Ratio badge (and Photo Booth MANUAL/AUTO toggle when active)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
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
                            .padding(horizontal = 6.dp, vertical = 2.dp)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (pack.isPhotoBooth) LedAmber else ShutterRed)
                                )
                                Text(
                                    text = if (pack.isPhotoBooth) {
                                        "PHOTO BOOTH"
                                    } else {
                                        pack.name.uppercase(Locale.US)
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 1.1.sp,
                                    color = PolaroidPaper.copy(alpha = 0.90f),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Aspect Ratio Indicator cleanly seated in the matte dark charcoal (#1E1E20) margin
                    ViewfinderMarginAspectPill(
                        label = if (uiState.selectedFilmPack.isPhotoBooth) {
                            "1×4"
                        } else {
                            uiState.aspectFormat.shortLabel
                        },
                        isHighlighted = uiState.showFormatBadge,
                        enabled = !uiState.selectedFilmPack.isPhotoBooth &&
                            !uiState.isCapturing &&
                            uiState.photoBoothSequence == null,
                        onClick = {
                            if (!uiState.selectedFilmPack.isPhotoBooth) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEngine.playSwitchClick(pitch = 0.96f)
                                viewModel.cycleAspectFormat()
                            }
                        }
                    )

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

                // Live Rounded-Square Viewfinder centered inside the matte charcoal bay
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isNarrowWidth) 14.dp else 20.dp,
                            vertical = if (isCompactHeight) 3.dp else 6.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val maxAllowedWidth = minOf(maxWidth, 390.dp)
                    val heightBoundWidth = maxHeight * animatedAspectRatio
                    val targetWidth = minOf(maxAllowedWidth, heightBoundWidth)
                    val targetHeight = targetWidth / animatedAspectRatio

                    RoundedSquareViewfinder(
                        hasCameraPermission = hasCameraPermission,
                        flashMode = uiState.flashMode,
                        showFlashBadge = uiState.showFlashBadge,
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
                        shutterFlashVisible = uiState.shutterFlashVisible,
                        proModeEnabled = uiState.proModeEnabled,
                        proSettings = uiState.proSettings,
                        proCapabilities = uiState.proCapabilities,
                        levelOrientation = uiState.levelOrientation,
                        focusLoupeActive = uiState.isMfDragging,
                        proAutomationState = uiState.proAutomationState,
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

                // Normal Mode (PRO OFF): Compact ridged metallic zoom dial wheel seated in the
                // matte dark charcoal (#1E1E20) margin directly below the live viewfinder
                AnimatedVisibility(
                    visible = hasCameraPermission &&
                        !uiState.proModeEnabled &&
                        uiState.photoBoothSequence == null &&
                        uiState.filmSwapAnimation == null,
                    enter = fadeIn(tween(150)) + expandVertically(tween(160), expandFrom = Alignment.Bottom),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(140), shrinkTowards = Alignment.Bottom),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ViewfinderZoomTickBar(
                        zoomRatio = uiState.zoomRatio,
                        onZoomChange = { zoom -> viewModel.setZoomRatio(zoom) },
                        onZoomDetentTick = { normZoom ->
                            soundEngine.playZoomDetentTick(normZoom)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp, bottom = if (isCompactHeight) 6.dp else 10.dp)
                    )
                }

                // Pro Mode (PRO ON): 5 Core Controls (ISO, SHUTTER, EV, MF, WB) + Fine Horizontal Tick-Slider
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
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Zone 3: Tactile Vintage Beige/Cream or Textured Dark Gunmetal/Leatherette Bottom Camera Body
            val deckHPad = if (isVeryNarrow) 10.dp else if (isNarrowWidth) 12.dp else 16.dp
            val deckTopPad = if (isCompactHeight) 6.dp else 8.dp
            val deckBottomPad = if (isCompactHeight) 6.dp else 10.dp
            val galleryCardSize = if (isCompactHeight) 38.dp else 42.dp
            val ledCounterSize = if (isVeryNarrow || isCompactHeight) 44.dp else 50.dp
            val sideButtonSize = when {
                isVeryNarrow -> 42.dp
                isNarrowWidth -> 46.dp
                else -> 50.dp
            }
            val sideWellSize = sideButtonSize + 6.dp
            val shutterButtonSize = when {
                isVeryNarrow -> 72.dp
                isNarrowWidth || isCompactHeight -> 78.dp
                else -> 86.dp
            }
            val leftRecessDropDp = deckTopPad + galleryCardSize + 10.dp

            LiquidGlassBackdropContainer(
                backgroundColor = palette.cameraBody,
                isDark = palette.isDark,
                showAmbientSheen = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.cameraBody, palette.cameraBodyLower)
                        )
                    )
            ) {
                // Subtle dark matte leatherette micro-grain & top casing edge catchlight in Dark Mode
                if (palette.isDark) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        // Crisp top bevel edge separating gunmetal deck from deep black viewfinder bay
                        drawLine(
                            color = Color.White.copy(alpha = 0.10f),
                            start = Offset(0f, 0.5f),
                            end = Offset(size.width, 0.5f),
                            strokeWidth = 1.dp.toPx()
                        )
                        // Deterministic fine matte leatherette grain stipple
                        val stepPx = 7.dp.toPx()
                        val dotRadius = 0.75.dp.toPx()
                        val cols = (size.width / stepPx).toInt()
                        val rows = (size.height / stepPx).toInt()
                        var seed = 1337
                        for (r in 0..rows) {
                            val yBase = r * stepPx
                            for (c in 0..cols) {
                                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                                val jitterX = ((seed shr 16) and 0x7) * 0.6f
                                val jitterY = ((seed shr 19) and 0x7) * 0.6f
                                val isLightSpeck = (seed and 1) == 0
                                val alpha = if (isLightSpeck) 0.026f else 0.055f
                                drawCircle(
                                    color = if (isLightSpeck) Color.White.copy(alpha = alpha)
                                    else Color.Black.copy(alpha = alpha),
                                    radius = dotRadius,
                                    center = Offset(c * stepPx + jitterX, yBase + jitterY)
                                )
                            }
                        }
                    }
                }

                // Authentic Polaroid molded casing seam lines framing Gallery shortcut cleanly without ever slicing through it
                val seamShadow = palette.seamShadow
                val seamHighlight = palette.seamHighlight
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(leftRecessDropDp + 8.dp)
                        .align(Alignment.TopCenter)
                ) {
                    val w = size.width
                    val seamW = if (palette.isDark) 1.5.dp.toPx() else 1.25.dp.toPx()
                    val bevelOffset = 1.1.dp.toPx()
                    val minLeftClearance = (deckHPad + 4.dp + galleryCardSize + 20.dp).toPx()
                    val leftBoxEnd = maxOf(w * 0.29f, minLeftClearance).coerceAtMost(w * 0.42f)
                    val maxRightDivider = w - (deckHPad + 4.dp + ledCounterSize + 18.dp).toPx()
                    val rightDivX = minOf(w * 0.71f, maxRightDivider).coerceAtLeast(leftBoxEnd + 24.dp.toPx())
                    val upperStepY = (deckTopPad + ledCounterSize * 0.56f).toPx()
                    val leftDropY = leftRecessDropDp.toPx()

                    // Subtle bevel catchlight edge next to the molded groove
                    drawLine(seamHighlight, Offset(0f, leftDropY + bevelOffset), Offset(leftBoxEnd - 12f, leftDropY + bevelOffset), 0.9.dp.toPx())
                    drawLine(seamHighlight, Offset(leftBoxEnd + bevelOffset, 0f), Offset(leftBoxEnd + bevelOffset, leftDropY - 12f), 0.9.dp.toPx())
                    drawLine(seamHighlight, Offset(leftBoxEnd, upperStepY + bevelOffset), Offset(w, upperStepY + bevelOffset), 0.9.dp.toPx())
                    drawLine(seamHighlight, Offset(rightDivX + bevelOffset, 0f), Offset(rightDivX + bevelOffset, upperStepY), 0.9.dp.toPx())

                    // Primary engraved molded casing seam
                    drawLine(seamShadow, Offset(0f, leftDropY), Offset(leftBoxEnd - 12f, leftDropY), seamW)
                    drawLine(seamShadow, Offset(leftBoxEnd, 0f), Offset(leftBoxEnd, leftDropY - 12f), seamW)
                    drawArc(
                        color = seamShadow,
                        startAngle = 0f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(leftBoxEnd - 24f, leftDropY - 24f),
                        size = Size(24f, 24f),
                        style = Stroke(width = seamW)
                    )
                    // Center-to-right seam line & vertical divider
                    drawLine(seamShadow, Offset(leftBoxEnd, upperStepY), Offset(w, upperStepY), seamW)
                    drawLine(seamShadow, Offset(rightDivX, 0f), Offset(rightDivX, upperStepY), seamW)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = deckHPad)
                        .padding(top = deckTopPad, bottom = deckBottomPad),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Upper deck row: Gallery shortcut (top-left, nestled cleanly inside seam recess) + 7-segment SHOTS counter (top-right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        GalleryCompactShortcut(
                            latestPrint = uiState.latestPrint,
                            totalPrintsCount = uiState.totalPrintsCount,
                            cardSize = galleryCardSize,
                            onClick = onOpenGallery
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            SevenSegmentLedCounter(
                                count = uiState.remainingShots,
                                flickerTriggerId = uiState.ledFlickerTriggerId,
                                contentDesc = stringResource(R.string.shot_counter_desc),
                                counterSize = ledCounterSize,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 0.94f)
                                    viewModel.openReloadDialog()
                                }
                            )
                            Text(
                                text = stringResource(R.string.camera_label_shots),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isVeryNarrow) 8.5.sp else 9.5.sp,
                                letterSpacing = 0.8.sp,
                                color = palette.cameraBodyText.copy(alpha = 0.85f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 6.dp))

                    // Main Control Row: FLASH | ASPECT | [LARGE RED RIDGED SHUTTER] | FILM | FLIP
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 430.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (flashIcon, flashActive) = when (uiState.flashMode) {
                            FlashMode.AUTO -> Icons.Rounded.FlashAuto to true
                            FlashMode.ON -> Icons.Rounded.Bolt to true
                            FlashMode.OFF -> Icons.Rounded.FlashOff to false
                        }
                        LabeledTactileButton(
                            label = stringResource(R.string.camera_label_flash),
                            compact = isVeryNarrow
                        ) {
                            TactileWhiteCircleButton(
                                icon = flashIcon,
                                contentDescription = stringResource(R.string.flash_mode_desc),
                                iconTint = if (uiState.flashMode == FlashMode.ON) palette.accentAmber
                                else if (flashActive) palette.cameraButtonIcon
                                else palette.cameraBodyMuted,
                                buttonSize = sideButtonSize,
                                wellSize = sideWellSize,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 1.05f)
                                    viewModel.toggleFlashMode()
                                },
                                testTag = "flash_toggle_button"
                            )
                        }

                        LabeledTactileButton(
                            label = stringResource(R.string.camera_label_aspect),
                            compact = isVeryNarrow
                        ) {
                            AspectFormatCircleButton(
                                aspectFormat = uiState.aspectFormat,
                                enabled = !uiState.selectedFilmPack.isPhotoBooth,
                                isPhotoBoothLocked = uiState.selectedFilmPack.isPhotoBooth,
                                buttonSize = sideButtonSize,
                                wellSize = sideWellSize,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 0.96f)
                                    viewModel.cycleAspectFormat()
                                }
                            )
                        }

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

                        LabeledTactileButton(
                            label = stringResource(R.string.camera_label_film),
                            compact = isVeryNarrow
                        ) {
                            FilmFrameCircleButton(
                                contentDescription = stringResource(R.string.film_pack_selector_desc),
                                buttonSize = sideButtonSize,
                                wellSize = sideWellSize,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 1.0f)
                                    viewModel.openFilmPackSheet()
                                }
                            )
                        }

                        LabeledTactileButton(
                            label = stringResource(R.string.camera_label_flip),
                            compact = isVeryNarrow
                        ) {
                            TactileWhiteCircleButton(
                                icon = Icons.Rounded.Sync,
                                contentDescription = stringResource(R.string.switch_camera_desc),
                                iconTint = palette.cameraButtonIcon,
                                buttonSize = sideButtonSize,
                                wellSize = sideWellSize,
                                onClick = {
                                    triggerCameraFlip(HapticFeedbackType.TextHandleMove)
                                },
                                testTag = "switch_camera_button"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))

                    // Engraved analog footer: horizontal hairlines flanking "ANALOG ENGINE / INSTANT RETRO"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(palette.seamShadow)
                            )
                            if (palette.isDark) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.8.dp)
                                        .background(palette.seamHighlight)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.camera_footer_analog_engine),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = if (isVeryNarrow) 8.5.sp else 9.5.sp,
                            letterSpacing = if (isVeryNarrow) 0.7.sp else 1.2.sp,
                            color = palette.cameraBodyMuted.copy(alpha = 0.85f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(palette.seamShadow)
                            )
                            if (palette.isDark) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.8.dp)
                                        .background(palette.seamHighlight)
                                )
                            }
                        }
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
            isSoundMuted = uiState.isSoundMuted,
            actionPopupsEnabled = uiState.actionPopupsEnabled,
            recycleBinEnabled = uiState.recycleBinEnabled,
            recycleBinRetentionDays = uiState.recycleBinRetentionDays,
            allFilmPacks = uiState.allFilmPacks,
            hiddenFilmPackIds = uiState.hiddenFilmPackIds,
            onSelectThemeMode = { mode ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                soundEngine.playSwitchClick()
                viewModel.setThemeMode(mode)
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
            enabled -> palette.settingsAccent.copy(alpha = 0.88f)
            palette.isDark -> Color(0xFF2C2E35).copy(alpha = 0.70f)
            else -> Color(0xFFFDFCFA).copy(alpha = 0.74f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_pill_tint"
    )
    val textColor by animateColorAsState(
        targetValue = if (enabled) PureWhite else palette.cameraBodyMuted,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_pill_text"
    )
    val ledDotColor by animateColorAsState(
        targetValue = when {
            enabled -> PureWhite
            palette.isDark -> Color(0xFF8C909C)
            else -> palette.cameraBodyMuted.copy(alpha = 0.56f)
        },
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "pro_pill_dot_color"
    )
    val ledDotScale by animateFloatAsState(
        targetValue = if (enabled) 1.08f else 0.92f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "pro_pill_dot_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .semantics { contentDescription = toggleDesc }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .retCamLiquidGlass(
                shape = CircleShape,
                tint = pillTint,
                isDark = if (enabled) false else palette.isDark,
                accentRimColor = if (enabled) palette.settingsAccent else null,
                blurRadius = 12.dp,
                refractionHeight = 7.dp,
                refractionAmount = 14.dp,
                shadowRadius = if (enabled) 9.dp else 7.dp,
                shadowAlpha = if (enabled) 0.24f else if (palette.isDark) 0.34f else 0.11f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 5.dp)
            .testTag("pro_mode_toggle_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        scaleX = ledDotScale
                        scaleY = ledDotScale
                    }
                    .clip(CircleShape)
                    .background(ledDotColor)
            )
            Text(
                text = stringResource(R.string.pro_mode_label),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopBarPresetPill(
    label: String,
    hasSaved: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    testTag: String
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "preset_pill_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (hasSaved) palette.accentAmber.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "preset_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (hasSaved) palette.accentAmber else palette.cameraBodyText.copy(alpha = 0.72f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "preset_pill_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (hasSaved) palette.accentAmber else palette.cameraBodyText,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "preset_pill_text"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(
                width = 1.1.dp,
                color = borderColor,
                shape = RoundedCornerShape(50)
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(horizontal = 9.dp, vertical = 2.5.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun LabeledTactileButton(
    label: String,
    compact: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = LocalRetCamPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
    ) {
        content()
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 8.5.sp else 9.5.sp,
            letterSpacing = if (compact) 0.3.sp else 0.6.sp,
            color = palette.cameraBodyText.copy(alpha = 0.85f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FilmFrameCircleButton(
    contentDescription: String,
    onClick: () -> Unit,
    buttonSize: Dp = 50.dp,
    wellSize: Dp = 56.dp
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
        label = "film_button_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 6.dp,
        animationSpec = tween(durationMillis = 100),
        label = "film_button_shadow"
    )
    val iconColor = palette.cameraButtonIcon
    val glassTint = if (palette.isDark) {
        Color(0xFF2B2D33).copy(alpha = 0.72f)
    } else {
        Color(0xFFFDFCFA).copy(alpha = 0.76f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = if (palette.isDark) {
            Modifier
                .size(wellSize)
                .clip(CircleShape)
                .background(palette.buttonWell)
                .border(1.dp, Color(0xFF3A3D44), CircleShape)
        } else {
            Modifier
        }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .scale(scale)
                .retCamLiquidGlass(
                    shape = CircleShape,
                    tint = glassTint,
                    isDark = palette.isDark,
                    blurRadius = 12.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp,
                    shadowRadius = shadowDp + 2.dp,
                    shadowAlpha = if (palette.isDark) 0.36f else 0.14f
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
            // Crisp Polaroid instant print silhouette icon matching the mockup's FILM button
            Canvas(modifier = Modifier.size(buttonSize * 0.40f)) {
                val strokeW = 1.9.dp.toPx()
                val w = size.width
                val h = size.height
                drawRoundRect(
                    color = iconColor,
                    topLeft = Offset(1.5f, 0.5f),
                    size = Size(w - 3f, h - 1f),
                    cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                    style = Stroke(width = strokeW)
                )
                drawRect(
                    color = iconColor,
                    topLeft = Offset(w * 0.22f, h * 0.16f),
                    size = Size(w * 0.56f, h * 0.48f),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun GalleryCompactShortcut(
    latestPrint: PrintEntity?,
    totalPrintsCount: Int,
    onClick: () -> Unit,
    cardSize: Dp = 42.dp
) {
    val context = LocalContext.current
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "gallery_compact_scale"
    )

    Box(
        modifier = Modifier
            .size(width = cardSize + 10.dp, height = cardSize + 4.dp)
            .scale(scale)
            .testTag("gallery_shortcut_button"),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(cardSize)
                .shadow(3.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(palette.cameraButtonTop)
                .border(1.dp, palette.cameraButtonBorder, RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(palette.cameraBody),
                contentAlignment = Alignment.Center
            ) {
                if (latestPrint != null) {
                    val thumbRequest = remember(latestPrint.imagePath) {
                        ImageRequest.Builder(context)
                            .data(File(latestPrint.imagePath))
                            .size(160)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = stringResource(R.string.gallery_shortcut_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = stringResource(R.string.gallery_shortcut_desc),
                        tint = palette.cameraBodyMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = totalPrintsCount > 0,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.65f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.65f),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (palette.isDark) PolaroidPaper else CameraBodyDark)
                    .border(1.5.dp, palette.cameraBody, CircleShape)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = totalPrintsCount.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) CameraBodyDark else PureWhite,
                    maxLines = 1,
                    softWrap = false
                )
            }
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
    isPhotoBooth: Boolean,
    photoBoothAutoMode: Boolean,
    manualPhotoBoothShotsTaken: Int,
    onClearManualPhotoBooth: () -> Unit,
    photoBoothSequence: PhotoBoothSequenceState?,
    filmSwapAnimation: FilmSwapAnimationState?,
    zoomRatio: Float,
    shutterFlashVisible: Boolean,
    proModeEnabled: Boolean,
    proSettings: ProSettings,
    proCapabilities: CameraHardwareCapabilities,
    levelOrientation: LevelOrientation,
    focusLoupeActive: Boolean,
    proAutomationState: ProAutomationState?,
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

            // Thin white inner frame-line guide adapting to the live aspect ratio (Normal Mode only)
            if (!proModeEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val inset = size.minDimension * 0.055f
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.72f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2f, size.height - inset * 2f),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 1.6f)
                    )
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
                            var lastHapticTick = ((workingZoom - 1f) * 4f).roundToInt()
                            var activePinch = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) break
                                if (pressedCount >= 2 && !latestIsCountingDown) {
                                    if (!activePinch) {
                                        activePinch = true
                                        workingZoom = latestZoom
                                        lastHapticTick = ((workingZoom - 1f) * 4f).roundToInt()
                                    }
                                    val zoomChange = event.calculateZoom()
                                    if (abs(zoomChange - 1f) > 0.004f) {
                                        workingZoom = (workingZoom * zoomChange).coerceIn(1f, 8f)
                                        val tick = ((workingZoom - 1f) * 4f).roundToInt()
                                        if (tick != lastHapticTick) {
                                            lastHapticTick = tick
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnZoomDetentTick(((workingZoom - 1f) / 7f).coerceIn(0f, 1f))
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

            // Live Pro Mode HUD Overlays (Guides, Green Spirit Level, AF-S / mm badges, AEB/Interval)
            AnimatedVisibility(
                visible = proModeEnabled && photoBoothSequence == null && filmSwapAnimation == null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                ProViewfinderOverlays(
                    zoomRatio = zoomRatio,
                    proSettings = proSettings,
                    capabilities = proCapabilities,
                    levelOrientation = levelOrientation,
                    focusLoupeActive = focusLoupeActive,
                    automationState = proAutomationState,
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
private fun ViewfinderZoomTickBar(
    zoomRatio: Float,
    onZoomChange: (Float) -> Unit,
    onZoomDetentTick: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var wheelPhase by remember { mutableFloatStateOf(0f) }
    var lastObservedZoom by remember { mutableFloatStateOf(zoomRatio) }

    // Keep the metallic ridges visually spinning in sync when pinch-to-zoom changes zoom externally
    LaunchedEffect(zoomRatio) {
        val delta = zoomRatio - lastObservedZoom
        if (abs(delta) > 0.002f) {
            wheelPhase += delta * 1.15f
            lastObservedZoom = zoomRatio
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Left fixed-width magnification readout pill keeps the metallic dial optically centered
        Box(
            modifier = Modifier.width(48.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.45f),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Text(
                    text = String.format(Locale.US, "%.1fx", zoomRatio),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .padding(horizontal = 7.dp, vertical = 2.5.dp)
                        .testTag("zoom_ratio_readout")
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Compact tactile 3D knurled/ridged metallic dial wheel (28.dp tall) below the viewfinder
        TactileRidgedMetallicDialWheel(
            value = zoomRatio,
            range = 1.0f..8.0f,
            defaultValue = 1.0f,
            detentStep = 0.25f,
            wheelPhase = wheelPhase,
            onWheelPhaseChange = { wheelPhase = it },
            onValueChange = { nextZoom ->
                lastObservedZoom = nextZoom
                onZoomChange(nextZoom)
            },
            onDetentTick = onZoomDetentTick,
            compact = true,
            modifier = Modifier
                .widthIn(max = 200.dp)
                .weight(1f, fill = false)
                .height(28.dp)
                .testTag("zoom_tick_bar")
        )

        Spacer(modifier = Modifier.width(10.dp))

        // Right balanced label slot keeps the dial centered beneath the viewfinder
        Box(
            modifier = Modifier.width(48.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "ZOOM",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                color = PolaroidPaper.copy(alpha = 0.45f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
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
private fun AspectFormatCircleButton(
    aspectFormat: AspectFormat,
    enabled: Boolean,
    isPhotoBoothLocked: Boolean,
    onClick: () -> Unit,
    buttonSize: Dp = 50.dp,
    wellSize: Dp = 56.dp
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
        label = "aspect_button_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = when {
            !enabled -> 1.dp
            isPressed -> 2.dp
            else -> 7.dp
        },
        animationSpec = tween(durationMillis = 100),
        label = "aspect_button_shadow"
    )

    val displayFormat = if (isPhotoBoothLocked) AspectFormat.PHOTO_BOOTH_STRIP else aspectFormat
    val contentTint = if (enabled) palette.cameraButtonIcon else palette.cameraBodyMuted.copy(alpha = 0.52f)
    val formatAccessibilityLabel = "${stringResource(R.string.frame_toggle_desc)}: ${displayFormat.shortLabel}"
    val sizeScale = buttonSize.value / 50f

    // Proportional box dimensions matching the active ratio (1:1, 3:4, 4:3, or 1x4 strip)
    val (targetW, targetH) = when (displayFormat) {
        AspectFormat.SQUARE_1_1 -> (19f * sizeScale).dp to (19f * sizeScale).dp
        AspectFormat.MINI_3_4 -> (16f * sizeScale).dp to (21.5f * sizeScale).dp
        AspectFormat.WIDE_4_3 -> (22.5f * sizeScale).dp to (16.5f * sizeScale).dp
        AspectFormat.PHOTO_BOOTH_STRIP -> (10f * sizeScale).dp to (23f * sizeScale).dp
    }
    val frameW by animateDpAsState(
        targetValue = targetW,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "aspect_box_width"
    )
    val frameH by animateDpAsState(
        targetValue = targetH,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "aspect_box_height"
    )

    val aspectGlassTint = when {
        !enabled && palette.isDark -> Color(0xFF1D1E22).copy(alpha = 0.56f)
        !enabled -> Color(0xFFE7E2D6).copy(alpha = 0.60f)
        palette.isDark -> Color(0xFF2B2D33).copy(alpha = 0.72f)
        else -> Color(0xFFFDFCFA).copy(alpha = 0.76f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = if (palette.isDark) {
            Modifier
                .size(wellSize)
                .clip(CircleShape)
                .background(palette.buttonWell)
                .border(1.dp, Color(0xFF3A3D44), CircleShape)
        } else {
            Modifier
        }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .scale(scale)
                .retCamLiquidGlass(
                    shape = CircleShape,
                    tint = aspectGlassTint,
                    isDark = palette.isDark,
                    blurRadius = 12.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp,
                    shadowRadius = shadowDp + 2.dp,
                    shadowAlpha = if (palette.isDark) 0.36f else 0.14f
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                )
                .semantics { contentDescription = formatAccessibilityLabel }
                .testTag("frame_toggle_button")
        ) {
            Box(
                modifier = Modifier
                    .size(width = frameW, height = frameH)
                    .border(2.dp, contentTint, RoundedCornerShape(3.5.dp))
            )
        }
    }
}

@Composable
private fun TactileWhiteCircleButton(
    icon: ImageVector,
    contentDescription: String,
    iconTint: Color,
    onClick: () -> Unit,
    testTag: String,
    buttonSize: Dp = 50.dp,
    wellSize: Dp = 56.dp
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
        label = "tactile_button_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 7.dp,
        animationSpec = tween(durationMillis = 100),
        label = "tactile_button_shadow"
    )

    val animatedTint by animateColorAsState(
        targetValue = iconTint,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "tactile_button_tint"
    )

    val circleGlassTint = if (palette.isDark) {
        Color(0xFF2B2D33).copy(alpha = 0.72f)
    } else {
        Color(0xFFFDFCFA).copy(alpha = 0.76f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = if (palette.isDark) {
            Modifier
                .size(wellSize)
                .clip(CircleShape)
                .background(palette.buttonWell)
                .border(1.dp, Color(0xFF3A3D44), CircleShape)
        } else {
            Modifier
        }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .scale(scale)
                .retCamLiquidGlass(
                    shape = CircleShape,
                    tint = circleGlassTint,
                    isDark = palette.isDark,
                    blurRadius = 12.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp,
                    shadowRadius = shadowDp + 2.dp,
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
                label = "tactile_button_icon_transition"
            ) { activeIcon ->
                Icon(
                    imageVector = activeIcon,
                    contentDescription = contentDescription,
                    tint = animatedTint,
                    modifier = Modifier.size(buttonSize * 0.44f)
                )
            }
        }
    }
}

@Composable
private fun GalleryCircularShortcut(
    latestPrint: PrintEntity?,
    totalPrintsCount: Int,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "gallery_button_scale"
    )
    val shadowDp by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 7.dp,
        animationSpec = tween(durationMillis = 100),
        label = "gallery_button_shadow"
    )

    Box(
        modifier = Modifier
            .size(60.dp)
            .scale(scale)
            .testTag("gallery_shortcut_button"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = CircleShape,
            color = palette.cameraButtonTop,
            modifier = Modifier
                .size(56.dp)
                .shadow(
                    elevation = shadowDp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.18f)
                )
                .border(1.dp, palette.cameraButtonBorder, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(palette.cameraBody),
                contentAlignment = Alignment.Center
            ) {
                if (latestPrint != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(latestPrint.imagePath))
                            .crossfade(true)
                            .build(),
                        contentDescription = stringResource(R.string.gallery_shortcut_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = stringResource(R.string.gallery_shortcut_desc),
                        tint = palette.cameraButtonIcon,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (totalPrintsCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(if (palette.isDark) PolaroidPaper else CameraBodyDark)
                    .border(1.5.dp, palette.cameraBody, CircleShape)
                    .padding(horizontal = 5.5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = totalPrintsCount.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) CameraBodyDark else PureWhite,
                    maxLines = 1,
                    softWrap = false
                )
            }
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

    LiquidGlassBackdropContainer(
        backgroundColor = colorScheme.background,
        isDark = palette.isDark,
        modifier = Modifier
            .fillMaxSize()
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
