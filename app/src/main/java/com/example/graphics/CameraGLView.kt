package com.example.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Surface
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.core.content.ContextCompat
import com.example.data.model.FilmPack
import com.example.data.model.ProSettings
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Hardware-accelerated OpenGL ES 2.0 live viewfinder for CameraX.
 * Renders frames in strict lockstep with the camera sensor ([RENDERMODE_WHEN_DIRTY] driven by
 * [SurfaceTexture.setOnFrameAvailableListener]) through [FilmShaderSource.FRAGMENT_SHADER_OES],
 * with cached GL uniform/attribute locations, first-frame callbacks for seamless camera flips,
 * and fast downscaled snapshot capture for blurred transition crossfades.
 */
class CameraGLView(context: Context) : GLSurfaceView(context) {

    private val renderer: CameraGLRenderer
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isPaused = false

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        preserveEGLContextOnPause = true
        renderer = CameraGLRenderer(this, mainHandler)
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    val surfaceProvider: Preview.SurfaceProvider = Preview.SurfaceProvider { request ->
        renderer.attachSurfaceRequest(request)
    }

    /**
     * Registers a one-shot callback invoked on the main thread immediately after the newly bound
     * camera stream latches and renders its first live frame to the GL surface.
     */
    fun setOnNextStreamFirstFrameListener(listener: (() -> Unit)?) {
        renderer.setOnNextStreamFirstFrameListener(listener)
    }

    /**
     * Captures a fast, lightweight downscaled snapshot of the most recently rendered viewfinder
     * frame on the GL thread so camera flip transitions can crossfade from a soft blurred frame
     * with zero black flash.
     */
    fun captureSnapshotAsync(onResult: (Bitmap?) -> Unit) {
        if (isPaused || width <= 0 || height <= 0) {
            mainHandler.post { onResult(null) }
            return
        }
        renderer.requestSnapshot { bitmap ->
            mainHandler.post { onResult(bitmap) }
        }
        requestRender()
    }

    fun setFilmPack(pack: FilmPack) {
        renderer.updateFilmPack(pack)
        if (renderer.hasLatchedFrame()) {
            requestRender()
        }
    }

    fun setProState(
        enabled: Boolean,
        settings: ProSettings,
        focusLoupeActive: Boolean
    ) {
        renderer.updateProState(enabled, settings, focusLoupeActive)
        if (renderer.hasLatchedFrame() && (!settings.wbAuto || focusLoupeActive)) {
            requestRender()
        }
    }

    fun safeOnResume() {
        if (isPaused) {
            isPaused = false
            onResume()
        }
    }

    fun safeOnPause() {
        if (!isPaused) {
            isPaused = true
            onPause()
        }
    }

    fun releaseResources() {
        renderer.setOnNextStreamFirstFrameListener(null)
        queueEvent { renderer.release() }
    }

