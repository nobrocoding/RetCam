package com.example.ui.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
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
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.AspectFormat
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.FlashMode
import com.example.data.model.HistogramData
import com.example.data.model.ProCaptureFormat
import com.example.data.model.ProSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manages CameraX lifecycle binding, Camera2Interop Pro controls, physical multi-lens selection,
 * live ImageAnalysis histogram streaming, and high-resolution JPEG/HEIF/RAW DNG capture.
 */
@OptIn(ExperimentalCamera2Interop::class)
class CameraController(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var previewUseCase: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var boundCamera: Camera? = null
    private val captureExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val bindGeneration = AtomicInteger(0)
    private val lastHistogramMs = AtomicLong(0L)

    @Volatile
    private var currentLensFacing: Int = CameraSelector.LENS_FACING_BACK

    @Volatile
    private var latestCapabilities: CameraHardwareCapabilities = CameraHardwareCapabilities()

    fun bind(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        lensFacing: Int,
        flashMode: FlashMode,
        physicalLensId: String? = null,
        enableHistogram: Boolean = false,
        proCaptureFormat: ProCaptureFormat = ProCaptureFormat.JPEG,
        onHistogramUpdate: (HistogramData) -> Unit = {},
        onCapabilitiesReady: (CameraHardwareCapabilities) -> Unit = {},
        onLensResolved: (Int) -> Unit = {},
        onBound: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val generation = bindGeneration.incrementAndGet()
        currentLensFacing = lensFacing

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (generation != bindGeneration.get()) return@addListener

            runCatching {
                val provider = future.get()
                cameraProvider = provider

                previewUseCase?.setSurfaceProvider(null)
                previewUseCase = null
                imageAnalysis?.clearAnalyzer()
                imageAnalysis = null
                boundCamera = null
                imageCapture = null
                provider.unbindAll()

                val (selector, resolvedLens) = resolveCameraSelector(provider, lensFacing, physicalLensId)
                    ?: run {
                        onError("No camera hardware available on this device.")
                        return@addListener
                    }

                currentLensFacing = resolvedLens
                onLensResolved(resolvedLens)

                val hardwareFlashMode = effectiveHardwareFlashMode(flashMode)
                val mainExecutor = ContextCompat.getMainExecutor(context)

                val boundResult = bindUseCasesWithFallback(
                    provider = provider,
                    lifecycleOwner = lifecycleOwner,
                    selector = selector,
                    surfaceProvider = surfaceProvider,
                    hardwareFlashMode = hardwareFlashMode,
                    enableHistogram = enableHistogram,
                    proCaptureFormat = proCaptureFormat,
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
        lensFacing: Int,
        physicalLensId: String?
    ): Pair<CameraSelector, Int>? {
        if (!physicalLensId.isNullOrBlank()) {
            val specificSelector = CameraSelector.Builder()
                .addCameraFilter { cameraInfos ->
                    cameraInfos.filter { info ->
                        runCatching { Camera2CameraInfo.from(info).cameraId == physicalLensId }
                            .getOrDefault(false)
                    }
                }
                .build()
            if (runCatching { provider.hasCamera(specificSelector) }.getOrDefault(false)) {
                return specificSelector to lensFacing
            }
        }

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

    private fun bindUseCasesWithFallback(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        surfaceProvider: Preview.SurfaceProvider,
        hardwareFlashMode: Int,
        enableHistogram: Boolean,
        proCaptureFormat: ProCaptureFormat,
        onHistogramUpdate: (HistogramData) -> Unit
    ): BoundBundle {
        val wantRawOutput = proCaptureFormat == ProCaptureFormat.RAW_DNG ||
            proCaptureFormat == ProCaptureFormat.RAW_PLUS_JPEG

        return runCatching {
            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build()

            val preview = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .build()
                .apply { setSurfaceProvider(surfaceProvider) }

            val captureBuilder = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(hardwareFlashMode)
                .setResolutionSelector(resolutionSelector)

            if (wantRawOutput) {
                val targetOutput = if (proCaptureFormat == ProCaptureFormat.RAW_DNG) {
                    ImageCapture.OUTPUT_FORMAT_RAW
                } else {
                    ImageCapture.OUTPUT_FORMAT_RAW_JPEG
                }
                runCatching { captureBuilder.setOutputFormat(targetOutput) }
            }

            val capture = captureBuilder.build()
            val analysis = if (enableHistogram) buildHistogramAnalysis(onHistogramUpdate) else null
            val useCases = mutableListOf<UseCase>(preview, capture).apply {
                if (analysis != null) add(analysis)
            }
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, *useCases.toTypedArray())
            BoundBundle(camera, preview, capture, analysis)
        }.recoverCatching {
            // Fallback without strict RAW output or ResolutionSelector on limited sensors/emulators
            provider.unbindAll()
            val preview = Preview.Builder()
                .build()
                .apply { setSurfaceProvider(surfaceProvider) }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(hardwareFlashMode)
                .build()
            val analysis = if (enableHistogram) buildHistogramAnalysis(onHistogramUpdate) else null
            val useCases = mutableListOf<UseCase>(preview, capture).apply {
                if (analysis != null) add(analysis)
            }
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, *useCases.toTypedArray())
            BoundBundle(camera, preview, capture, analysis)
        }.getOrThrow()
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
                        val now = System.currentTimeMillis()
                        if (now - lastHistogramMs.get() >= 85L) {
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
        settings: ProSettings,
        evOverrideStops: Float? = null
    ) {
        val camera = boundCamera ?: return
        if (!proModeEnabled) {
            ProCamera2Helper.resetToAuto(camera)
        } else {
            ProCamera2Helper.applyProSettings(
                camera = camera,
                settings = settings,
                capabilities = latestCapabilities,
                evOverrideStops = evOverrideStops
            )
        }
    }

    fun updateFlashMode(flashMode: FlashMode) {
        imageCapture?.flashMode = effectiveHardwareFlashMode(flashMode)
    }

    private fun effectiveHardwareFlashMode(flashMode: FlashMode): Int {
        return if (currentLensFacing == CameraSelector.LENS_FACING_FRONT) {
            ImageCapture.FLASH_MODE_OFF
        } else {
            flashMode.toCameraXFlashMode()
        }
    }

    fun setZoomRatio(requestedZoom: Float) {
        val camera = boundCamera ?: return
        val zoomState = camera.cameraInfo.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1f
        val maxZoom = zoomState?.maxZoomRatio ?: 8f
        val clamped = requestedZoom.coerceIn(minZoom, maxZoom)
        camera.cameraControl.setZoomRatio(clamped)
    }

    fun focusAtPoint(x: Float, y: Float, viewWidth: Float, viewHeight: Float, afLocked: Boolean = false) {
        val camera = boundCamera ?: return
        if (viewWidth <= 0f || viewHeight <= 0f || afLocked) return
        runCatching {
            val factory = SurfaceOrientedMeteringPointFactory(viewWidth, viewHeight)
            val point = factory.createPoint(x, y)
            val action = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
            )
                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                .build()
            camera.cameraControl.startFocusAndMetering(action)
        }.onFailure { err ->
            Log.d(TAG, "Tap-to-focus skipped on current camera sensor: ${err.message}")
        }
    }

    /**
     * Captures a genuine DNG RAW file via CameraX 1.5 [ImageCapture.OutputFileOptions] when the
     * active sensor supports RAW output, saving directly into MediaStore (`Pictures/RetCam/RAW`).
     * Returns the saved DNG [Uri] or `null` if RAW output is not supported on this device.
     */
    suspend fun captureRawDngIfSupported(displayNameBase: String): Uri? {
        val capture = imageCapture ?: return null
        if (!latestCapabilities.supportsRawCapture) return null
        val format = capture.outputFormat
        if (format != ImageCapture.OUTPUT_FORMAT_RAW && format != ImageCapture.OUTPUT_FORMAT_RAW_JPEG) {
            return null
        }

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

        return runCatching {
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

    suspend fun captureBitmap(
        aspectFormat: AspectFormat,
        flashMode: FlashMode = FlashMode.OFF
    ): Bitmap {
        val capture = imageCapture ?: error("Camera is not ready yet.")
        capture.flashMode = effectiveHardwareFlashMode(flashMode)
        val rawProxy = suspendCancellableCoroutine<ImageProxy> { cont ->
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
    }
}
