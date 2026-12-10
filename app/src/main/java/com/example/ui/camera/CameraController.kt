package com.example.ui.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.FlashMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manages CameraX lifecycle binding, reliable front/rear lens switching, flash configuration,
 * and high-resolution aspect-cropped image capture for RetCam.
 */
class CameraController(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var previewUseCase: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var boundCamera: Camera? = null
    private val captureExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val bindGeneration = AtomicInteger(0)

    @Volatile
    private var currentLensFacing: Int = CameraSelector.LENS_FACING_BACK

    fun bind(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        lensFacing: Int,
        flashMode: FlashMode,
        onLensResolved: (Int) -> Unit = {},
        onBound: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val generation = bindGeneration.incrementAndGet()
        currentLensFacing = lensFacing

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            // Drop stale async callbacks if another flip/re-bind superseded this request
            if (generation != bindGeneration.get()) return@addListener

            runCatching {
                val provider = future.get()
                cameraProvider = provider

                // Always detach the prior surface provider and unbind every use case BEFORE
                // creating and binding the new lens so front/rear flips never stall or black out.
                previewUseCase?.setSurfaceProvider(null)
                previewUseCase = null
                boundCamera = null
                imageCapture = null
                provider.unbindAll()

                val requestedSelector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                val (selector, resolvedLens) = when {
                    provider.hasCamera(requestedSelector) -> requestedSelector to lensFacing
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                        CameraSelector.DEFAULT_BACK_CAMERA to CameraSelector.LENS_FACING_BACK
                    }
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
                        CameraSelector.DEFAULT_FRONT_CAMERA to CameraSelector.LENS_FACING_FRONT
                    }
                    else -> {
                        onError("No camera hardware available on this device.")
                        return@addListener
                    }
                }
                currentLensFacing = resolvedLens
                onLensResolved(resolvedLens)

                val hardwareFlashMode = effectiveHardwareFlashMode(flashMode)

                val boundResult = runCatching {
                    val resolutionSelector = ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                        .build()

                    val preview = Preview.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .build()
                        .apply { setSurfaceProvider(surfaceProvider) }

                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(hardwareFlashMode)
                        .setResolutionSelector(resolutionSelector)
                        .build()

                    val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    Triple(camera, preview, capture)
                }.recoverCatching {
                    // Fallback without strict ResolutionSelector for front sensors with unusual streams
                    provider.unbindAll()
                    val preview = Preview.Builder()
                        .build()
                        .apply { setSurfaceProvider(surfaceProvider) }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(hardwareFlashMode)
                        .build()
                    val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    Triple(camera, preview, capture)
                }.getOrThrow()

                if (generation != bindGeneration.get()) {
                    boundResult.second.setSurfaceProvider(null)
                    provider.unbindAll()
                    return@addListener
                }

                boundCamera = boundResult.first
                previewUseCase = boundResult.second
                imageCapture = boundResult.third
                onBound()
            }.onFailure { err ->
                if (generation == bindGeneration.get()) {
                    Log.e(TAG, "CameraX bind failed", err)
                    onError(err.localizedMessage ?: "Unable to initialize camera.")
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun updateFlashMode(flashMode: FlashMode) {
        imageCapture?.flashMode = effectiveHardwareFlashMode(flashMode)
    }

    private fun effectiveHardwareFlashMode(flashMode: FlashMode): Int {
        // Front camera uses the full-screen white max-brightness screen flash instead of rear LED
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

    /**
     * Triggers CameraX tap-to-focus & exposure metering at the tapped coordinates inside the viewfinder.
     */
    fun focusAtPoint(x: Float, y: Float, viewWidth: Float, viewHeight: Float) {
        val camera = boundCamera ?: return
        if (viewWidth <= 0f || viewHeight <= 0f) return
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

    suspend fun captureBitmap(
        aspectFormat: com.example.data.model.AspectFormat,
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
        cameraProvider?.unbindAll()
        boundCamera = null
        imageCapture = null
    }

    fun shutdown() {
        unbind()
        captureExecutor.shutdown()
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