    private class CameraGLRenderer(
        private val glView: GLSurfaceView,
        private val mainHandler: Handler
    ) : Renderer {

        private val lock = Any()
        private var program = 0
        private var oesTextureId = 0
        private var lutTextureId = 0
        private var uploadedLutPath: String? = null
        private var uploadedLutSize: Float = 0f

        // Cached GL locations so onDrawFrame runs at 60fps with zero per-frame driver lookups
        private var posHandle = -1
        private var texHandle = -1
        private var uTexMatrixLoc = -1
        private var uCropScaleLoc = -1
        private var uTexelSizeLoc = -1
        private var uTextureLoc = -1
        private var uTimeLoc = -1
        private var uFocusLoupeZoomLoc = -1

        private var surfaceTexture: SurfaceTexture? = null
        private var activeSurface: Surface? = null
        private var pendingRequest: SurfaceRequest? = null

        private var bufferSize: Size = Size(1, 1)
        private var viewportWidth = 1
        private var viewportHeight = 1
        private var startTimeNanos = System.nanoTime()

        private val frameAvailable = AtomicBoolean(false)
        private val hasLatchedCurrentStreamFrame = AtomicBoolean(false)
        private val awaitingStreamFirstFrame = AtomicBoolean(false)
        private val stMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

        @Volatile
        private var onNextStreamFirstFrame: (() -> Unit)? = null

        @Volatile
        private var pendingSnapshotCallback: ((Bitmap?) -> Unit)? = null

        @Volatile
        private var currentPack: FilmPack = FilmPack.FallbackPlaceholder

        @Volatile
        private var proEnabled: Boolean = false

        @Volatile
        private var proSettings: ProSettings = ProSettings.Default

        @Volatile
        private var focusLoupeActive: Boolean = false

        private val vertexBuffer: FloatBuffer = FilmShaderRenderer.createFloatBuffer(
            floatArrayOf(
                -1f, -1f,
                1f, -1f,
                -1f, 1f,
                1f, 1f
            )
        )

        private val texCoordBuffer: FloatBuffer = FilmShaderRenderer.createFloatBuffer(
            floatArrayOf(
                0f, 0f,
                1f, 0f,
                0f, 1f,
                1f, 1f
            )
        )

        fun hasLatchedFrame(): Boolean = hasLatchedCurrentStreamFrame.get()

        fun setOnNextStreamFirstFrameListener(listener: (() -> Unit)?) {
            onNextStreamFirstFrame = listener
        }

        fun requestSnapshot(callback: (Bitmap?) -> Unit) {
            pendingSnapshotCallback = callback
        }

        fun updateFilmPack(pack: FilmPack) {
            currentPack = pack
        }

        fun updateProState(enabled: Boolean, settings: ProSettings, loupeActive: Boolean) {
            proEnabled = enabled
            proSettings = settings
            focusLoupeActive = loupeActive
        }

        fun attachSurfaceRequest(request: SurfaceRequest) {
            synchronized(lock) {
                pendingRequest?.willNotProvideSurface()
                pendingRequest = request
            }
            glView.queueEvent { fulfillPendingRequestIfReady() }
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.05f, 0.05f, 0.05f, 1f)
            program = FilmShaderRenderer.createProgram(
                FilmShaderSource.VERTEX_SHADER,
                FilmShaderSource.FRAGMENT_SHADER_OES
            )

            posHandle = GLES20.glGetAttribLocation(program, "aPosition")
            texHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
            uTexMatrixLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")
            uCropScaleLoc = GLES20.glGetUniformLocation(program, "uCropScale")
            uTexelSizeLoc = GLES20.glGetUniformLocation(program, "uTexelSize")
            uTextureLoc = GLES20.glGetUniformLocation(program, "uTexture")
            uTimeLoc = GLES20.glGetUniformLocation(program, "uTime")
            uFocusLoupeZoomLoc = GLES20.glGetUniformLocation(program, "uFocusLoupeZoom")

            val textures = IntArray(2)
            GLES20.glGenTextures(2, textures, 0)
            oesTextureId = textures[0]
            lutTextureId = textures[1]
            uploadedLutPath = null
            uploadedLutSize = 0f

            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MIN_FILTER,
                GLES20.GL_LINEAR
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MAG_FILTER,
                GLES20.GL_LINEAR
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_S,
                GLES20.GL_CLAMP_TO_EDGE
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_T,
                GLES20.GL_CLAMP_TO_EDGE
            )

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTextureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val oldSurface: Surface?
            val oldSt: SurfaceTexture?
            synchronized(lock) {
                oldSurface = activeSurface
                activeSurface = null
                oldSt = surfaceTexture
                surfaceTexture = null
                frameAvailable.set(false)
                hasLatchedCurrentStreamFrame.set(false)
            }
            oldSurface?.release()
            oldSt?.setOnFrameAvailableListener(null)
            oldSt?.release()

