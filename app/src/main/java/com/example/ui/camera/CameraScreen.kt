package com.example.ui.camera

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.data.model.FlashMode
import com.example.graphics.CameraGLView
import com.example.sensor.ShakeDetector
import com.example.ui.components.CameraSettingsDialog
import com.example.ui.components.FilmCartridgeSwapOverlay
import com.example.ui.components.FilmPackSheet
import com.example.ui.components.FloatingActionPopupPill
import com.example.ui.components.PackReloadDialog
import com.example.ui.components.PolaroidPrintCard
import com.example.ui.components.PrintActionButtonsRow
import com.example.ui.components.SevenSegmentLedCounter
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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

    DisposableEffect(cameraController, soundEngine) {
        onDispose {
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
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glViewRef?.onResume()
                    resumeCounter += 1
                }
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Re-bind CameraX whenever permission/lens changes OR when returning from review/ejection or gallery
    LaunchedEffect(hasCameraPermission, glViewRef, uiState.lensFacing, isReviewVisible, resumeCounter) {
        val glView = glViewRef ?: return@LaunchedEffect
        if (hasCameraPermission && !isReviewVisible) {
            glView.onResume()
            cameraController.bind(
                lifecycleOwner = lifecycleOwner,
                surfaceProvider = glView.surfaceProvider,
                lensFacing = uiState.lensFacing,
                flashMode = uiState.flashMode,
                onLensResolved = { resolved -> viewModel.onLensResolved(resolved) },
                onBound = {
                    cameraController.setZoomRatio(uiState.zoomRatio)
                    glView.setFilmPack(uiState.selectedFilmPack)
                },
                onError = { message -> viewModel.showStatusMessage(message) }
            )
        }
    }

    LaunchedEffect(uiState.selectedFilmPack, glViewRef) {
        glViewRef?.setFilmPack(uiState.selectedFilmPack)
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
            .background(CameraBodyDark)
    ) {
        // Main Camera Body: tactile cream (#F8F7F4) rounded body sitting on dark charcoal (#1E1E20) bottom base
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = CameraBodyCream,
                shape = RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 22.dp)
                        .padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Centered thin 4-color rainbow stripe + subtle gray RETCAM title + swipeable active film label ABOVE viewfinder
                    val headerSwipeThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
                    var lastPackSwipeDirection by remember { mutableIntStateOf(1) }
                    val latestCyclePack by rememberUpdatedState { delta: Int ->
                        lastPackSwipeDirection = delta
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.cycleFilmPack(delta)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                var dragAccumX = 0f
                                var triggered = false
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        dragAccumX = 0f
                                        triggered = false
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        if (!triggered) {
                                            dragAccumX += dragAmount
                                            if (abs(dragAccumX) >= headerSwipeThresholdPx) {
                                                val delta = if (dragAccumX < 0f) 1 else -1
                                                latestCyclePack(delta)
                                                triggered = true
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.align(Alignment.TopCenter)
                            ) {
                                TopRainbowStripe()
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.brand_header),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    letterSpacing = 4.6.sp,
                                    color = EtchedLabel,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            // Subtle settings gear button at top-right (48dp touch target)
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick()
                                    viewModel.openSettingsDialog()
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 4.dp)
                                    .size(48.dp)
                                    .testTag("camera_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.settings_button_desc),
                                    tint = EtchedLabel,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        // Active film stock label rendered cleanly on the cream body (no secondary box; tap or swipe left/right)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.openFilmPackSheet()
                                }
                                .padding(horizontal = 16.dp, vertical = 5.dp)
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
                                            .size(5.5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (pack.isPhotoBooth) LedAmber
                                                else ShutterRed
                                            )
                                    )
                                    Text(
                                        text = if (pack.isPhotoBooth) {
                                            "${pack.name.uppercase(Locale.US)} · 1×4 STRIP"
                                        } else {
                                            pack.name.uppercase(Locale.US)
                                        },
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        letterSpacing = 1.1.sp,
                                        color = HandwritingInk.copy(alpha = 0.86f),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Smoothly animated viewfinder container cycling 1:1 -> 3:4 -> 4:3 (auto 4:3 in Photo Booth mode)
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

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val maxAllowedWidth = minOf(maxWidth, 400.dp)
                        val heightBoundWidth = maxHeight * animatedAspectRatio
                        val targetWidth = minOf(maxAllowedWidth, heightBoundWidth)
                        val targetHeight = targetWidth / animatedAspectRatio

                        RoundedSquareViewfinder(
                            hasCameraPermission = hasCameraPermission,
                            aspectFormat = uiState.aspectFormat,
                            flashMode = uiState.flashMode,
                            showFlashBadge = uiState.showFlashBadge,
                            photoBoothSequence = uiState.photoBoothSequence,
                            filmSwapAnimation = uiState.filmSwapAnimation,
                            showFormatBadge = uiState.showFormatBadge,
                            zoomRatio = uiState.zoomRatio,
                            shutterFlashVisible = uiState.shutterFlashVisible,
                            onZoomChange = { zoom -> viewModel.setZoomRatio(zoom) },
                            onZoomDetentTick = { normZoom ->
                                soundEngine.playZoomDetentTick(normZoom)
                            },
                            onTapToFocus = { tapOffset, widthPx, heightPx ->
                                cameraController.focusAtPoint(tapOffset.x, tapOffset.y, widthPx, heightPx)
                            },
                            onDoubleTapFlipCamera = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                soundEngine.playSwitchClick(pitch = 1.08f)
                                viewModel.toggleLensFacing()
                            },
                            onSwipeFilmPack = { delta ->
                                latestCyclePack(delta)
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
                            },
                            onGlViewDispose = { view ->
                                view.releaseResources()
                                if (glViewRef === view) glViewRef = null
                            },
                            modifier = Modifier.size(width = targetWidth, height = targetHeight)
                        )
                    }

                    // Control rows inside tactile cream camera body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Row 1: 4 circular white tactile buttons with soft shadows
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (flashIcon, flashActive) = when (uiState.flashMode) {
                                FlashMode.AUTO -> Icons.Rounded.FlashAuto to true
                                FlashMode.ON -> Icons.Rounded.FlashOn to true
                                FlashMode.OFF -> Icons.Rounded.FlashOff to false
                            }
                            TactileWhiteCircleButton(
                                icon = flashIcon,
                                contentDescription = stringResource(R.string.flash_mode_desc),
                                iconTint = if (uiState.flashMode == FlashMode.ON) LedAmber
                                else if (flashActive) HandwritingInk
                                else EtchedLabel,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 1.05f)
                                    viewModel.toggleFlashMode()
                                },
                                testTag = "flash_toggle_button"
                            )

                            AspectFormatCircleButton(
                                aspectFormat = uiState.aspectFormat,
                                enabled = !uiState.selectedFilmPack.isPhotoBooth,
                                isPhotoBoothLocked = uiState.selectedFilmPack.isPhotoBooth,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 0.96f)
                                    viewModel.cycleAspectFormat()
                                }
                            )

                            TactileWhiteCircleButton(
                                icon = Icons.Rounded.Eject,
                                contentDescription = stringResource(R.string.film_pack_selector_desc),
                                iconTint = HandwritingInk,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 1.0f)
                                    viewModel.openFilmPackSheet()
                                },
                                testTag = "film_pack_selector_button"
                            )

                            TactileWhiteCircleButton(
                                icon = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.switch_camera_desc),
                                iconTint = HandwritingInk,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    soundEngine.playSwitchClick(pitch = 1.08f)
                                    viewModel.toggleLensFacing()
                                },
                                testTag = "switch_camera_button"
                            )
                        }

                        // Row 2: Gallery (left), Large RED shutter (center), Black circular 7-segment LED counter (right)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                GalleryCircularShortcut(
                                    latestPrint = uiState.latestPrint,
                                    totalPrintsCount = uiState.totalPrintsCount,
                                    onClick = onOpenGallery
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                RedTactileShutterButton(
                                    enabled = !uiState.isCapturing,
                                    isEmpty = uiState.remainingShots == 0 && hasCameraPermission,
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
                                                }
                                            ) { format, flashMode ->
                                                cameraController.captureBitmap(format, flashMode)
                                            }
                                        }
                                    }
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                SevenSegmentLedCounter(
                                    count = uiState.remainingShots,
                                    flickerTriggerId = uiState.ledFlickerTriggerId,
                                    contentDesc = stringResource(R.string.shot_counter_desc),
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
            }

            // Dark charcoal (#1E1E20) molded bottom base lip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(44.dp),
                contentAlignment = Alignment.Center
            ) {
                // Subtle horizontal ejection roller seam accent
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(PolaroidSlotBlack)
                        .border(0.75.dp, CameraBezel.copy(alpha = 0.65f), CircleShape)
                )
            }
        }

        // Ejection & Developing Screen overlay
        uiState.ejectedPrint?.let { ejected ->
            EjectionDevelopScreen(
                state = ejected,
                recycleBinEnabled = uiState.recycleBinEnabled,
                onBackToCamera = viewModel::dismissEjectedPrint,
                onSavePrintToDevice = {
                    if (ejected.isProcessingGpu || ejected.print.id <= 0L) return@EjectionDevelopScreen
                    coroutineScope.launch {
                        val savedUri = PrintMediaExporter.saveCompositeToGallery(context, ejected.print)
                        if (savedUri != null) {
                            viewModel.showOpenInGalleryPopup(savedUri)
                        } else {
                            viewModel.showStatusMessage("Unable to export print", isError = true)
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

        // Front-camera full-screen pure white (#FFFFFF) screen flash overlay at max brightness
        if (uiState.frontScreenFlashActive) {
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

    if (uiState.showFilmPackSheet) {
        FilmPackSheet(
            filmPacks = uiState.filmPacks,
            packPreviewModels = uiState.packPreviewModels,
            selectedPackId = uiState.selectedFilmPack.id,
            onSelectPack = viewModel::selectFilmPack,
            onCreateCustomPack = viewModel::addAndLoadCustomPack,
            onDismiss = viewModel::dismissFilmPackSheet
        )
    }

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

    if (uiState.showSettingsDialog) {
        CameraSettingsDialog(
            isSoundMuted = uiState.isSoundMuted,
            actionPopupsEnabled = uiState.actionPopupsEnabled,
            recycleBinEnabled = uiState.recycleBinEnabled,
            allFilmPacks = uiState.allFilmPacks,
            hiddenFilmPackIds = uiState.hiddenFilmPackIds,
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

@Composable
private fun TopRainbowStripe() {
    // Thin 4-color vertical rainbow stripe (purple, green, yellow, red) centered at top
    Row(
        modifier = Modifier
            .height(22.dp)
            .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        val stripes = listOf(StripePurple, StripeGreen, StripeYellow, StripeRed)
        stripes.forEach { color ->
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

private data class FocusTapIndicator(
    val offset: Offset,
    val id: Long
)

@Composable
private fun RoundedSquareViewfinder(
    hasCameraPermission: Boolean,
    aspectFormat: AspectFormat,
    flashMode: FlashMode,
    showFlashBadge: Boolean,
    photoBoothSequence: PhotoBoothSequenceState?,
    filmSwapAnimation: FilmSwapAnimationState?,
    showFormatBadge: Boolean,
    zoomRatio: Float,
    shutterFlashVisible: Boolean,
    onZoomChange: (Float) -> Unit,
    onZoomDetentTick: (Float) -> Unit,
    onTapToFocus: (Offset, Float, Float) -> Unit,
    onDoubleTapFlipCamera: () -> Unit,
    onSwipeFilmPack: (Int) -> Unit,
    onCartridgeLatchRelease: () -> Unit,
    onCartridgeSnap: () -> Unit,
    onFilmSwapFinished: (Long) -> Unit,
    onRequestPermission: () -> Unit,
    onGlViewReady: (CameraGLView) -> Unit,
    onGlViewDispose: (CameraGLView) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val swipeThresholdPx = with(LocalDensity.current) { 54.dp.toPx() }

    var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }
    var focusTap by remember { mutableStateOf<FocusTapIndicator?>(null) }

    val latestZoom by rememberUpdatedState(zoomRatio)
    val latestOnZoomChange by rememberUpdatedState(onZoomChange)
    val latestOnZoomDetentTick by rememberUpdatedState(onZoomDetentTick)
    val latestOnTapToFocus by rememberUpdatedState(onTapToFocus)
    val latestOnDoubleTapFlip by rememberUpdatedState(onDoubleTapFlipCamera)
    val latestOnSwipeFilmPack by rememberUpdatedState(onSwipeFilmPack)
    val latestIsCountingDown by rememberUpdatedState(photoBoothSequence != null)

    Box(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(PolaroidSlotBlack)
            .border(2.5.dp, Color(0xFF28282C), RoundedCornerShape(20.dp))
            .onSizeChanged { viewfinderSize = it }
            .testTag("polaroid_viewfinder_frame")
    ) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    CameraGLView(ctx).also { onGlViewReady(it) }
                },
                onRelease = { view ->
                    onGlViewDispose(view)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_camera_gl_viewfinder")
            )

            // Thin white inner frame-line guide adapting to the live aspect ratio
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

            // Live viewfinder gesture surface:
            // - Single tap: CameraX tap-to-focus + subtle focus square animation
            // - Double tap: Flip front/rear camera
            // - Pinch (detectTransformGestures): Smooth 1x–8x zoom synced with bottom tick-bar + haptics
            // - Horizontal swipe left/right: Cycle film packs with subtle haptic tick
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
                    .pointerInput(Unit) {
                        var workingZoom = latestZoom
                        var lastHapticTick = ((latestZoom - 1f) * 4f).roundToInt()
                        var isPinching = false
                        var swipeConsumed = false
                        var swipeAccumX = 0f
                        var lastEventTimeMs = 0L

                        detectTransformGestures { _, pan, zoom, _ ->
                            if (latestIsCountingDown) return@detectTransformGestures
                            val now = System.currentTimeMillis()
                            if (now - lastEventTimeMs > 200L) {
                                // Start of a new touch sequence
                                workingZoom = latestZoom
                                lastHapticTick = ((workingZoom - 1f) * 4f).roundToInt()
                                isPinching = false
                                swipeConsumed = false
                                swipeAccumX = 0f
                            }
                            lastEventTimeMs = now

                            if (abs(zoom - 1f) > 0.008f) {
                                isPinching = true
                                swipeConsumed = true
                                workingZoom = (workingZoom * zoom).coerceIn(1f, 8f)
                                val tick = ((workingZoom - 1f) * 4f).roundToInt()
                                if (tick != lastHapticTick) {
                                    lastHapticTick = tick
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnZoomDetentTick(((workingZoom - 1f) / 7f).coerceIn(0f, 1f))
                                }
                                latestOnZoomChange(workingZoom)
                            } else if (!isPinching && !swipeConsumed) {
                                if (abs(pan.x) > abs(pan.y) * 1.15f) {
                                    swipeAccumX += pan.x
                                    if (abs(swipeAccumX) >= swipeThresholdPx) {
                                        val delta = if (swipeAccumX < 0f) 1 else -1
                                        latestOnSwipeFilmPack(delta)
                                        swipeConsumed = true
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

            // Transient flash mode or aspect ratio feedback pill (active film label lives above viewfinder)
            val topPillText = when {
                showFlashBadge -> when (flashMode) {
                    FlashMode.ON -> "FLASH ON"
                    FlashMode.AUTO -> "FLASH AUTO"
                    FlashMode.OFF -> "FLASH OFF"
                }
                showFormatBadge -> "${aspectFormat.shortLabel} · ${aspectFormat.displayName}"
                else -> null
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = topPillText != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(300)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.64f),
                    modifier = Modifier.testTag("active_aspect_badge")
                ) {
                    Text(
                        text = topPillText.orEmpty(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (showFlashBadge && flashMode == FlashMode.ON) LedAmber else PureWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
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

            // Horizontal zoom tick-bar (1x - 8x) at bottom of viewfinder
            if (photoBoothSequence == null && filmSwapAnimation == null) {
                ViewfinderZoomTickBar(
                    zoomRatio = zoomRatio,
                    onZoomChange = onZoomChange,
                    onZoomDetentTick = onZoomDetentTick,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        } else {
            CameraPermissionPlaceholder(onGrantClick = onRequestPermission)
        }

        // Tactile cartridge-swap / reload animation inside the viewfinder bay
        filmSwapAnimation?.let { swap ->
            FilmCartridgeSwapOverlay(
                swapState = swap,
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
    val haptics = LocalHapticFeedback.current
    var barWidthPx by remember { mutableStateOf(1f) }
    var lastHapticTick by remember { mutableIntStateOf(((zoomRatio - 1f) * 4f).roundToInt()) }
    val normalized = ((zoomRatio - 1f) / 7f).coerceIn(0f, 1f)

    // Keep haptic tick marker synced whenever pinch-to-zoom changes zoomRatio externally
    LaunchedEffect(zoomRatio) {
        lastHapticTick = ((zoomRatio - 1f) * 4f).roundToInt()
    }

    fun dispatchZoomWithTickHaptic(newZoom: Float) {
        val clamped = newZoom.coerceIn(1f, 8f)
        val tickIndex = ((clamped - 1f) * 4f).roundToInt()
        if (tickIndex != lastHapticTick) {
            lastHapticTick = tickIndex
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onZoomDetentTick(((clamped - 1f) / 7f).coerceIn(0f, 1f))
        }
        onZoomChange(clamped)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Current zoom pill readout
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.52f)
        ) {
            Text(
                text = String.format(Locale.US, "%.1fx", zoomRatio),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = PureWhite,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }

        // Interactive horizontal tick scale (1x .. 8x) with tactile per-notch haptics
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.36f))
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                        dispatchZoomWithTickHaptic(1f + frac * 7f)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val frac = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                        dispatchZoomWithTickHaptic(1f + frac * 7f)
                    }
                }
                .padding(horizontal = 12.dp)
                .testTag("zoom_tick_bar"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalTicks = 29 // 7 major intervals (1x..8x) with 3 minor ticks each
                val stepX = size.width / (totalTicks - 1)
                val centerY = size.height / 2f

                for (i in 0 until totalTicks) {
                    val isMajor = i % 4 == 0
                    val tickH = if (isMajor) size.height * 0.46f else size.height * 0.24f
                    val x = i * stepX
                    drawLine(
                        color = Color.White.copy(alpha = if (isMajor) 0.85f else 0.42f),
                        start = Offset(x, centerY - tickH / 2f),
                        end = Offset(x, centerY + tickH / 2f),
                        strokeWidth = if (isMajor) 2.2f else 1.4f
                    )
                }

                // Active zoom indicator needle
                val needleX = normalized * size.width
                drawLine(
                    color = LedAmber,
                    start = Offset(needleX, centerY - size.height * 0.36f),
                    end = Offset(needleX, centerY + size.height * 0.36f),
                    strokeWidth = 3.5f
                )
            }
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
    onClick: () -> Unit
) {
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
    val contentTint = if (enabled) HandwritingInk else EtchedLabel.copy(alpha = 0.52f)

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .size(54.dp)
            .scale(scale)
            .shadow(
                elevation = shadowDp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .clip(CircleShape)
            .background(
                if (enabled) {
                    Brush.verticalGradient(listOf(PureWhite, Color(0xFFF3F1EC)))
                } else {
                    Brush.verticalGradient(listOf(CameraBodyCream, CameraBodyCream))
                }
            )
            .border(1.dp, CameraCreamBorder, CircleShape)
            .testTag("frame_toggle_button")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Subtle proportional instant-frame outline reflecting 1:1, 3:4, 4:3, or locked 1x4
            val (frameW, frameH) = when (displayFormat) {
                AspectFormat.SQUARE_1_1 -> 13.dp to 15.dp
                AspectFormat.MINI_3_4 -> 11.dp to 16.dp
                AspectFormat.WIDE_4_3 -> 17.dp to 13.dp
                AspectFormat.PHOTO_BOOTH_STRIP -> 8.dp to 17.dp
            }
            Box(
                modifier = Modifier
                    .size(width = frameW, height = frameH)
                    .border(1.6.dp, contentTint, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = displayFormat.shortLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                color = contentTint,
                maxLines = 1,
                softWrap = false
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
    testTag: String
) {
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

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .size(54.dp)
            .scale(scale)
            .shadow(
                elevation = shadowDp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(PureWhite, Color(0xFFF3F1EC))))
            .border(1.dp, CameraCreamBorder, CircleShape)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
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
            color = PureWhite,
            modifier = Modifier
                .size(56.dp)
                .shadow(
                    elevation = shadowDp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.18f)
                )
                .border(1.dp, CameraCreamBorder, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(CameraBodyCream),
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
                        tint = HandwritingInk,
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
                    .background(CameraBodyDark)
                    .border(1.5.dp, CameraBodyCream, CircleShape)
                    .padding(horizontal = 5.5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = totalPrintsCount.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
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
    onClick: () -> Unit
) {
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

    // Raised tactile white collar surrounding the iconic large red circular shutter button
    Box(
        modifier = Modifier
            .size(84.dp)
            .shadow(
                elevation = collarShadow,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.24f),
                clip = false
            )
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(PureWhite, Color(0xFFEFEDE7))))
            .border(1.5.dp, CameraCreamBorder, CircleShape)
            .padding(6.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(domeScale)
                .shadow(
                    elevation = domeShadow,
                    shape = CircleShape,
                    ambientColor = ShutterRed.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = when {
                            isEmpty -> listOf(Color(0xFF7D7B78), Color(0xFF5A5855))
                            isPressed -> listOf(ShutterRedPressed, Color(0xFF8F1E16))
                            else -> listOf(Color(0xFFF25246), ShutterRed, Color(0xFFB8291F))
                        }
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.14f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isEmpty) {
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
    onBackToCamera: () -> Unit,
    onSavePrintToDevice: () -> Unit,
    onSharePrint: () -> Unit,
    onDeletePrint: () -> Unit
) {
    BackHandler(onBack = onBackToCamera)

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraBodyDark)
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
        // Top white rounded header with "Back to camera"
        Surface(
            color = CameraBodyCream,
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
                        tint = HandwritingInk,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.back_to_camera),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = HandwritingInk,
                        maxLines = 1,
                        softWrap = false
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
                                    CameraBodyDark.copy(alpha = slotShadowAlpha),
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
                                tint = LedAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.developing_hint)} · $percent%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PolaroidPaper,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        LinearProgressIndicator(
                            progress = { smoothProgress },
                            color = LedAmber,
                            trackColor = CameraSurfaceElevated,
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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = CameraDeckSurface,
            titleContentColor = PolaroidPaper,
            textContentColor = EtchedLabel,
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
                    text = stringResource(
                        if (recycleBinEnabled) R.string.delete_confirm_message
                        else R.string.permanent_delete_confirm_message
                    )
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
                    Text(text = stringResource(R.string.cancel), color = EtchedLabel)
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
