package com.example.ui.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.example.data.model.AspectFormat
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.FlashMode
import com.example.data.model.HistogramData
import com.example.data.model.ProSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manages CameraX lifecycle binding, Camera2Interop Pro controls, live ImageAnalysis histogram
 * streaming, and reliable non-stalling JPEG / RAW capture without rebinding on Pro Mode changes.
 */
@OptIn(ExperimentalCamera2Interop::class)
class CameraController(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var previewUseCase: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var boundCamera: Camera? = null
    private var observedZoomLiveData: LiveData<ZoomState>? = null
    private var zoomObserver: Observer<ZoomState>? = null
    private val captureExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val bindGeneration = AtomicInteger(0)
    private val lastHistogramMs = AtomicLong(0L)

    @Volatile
    private var currentLensFacing: Int = CameraSelector.LENS_FACING_BACK

    @Volatile
    private var latestCapabilities: CameraHardwareCapabilities = CameraHardwareCapabilities()

    @Volatile
    private var histogramEnabled: Boolean = false

    @Volatile
    private var manualExposureActive: Boolean = false

    @Volatile
    private var desiredFlashMode: FlashMode = FlashMode.AUTO

    @Volatile
    private var preferredFpsRange: Range<Int>? = null

    @Volatile
    private var hasAppliedManualCamera2Overrides: Boolean = false

    @Volatile
    private var lastAppliedCamera2Key: Camera2ManualKey? = null

    private data class Camera2ManualKey(
        val isoAuto: Boolean,
        val isoValue: Int,
        val shutterAuto: Boolean,
        val shutterSpeedNs: Long,
        val evAuto: Boolean,
        val evStopsTenths: Int,
        val isManualFocus: Boolean,
        val mfThousandths: Int,
        val wbAuto: Boolean,
        val wbKelvin: Int
    ) {
        companion object {
            fun from(s: ProSettings): Camera2ManualKey = Camera2ManualKey(
                isoAuto = s.isoAuto,
                isoValue = if (s.isoAuto) 0 else s.isoValue,
                shutterAuto = s.shutterAuto,
                shutterSpeedNs = if (s.shutterAuto) 0L else s.shutterSpeedNs,
                evAuto = s.evAuto,
                evStopsTenths = if (s.evAuto) 0 else (s.evCompensationStops * 10f).toInt(),
                isManualFocus = s.focusMode == com.example.data.model.ProFocusMode.MF,
                mfThousandths = if (s.focusMode == com.example.data.model.ProFocusMode.MF) {
                    (s.manualFocusNormalized * 1000f).toInt()
                } else {
                    0
                },
                wbAuto = s.wbAuto,
                wbKelvin = if (s.wbAuto) 0 else s.wbKelvin
            )
        }
    }

    fun setHistogramEnabled(enabled: Boolean) {
        histogramEnabled = enabled
    }

    fun bind(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        lensFacing: Int,
        flashMode: FlashMode,
        enableHistogram: Boolean = false,
        onHistogramUpdate: (HistogramData) -> Unit = {},
        onCapabilitiesReady: (CameraHardwareCapabilities) -> Unit = {},
        onZoomRangeChanged: (Float, Float) -> Unit = { _, _ -> },
        onLensResolved: (Int) -> Unit = {},
        onBound: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val generation = bindGeneration.incrementAndGet()
        currentLensFacing = lensFacing
        desiredFlashMode = flashMode
        histogramEnabled = enableHistogram

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (generation != bindGeneration.get()) return@addListener

            runCatching {
                val provider = future.get()
                cameraProvider = provider

                clearZoomObserver()
                previewUseCase?.setSurfaceProvider(null)
                previewUseCase = null
                imageAnalysis?.clearAnalyzer()
                imageAnalysis = null
                boundCamera = null
                imageCapture = null
                manualExposureActive = false
                hasAppliedManualCamera2Overrides = false
                lastAppliedCamera2Key = null
                ProCamera2Helper.clearEvCache()
                provider.unbindAll()

                val (selector, resolvedLens) = resolveCameraSelector(provider, lensFacing)
                    ?: run {
                        onError("No camera hardware available on this device.")
                        return@addListener
                    }

                currentLensFacing = resolvedLens
                onLensResolved(resolvedLens)

                val smoothFpsRange = ProCamera2Helper.selectSmoothPreviewFpsRange(context, resolvedLens)
                preferredFpsRange = smoothFpsRange

                val hardwareFlashMode = effectiveHardwareFlashMode(flashMode)
                val mainExecutor = ContextCompat.getMainExecutor(context)

                val boundResult = bindUseCasesWithFallback(
                    provider = provider,
                    lifecycleOwner = lifecycleOwner,
                    selector = selector,
                    surfaceProvider = surfaceProvider,
                    hardwareFlashMode = hardwareFlashMode,
                    smoothFpsRange = smoothFpsRange,
                    onHistogramUpdate = { data ->
                        mainExecutor.execute { onHistogramUpdate(data) }
                    }
                )

                if (generation != bindGeneration.get()) {
                    boundResult.preview.setSurfaceProvider(null)
                    boundResult.analysis?.clearAnalyzer()
                    provider.unbindAll()
                    return@addListener
                }

                boundCamera = boundResult.camera
                previewUseCase = boundResult.preview
                imageCapture = boundResult.capture
                imageAnalysis = boundResult.analysis

                val (initialMinZoom, initialMaxZoom) = extractZoomRange(boundResult.camera.cameraInfo.zoomState.value)
                onZoomRangeChanged(initialMinZoom, initialMaxZoom)

                val zoomLiveData = boundResult.camera.cameraInfo.zoomState
                val observer = Observer<ZoomState> { state ->
                    if (generation != bindGeneration.get() || state == null) return@Observer
                    val (minZ, maxZ) = extractZoomRange(state)
                    onZoomRangeChanged(minZ, maxZ)
                }
                zoomLiveData.observe(lifecycleOwner, observer)
                observedZoomLiveData = zoomLiveData
                zoomObserver = observer

                val caps = ProCamera2Helper.inspectCapabilities(context, boundResult.camera, resolvedLens)
                latestCapabilities = caps
                onCapabilitiesReady(caps)
                onBound()
            }.onFailure { err ->
                if (generation == bindGeneration.get()) {
                    Log.e(TAG, "CameraX bind failed", err)
                    onError(err.localizedMessage ?: "Unable to initialize camera.")
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private data class BoundBundle(
        val camera: Camera,
        val preview: Preview,
        val capture: ImageCapture,
        val analysis: ImageAnalysis?
    )

    private fun resolveCameraSelector(
        provider: ProcessCameraProvider,
        lensFacing: Int
    ): Pair<CameraSelector, Int>? {
        val requestedSelector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()

        return when {
            provider.hasCamera(requestedSelector) -> requestedSelector to lensFacing
            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                CameraSelector.DEFAULT_BACK_CAMERA to CameraSelector.LENS_FACING_BACK
            }
            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
                CameraSelector.DEFAULT_FRONT_CAMERA to CameraSelector.LENS_FACING_FRONT
            }
            else -> null
        }
    }

    /**
     * Binds Preview (capped at 1080p with 30–60fps Camera2Interop target range for buttery GPU
     * shader performance) + full-quality JPEG ImageCapture + lightweight gated ImageAnalysis ONCE
     * so toggling Pro Mode, Histogram, or JPEG/RAW NEVER unbinds or breaks ImageCapture.
     */
    private fun bindUseCasesWithFallback(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        surfaceProvider: Preview.SurfaceProvider,
        hardwareFlashMode: Int,
        smoothFpsRange: Range<Int>?,
        onHistogramUpdate: (HistogramData) -> Unit
    ): BoundBundle {
        return runCatching {
            val preview1080pSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1440, 1080),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                    )
                )
                .build()

            val captureResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build()

            val preview = buildSmoothPreview(
                surfaceProvider = surfaceProvider,
                resolutionSelector = preview1080pSelector,
                fpsRange = smoothFpsRange
            )

            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(hardwareFlashMode)
                .setResolutionSelector(captureResolutionSelector)
                .build()

            val analysis = buildHistogramAnalysis(onHistogramUpdate)
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)
            BoundBundle(camera, preview, capture, analysis)
        }.recoverCatching {
            // Fallback 1: cap preview at 720p and relax capture resolution constraints on limited HALs
            provider.unbindAll()
            val preview720pSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1280, 720),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                    )
                )
                .build()
            val preview = buildSmoothPreview(
                surfaceProvider = surfaceProvider,
                resolutionSelector = preview720pSelector,
                fpsRange = smoothFpsRange
            )
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(hardwareFlashMode)
                .build()
            val analysis = buildHistogramAnalysis(onHistogramUpdate)
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)
            BoundBundle(camera, preview, capture, analysis)
        }.recoverCatching {
            // Fallback 2: guaranteed 2-stream binding (Preview + ImageCapture) if 3 streams exceed HAL limit
            provider.unbindAll()
            val preview = buildSmoothPreview(
                surfaceProvider = surfaceProvider,
                resolutionSelector = null,
                fpsRange = null
            )
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(hardwareFlashMode)
                .build()
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
            BoundBundle(camera, preview, capture, null)
        }.getOrThrow()
    }

    private fun buildSmoothPreview(
        surfaceProvider: Preview.SurfaceProvider,
        resolutionSelector: ResolutionSelector?,
        fpsRange: Range<Int>?
    ): Preview {
        val builder = Preview.Builder()
        if (resolutionSelector != null) {
            builder.setResolutionSelector(resolutionSelector)
        }
        if (fpsRange != null) {
            Camera2Interop.Extender(builder)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fpsRange)
        }
        return builder.build().apply {
            setSurfaceProvider(surfaceProvider)
        }
    }

    private fun buildHistogramAnalysis(
        onHistogramUpdate: (HistogramData) -> Unit
    ): ImageAnalysis {
        val analysisRes = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(160, 120),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                )
            )
            .build()
        return ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(analysisRes)
            .build()
            .apply {
                setAnalyzer(analysisExecutor) { image ->
                    try {
                        if (!histogramEnabled) return@setAnalyzer
                        val now = System.currentTimeMillis()
                        if (now - lastHistogramMs.get() >= 90L) {
                            lastHistogramMs.set(now)
                            val data = ProCamera2Helper.computeHistogramFromYuv(image)
                            onHistogramUpdate(data)
                        }
                    } finally {
                        image.close()
                    }
                }
            }
    }

    fun applyProSettings(
        proModeEnabled: Boolean,
        settings: ProSettings
    ) {
        val camera = boundCamera ?: return
        val caps = latestCapabilities
        val fps = preferredFpsRange

        // Fast-path: when toggling Pro Mode ON/OFF with no manual Camera2 overrides active,
        // skip Camera2Interop IPC completely so toggling PRO is instant with zero camera stutter.
        if (!proModeEnabled) {
            if (!hasAppliedManualCamera2Overrides) {
                manualExposureActive = false
                return
            }
            manualExposureActive = false
            hasAppliedManualCamera2Overrides = false
            lastAppliedCamera2Key = null
            ProCamera2Helper.resetToAuto(camera, preferredFpsRange = fps)
            imageCapture?.flashMode = effectiveHardwareFlashMode(desiredFlashMode)
            return
        }

        val clamped = settings.clampedTo(caps)
        if (!clamped.hasAnyManualCamera2Override) {
            if (!hasAppliedManualCamera2Overrides) {
                manualExposureActive = false
                return
            }
            manualExposureActive = false
            hasAppliedManualCamera2Overrides = false
            lastAppliedCamera2Key = null
            ProCamera2Helper.resetToAuto(camera, preferredFpsRange = fps)
            imageCapture?.flashMode = effectiveHardwareFlashMode(desiredFlashMode)
            return
        }

        val key = Camera2ManualKey.from(clamped)
        if (hasAppliedManualCamera2Overrides && key == lastAppliedCamera2Key) {
            return
        }

        manualExposureActive = clamped.hasManualExposure && caps.supportsManualSensor
        ProCamera2Helper.applyProSettings(
            camera = camera,
            settings = clamped,
            capabilities = caps,
            preferredFpsRange = fps
        )
        hasAppliedManualCamera2Overrides = true
        lastAppliedCamera2Key = key
        // Sync ImageCapture hardware flash mode so AE precapture never deadlocks under CONTROL_AE_MODE_OFF
        imageCapture?.flashMode = effectiveHardwareFlashMode(desiredFlashMode)
    }

    fun updateFlashMode(flashMode: FlashMode) {
        desiredFlashMode = flashMode
        imageCapture?.flashMode = effectiveHardwareFlashMode(flashMode)
    }

    private fun effectiveHardwareFlashMode(flashMode: FlashMode): Int {
        // Disable hardware flash precapture on front lens OR when manual ISO/Shutter (AE_MODE_OFF)
        // is active, because CameraX AE precapture waits for AE_STATE_CONVERGED which never fires
        // when CONTROL_AE_MODE_OFF is set via Camera2Interop.
        return if (currentLensFacing == CameraSelector.LENS_FACING_FRONT || manualExposureActive) {
            ImageCapture.FLASH_MODE_OFF
        } else {
            flashMode.toCameraXFlashMode()
        }
    }

    fun setZoomRatio(requestedZoom: Float) {
        val camera = boundCamera ?: return
        val (minZoom, maxZoom) = extractZoomRange(camera.cameraInfo.zoomState.value)
        val clamped = requestedZoom.coerceIn(minZoom, maxZoom)
        camera.cameraControl.setZoomRatio(clamped)
    }

    private fun extractZoomRange(zoomState: ZoomState?): Pair<Float, Float> {
        val minZoom = zoomState?.minZoomRatio
            ?.takeIf { it.isFinite() && it > 0f }
            ?.coerceAtMost(1f)
            ?: 1f
        val maxZoom = zoomState?.maxZoomRatio
            ?.takeIf { it.isFinite() && it >= minZoom }
            ?.coerceAtMost(8f)
            ?: 8f
        return minZoom to maxZoom.coerceAtLeast(minZoom)
    }

    private fun clearZoomObserver() {
        val liveData = observedZoomLiveData
        val observer = zoomObserver
        if (liveData != null && observer != null) {
            liveData.removeObserver(observer)
        }
        observedZoomLiveData = null
        zoomObserver = null
    }

    fun focusAtPoint(x: Float, y: Float, viewWidth: Float, viewHeight: Float, afLocked: Boolean = false) {
        val camera = boundCamera ?: return
        if (viewWidth <= 0f || viewHeight <= 0f || afLocked) return
        runCatching {
            val factory = SurfaceOrientedMeteringPointFactory(viewWidth, viewHeight)
            val point = factory.createPoint(x, y)
            val flags = if (manualExposureActive) {
                FocusMeteringAction.FLAG_AF
            } else {
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
            }
            val action = FocusMeteringAction.Builder(point, flags)
                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                .build()
            camera.cameraControl.startFocusAndMetering(action)
        }.onFailure { err ->
            Log.d(TAG, "Tap-to-focus skipped on current camera sensor: ${err.message}")
        }
    }

    /**
     * Captures a genuine DNG RAW file if the bound ImageCapture stream supports RAW output,
     * with a strict timeout, or cleanly falls back to exporting the lossless ungraded sensor
     * master PNG to `Pictures/RetCam/RAW` without ever stalling or rebinding ImageCapture.
     */
    suspend fun exportRawDngOrFallback(
        displayNameBase: String,
        ungradedSensorBitmap: Bitmap
    ): Pair<Uri?, Boolean> {
        val capture = imageCapture
        val canCaptureDirectDng = capture != null &&
            latestCapabilities.supportsRawCapture &&
            capture.outputFormat == ImageCapture.OUTPUT_FORMAT_RAW

        if (canCaptureDirectDng && capture != null) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$displayNameBase.dng")
                put(MediaStore.Images.Media.MIME_TYPE, "image/x-adobe-dng")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RetCam/RAW")
                }
            }
            val dngOptions = ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ).build()

            val dngUri = withTimeoutOrNull(RAW_CAPTURE_TIMEOUT_MS) {
                runCatching {
                    suspendCancellableCoroutine<Uri?> { cont ->
                        capture.takePicture(
                            dngOptions,
                            captureExecutor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    if (cont.isActive) cont.resume(outputFileResults.savedUri)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            }
                        )
                    }
                }.getOrNull()
            }
            if (dngUri != null) return dngUri to true
        }

        // Clean lossless fallback: export ungraded sensor master PNG to Pictures/RetCam/RAW
        val fallbackUri = withContext(Dispatchers.IO) {
            ProCamera2Helper.saveLosslessRawFallbackToMediaStore(
                context = context,
                bitmap = ungradedSensorBitmap,
                fileBaseName = displayNameBase
            )
        }
        return fallbackUri to false
    }

    suspend fun captureBitmap(
        aspectFormat: AspectFormat,
        flashMode: FlashMode = FlashMode.OFF
    ): Bitmap {
        val capture = imageCapture ?: error("Camera is not ready yet.")
        desiredFlashMode = flashMode
        capture.flashMode = effectiveHardwareFlashMode(flashMode)

        val rawProxy = try {
            withTimeout(CAPTURE_TIMEOUT_MS) {
                suspendCancellableCoroutine<ImageProxy> { cont ->
                    capture.takePicture(
                        captureExecutor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                if (cont.isActive) {
                                    cont.resume(image)
                                } else {
                                    image.close()
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                if (cont.isActive) {
                                    cont.resumeWithException(exception)
                                }
                            }
                        }
                    )
                }
            }
        } catch (_: TimeoutCancellationException) {
            throw IllegalStateException("Shutter timed out. Try resetting manual controls to Auto.")
        }

        return withContext(Dispatchers.Default) {
            try {
                val rotationDegrees = rawProxy.imageInfo.rotationDegrees
                val decoded = rawProxy.toBitmap()
                val oriented = rotateAndMirror(
                    source = decoded,
                    rotationDegrees = rotationDegrees,
                    mirrorHorizontally = currentLensFacing == CameraSelector.LENS_FACING_FRONT
                )
                if (oriented !== decoded) decoded.recycle()
                val cropped = centerCropToAspect(
                    source = oriented,
                    targetAspect = aspectFormat.photoAspectRatio,
                    maxLongEdge = MAX_OUTPUT_LONG_EDGE_PX
                )
                if (cropped !== oriented) oriented.recycle()
                cropped
            } finally {
                rawProxy.close()
            }
        }
    }

    fun unbind() {
        bindGeneration.incrementAndGet()
        clearZoomObserver()
        histogramEnabled = false
        manualExposureActive = false
        hasAppliedManualCamera2Overrides = false
        lastAppliedCamera2Key = null
        preferredFpsRange = null
        ProCamera2Helper.clearEvCache()
        previewUseCase?.setSurfaceProvider(null)
        previewUseCase = null
        imageAnalysis?.clearAnalyzer()
        imageAnalysis = null
        cameraProvider?.unbindAll()
        boundCamera = null
        imageCapture = null
    }

    fun shutdown() {
        unbind()
        captureExecutor.shutdown()
        analysisExecutor.shutdown()
    }

    private fun rotateAndMirror(
        source: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontally: Boolean
    ): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontally) return source
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
            if (mirrorHorizontally) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun centerCropToAspect(
        source: Bitmap,
        targetAspect: Float,
        maxLongEdge: Int
    ): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val srcAspect = srcW.toFloat() / srcH.toFloat()

        val (cropW, cropH) = if (srcAspect > targetAspect) {
            val w = (srcH * targetAspect).toInt().coerceIn(1, srcW)
            w to srcH
        } else {
            val h = (srcW / targetAspect).toInt().coerceIn(1, srcH)
            srcW to h
        }

        val xOffset = ((srcW - cropW) / 2).coerceAtLeast(0)
        val yOffset = ((srcH - cropH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(source, xOffset, yOffset, cropW, cropH)

        val longEdge = maxOf(cropW, cropH)
        if (longEdge <= maxLongEdge) return cropped

        val scale = maxLongEdge.toFloat() / longEdge.toFloat()
        val outW = (cropW * scale).toInt().coerceAtLeast(1)
        val outH = (cropH * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(cropped, outW, outH, true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }

    companion object {
        private const val TAG = "CameraController"
        private const val MAX_OUTPUT_LONG_EDGE_PX = 1080
        private const val CAPTURE_TIMEOUT_MS = 10_000L
        private const val RAW_CAPTURE_TIMEOUT_MS = 5_000L
    }
}