            startTimeNanos = System.nanoTime()
            fulfillPendingRequestIfReady()
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            viewportWidth = width.coerceAtLeast(1)
            viewportHeight = height.coerceAtLeast(1)
            GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
            if (hasLatchedCurrentStreamFrame.get()) {
                glView.requestRender()
            }
        }

        override fun onDrawFrame(gl: GL10?) {
            if (program == 0 || oesTextureId == 0) {
                deliverPendingSnapshot(null)
                return
            }
            val st = synchronized(lock) { surfaceTexture }
            if (st == null) {
                deliverPendingSnapshot(null)
                return
            }

            var updatedNow = false
            if (frameAvailable.getAndSet(false)) {
                runCatching {
                    st.updateTexImage()
                    st.getTransformMatrix(stMatrix)
                    updatedNow = true
                }
            }

            if (updatedNow) {
                hasLatchedCurrentStreamFrame.set(true)
            }

            // Avoid rendering an empty/black OES texture before the new camera stream delivers its first frame
            if (!hasLatchedCurrentStreamFrame.get()) {
                deliverPendingSnapshot(null)
                return
            }

            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            val currentPro = proSettings
            val isPro = proEnabled
            val effectiveLutPath = (if (isPro) currentPro.customLutPath else null)
                ?.takeIf { it.isNotBlank() }
                ?: currentPack.customLutPath?.takeIf { it.isNotBlank() }
            syncLutTextureIfNeeded(effectiveLutPath)

            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            if (lutTextureId != 0 && uploadedLutSize >= 2f) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTextureId)
            }

            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

            val swappedAxes = abs(stMatrix[1]) > abs(stMatrix[0])
            val displayW = if (swappedAxes) bufferSize.height.toFloat() else bufferSize.width.toFloat()
            val displayH = if (swappedAxes) bufferSize.width.toFloat() else bufferSize.height.toFloat()
            val viewAspect = viewportWidth.toFloat() / viewportHeight.toFloat()
            val bufferAspect = if (displayH > 0f) displayW / displayH else 1f

            val (cropScaleX, cropScaleY) = if (bufferAspect > viewAspect) {
                (viewAspect / bufferAspect) to 1f
            } else {
                1f to (bufferAspect / viewAspect)
            }

            val elapsedSec = (System.nanoTime() - startTimeNanos) / 1_000_000_000f
            val loupeZoom = if (isPro && focusLoupeActive && currentPro.focusLoupeEnabled) {
                currentPro.focusLoupeZoom.coerceIn(2f, 4f)
            } else {
                1f
            }

            GLES20.glUniformMatrix4fv(uTexMatrixLoc, 1, false, stMatrix, 0)
            GLES20.glUniform2f(uCropScaleLoc, cropScaleX, cropScaleY)
            GLES20.glUniform2f(uTexelSizeLoc, 1f / viewportWidth, 1f / viewportHeight)
            GLES20.glUniform1i(uTextureLoc, 0)
            GLES20.glUniform1f(uTimeLoc, elapsedSec)
            GLES20.glUniform1f(uFocusLoupeZoomLoc, loupeZoom)

            FilmShaderRenderer.bindFilmPackUniforms(program, currentPack)
            FilmShaderRenderer.bindProModeUniforms(
                program = program,
                proEnabled = isPro,
                settings = currentPro,
                lutSize = uploadedLutSize,
                includeLiveAssists = true
            )

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            // If a camera-flip transition snapshot was requested, read back a fast downscaled frame
            if (pendingSnapshotCallback != null) {
                val snap = readDownscaledFramebufferSnapshot(viewportWidth, viewportHeight)
                deliverPendingSnapshot(snap)
            }

            // Notify UI once the newly bound stream has rendered its very first live frame
            if (updatedNow && awaitingStreamFirstFrame.compareAndSet(true, false)) {
                val listener = onNextStreamFirstFrame
                onNextStreamFirstFrame = null
                if (listener != null) {
                    mainHandler.post(listener)
                }
            }
        }

        private fun deliverPendingSnapshot(bitmap: Bitmap?) {
            val cb = pendingSnapshotCallback ?: return
            pendingSnapshotCallback = null
            cb(bitmap)
        }

        private fun readDownscaledFramebufferSnapshot(w: Int, h: Int): Bitmap? {
            if (w <= 0 || h <= 0) return null
            return runCatching {
                val pixelCount = w * h
                val buffer = ByteBuffer.allocateDirect(pixelCount * 4).order(ByteOrder.nativeOrder())
                GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
                buffer.rewind()
                val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                raw.copyPixelsFromBuffer(buffer)

                // Flip vertically (OpenGL origin is bottom-left) and downscale in one pass for instant soft blur
                val targetLongEdge = 160f
                val scale = (targetLongEdge / maxOf(w, h).toFloat()).coerceAtMost(1f)
                val transformMatrix = android.graphics.Matrix().apply {
                    postScale(scale, -scale)
                }
                val small = Bitmap.createBitmap(raw, 0, 0, w, h, transformMatrix, true)
                raw.recycle()
                small
            }.getOrNull()
        }

        private fun syncLutTextureIfNeeded(requestedPath: String?) {
            if (requestedPath == uploadedLutPath) return
            uploadedLutPath = requestedPath
            if (requestedPath.isNullOrBlank() || lutTextureId == 0) {
                uploadedLutSize = 0f
                return
            }
            val parsed = CubeLutParser.parseFile(File(requestedPath))
            if (parsed == null) {
                uploadedLutSize = 0f
                return
            }
            try {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTextureId)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, parsed.packedBitmap, 0)
                uploadedLutSize = parsed.size.toFloat()
            } finally {
                if (!parsed.packedBitmap.isRecycled) parsed.packedBitmap.recycle()
            }
        }

        private fun fulfillPendingRequestIfReady() {
            if (oesTextureId == 0) return
            val request = synchronized(lock) {
                pendingRequest.also { pendingRequest = null }
            } ?: return

            val freshSt = SurfaceTexture(oesTextureId).apply {
                setDefaultBufferSize(request.resolution.width, request.resolution.height)
                // Lockstep rendering: trigger GL render strictly when the camera sensor pushes a frame
                setOnFrameAvailableListener {
                    frameAvailable.set(true)
                    glView.requestRender()
                }
            }
            val surface = Surface(freshSt)

            val oldSurface: Surface?
            val oldSt: SurfaceTexture?
            synchronized(lock) {
                oldSurface = activeSurface
                oldSt = surfaceTexture
                activeSurface = surface
                surfaceTexture = freshSt
                bufferSize = request.resolution
                Matrix.setIdentityM(stMatrix, 0)
                frameAvailable.set(false)
                hasLatchedCurrentStreamFrame.set(false)
                awaitingStreamFirstFrame.set(true)
            }

            oldSurface?.release()
            oldSt?.setOnFrameAvailableListener(null)
            oldSt?.release()

            val executor = ContextCompat.getMainExecutor(glView.context)
            request.provideSurface(surface, executor) {
                synchronized(lock) {
                    if (activeSurface === surface) {
                        activeSurface = null
                    }
                }
                surface.release()
            }
        }

        fun release() {
            val oldSurface: Surface?
            val oldSt: SurfaceTexture?
            synchronized(lock) {
                pendingRequest?.willNotProvideSurface()
                pendingRequest = null
                oldSurface = activeSurface
                activeSurface = null
                oldSt = surfaceTexture
                surfaceTexture = null
                frameAvailable.set(false)
                hasLatchedCurrentStreamFrame.set(false)
                awaitingStreamFirstFrame.set(false)
            }
            deliverPendingSnapshot(null)
            onNextStreamFirstFrame = null
            oldSurface?.release()
            oldSt?.setOnFrameAvailableListener(null)
            oldSt?.release()
            if (oesTextureId != 0 || lutTextureId != 0) {
                GLES20.glDeleteTextures(2, intArrayOf(oesTextureId, lutTextureId), 0)
                oesTextureId = 0
                lutTextureId = 0
                uploadedLutPath = null
                uploadedLutSize = 0f
            }
            if (program != 0) {
                GLES20.glDeleteProgram(program)
                program = 0
            }
        }
    }
}
