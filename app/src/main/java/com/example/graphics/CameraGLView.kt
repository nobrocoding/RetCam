package com.example.graphics

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Size
import android.view.Surface
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.core.content.ContextCompat
import com.example.data.model.FilmPack
import com.example.data.model.ProSettings
import java.io.File
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Hardware-accelerated OpenGL ES 2.0 live viewfinder for CameraX.
 * Renders frames through [FilmShaderSource.FRAGMENT_SHADER_OES] with live FilmPack grading,
 * Pro Mode color profiles, custom 3D `.cube` LUTs, Focus Peaking, Zebra Stripes, and MF Loupe.
 */
class CameraGLView(context: Context) : GLSurfaceView(context) {

    private val renderer: CameraGLRenderer
    private var isPaused = false

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        preserveEGLContextOnPause = true
        renderer = CameraGLRenderer(this)
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    val surfaceProvider: Preview.SurfaceProvider = Preview.SurfaceProvider { request ->
        renderer.attachSurfaceRequest(request)
    }

    fun setFilmPack(pack: FilmPack) {
        renderer.updateFilmPack(pack)
        requestRender()
    }

    fun setProState(
        enabled: Boolean,
        settings: ProSettings,
        focusLoupeActive: Boolean
    ) {
        renderer.updateProState(enabled, settings, focusLoupeActive)
        requestRender()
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
        queueEvent { renderer.release() }
    }

    private class CameraGLRenderer(
        private val glView: GLSurfaceView
    ) : Renderer {

        private val lock = Any()
        private var program = 0
        private var oesTextureId = 0
        private var lutTextureId = 0
        private var uploadedLutPath: String? = null
        private var uploadedLutSize: Float = 0f

        private var surfaceTexture: SurfaceTexture? = null
        private var activeSurface: Surface? = null
        private var pendingRequest: SurfaceRequest? = null

        private var bufferSize: Size = Size(1, 1)
        private var viewportWidth = 1
        private var viewportHeight = 1
        private var startTimeNanos = System.nanoTime()

        private val frameAvailable = AtomicBoolean(false)
        private val stMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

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
            glView.requestRender()
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            if (program == 0 || oesTextureId == 0) return
            val st = synchronized(lock) { surfaceTexture } ?: return

            if (frameAvailable.getAndSet(false)) {
                runCatching {
                    st.updateTexImage()
                    st.getTransformMatrix(stMatrix)
                }
            }

            val currentPro = proSettings
            val isPro = proEnabled
            syncLutTextureIfNeeded(if (isPro) currentPro.customLutPath else null)

            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            if (lutTextureId != 0 && uploadedLutSize >= 2f) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTextureId)
            }

            val posHandle = GLES20.glGetAttribLocation(program, "aPosition")
            val texHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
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

            GLES20.glUniformMatrix4fv(
                GLES20.glGetUniformLocation(program, "uTexMatrix"),
                1,
                false,
                stMatrix,
                0
            )
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uCropScale"), cropScaleX, cropScaleY)
            GLES20.glUniform2f(
                GLES20.glGetUniformLocation(program, "uTexelSize"),
                1f / viewportWidth,
                1f / viewportHeight
            )
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), elapsedSec)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFocusLoupeZoom"), loupeZoom)

            FilmShaderRenderer.bindFilmPackUniforms(program, currentPack)
            FilmShaderRenderer.bindProModeUniforms(
                program = program,
                proEnabled = isPro,
                settings = currentPro,
                lutSize = uploadedLutSize,
                includeLiveAssists = true
            )

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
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
            glView.requestRender()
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
            }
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
