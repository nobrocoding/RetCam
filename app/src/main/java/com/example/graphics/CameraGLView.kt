package com.example.graphics

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Size
import android.view.Surface
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.core.content.ContextCompat
import com.example.data.model.FilmPack
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Hardware-accelerated OpenGL ES 2.0 live viewfinder for CameraX.
 * Receives frames directly into an OES [SurfaceTexture] and renders them center-cropped 1:1
 * through the exact [FilmShaderSource.FRAGMENT_SHADER_OES] grading pipeline in real time.
 */
class CameraGLView(context: Context) : GLSurfaceView(context) {

    private val renderer: CameraGLRenderer

    init {
        setEGLContextClientVersion(2)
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

    fun releaseResources() {
        queueEvent { renderer.release() }
    }

    private class CameraGLRenderer(
        private val glView: GLSurfaceView
    ) : Renderer {

        private val lock = Any()
        private var program = 0
        private var oesTextureId = 0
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

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            oesTextureId = textures[0]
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

            val oldSt: SurfaceTexture?
            synchronized(lock) {
                oldSt = surfaceTexture
                surfaceTexture = SurfaceTexture(oesTextureId).apply {
                    setOnFrameAvailableListener {
                        frameAvailable.set(true)
                        glView.requestRender()
                    }
                }
            }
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
            val st = synchronized(lock) { surfaceTexture } ?: return

            if (frameAvailable.getAndSet(false)) {
                runCatching {
                    st.updateTexImage()
                    st.getTransformMatrix(stMatrix)
                }
            }

            if (program == 0 || oesTextureId == 0) return

            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)

            val posHandle = GLES20.glGetAttribLocation(program, "aPosition")
            val texHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

            // Compute distortion-free center crop scale accounting for sensor rotation in stMatrix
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

            FilmShaderRenderer.bindFilmPackUniforms(program, currentPack)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }

        private fun fulfillPendingRequestIfReady() {
            if (oesTextureId == 0) return
            val request = synchronized(lock) {
                pendingRequest.also { pendingRequest = null }
            } ?: return

            // Recreate SurfaceTexture bound to the existing OES texture so front/rear camera flips
            // and returning from review/gallery never collide with a previous BufferQueue producer.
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
            if (oesTextureId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
                oesTextureId = 0
            }
            if (program != 0) {
                GLES20.glDeleteProgram(program)
                program = 0
            }
        }
    }
}
