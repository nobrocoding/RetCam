package com.example.graphics

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.AttributeSet
import android.util.Log
import com.example.data.model.FilmPack
import com.example.data.model.ProSettings
import java.io.File
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Hardware-accelerated OpenGL ES 2.0 [GLSurfaceView] dedicated to real-time (< 5 ms / 60 fps)
 * Film Pack Creator previews.
 *
 * All 3 embedded sample photos are uploaded to GPU texture memory once; dragging the ridged dial
 * updates a lock-free [FilmPack] snapshot and calls [requestRender] under [RENDERMODE_WHEN_DIRTY],
 * pushing updated uniforms directly through [FilmShaderRenderer] with zero Bitmap allocations or
 * offscreen EGL readbacks.
 */
class SamplePreviewGLView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private val renderer = SamplePreviewRenderer()
    private var isResumed = false

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        // Render above the underlying CameraGLView SurfaceView while staying below Compose overlays
        setZOrderMediaOverlay(true)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    /**
     * Provides the 3 base sample [Bitmap]s to upload once to GPU texture memory.
     */
    fun setSampleBitmaps(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        val changed = renderer.setSampleBitmaps(bitmaps)
        if (changed) {
            requestRender()
        }
    }

    /**
     * Switches the active sample scene (`0 = Coast`, `1 = Portrait`, `2 = Café`) in 0 ms
     * without re-uploading any textures.
     */
    fun setActiveSampleIndex(index: Int) {
        if (renderer.setActiveSampleIndex(index)) {
            requestRender()
        }
    }

    /**
     * Updates the shader uniforms immediately and schedules a single GPU frame render.
     * Safe to invoke synchronously on every `onHorizontalDrag` pointer event at 60+ Hz.
     */
    fun updateFilmPack(pack: FilmPack) {
        renderer.updateFilmPack(pack)
        requestRender()
    }

    fun safeOnResume() {
        if (!isResumed) {
            isResumed = true
            onResume()
            requestRender()
        }
    }

    fun safeOnPause() {
        if (isResumed) {
            isResumed = false
            onPause()
        }
    }

    fun releaseResources() {
        queueEvent { renderer.releaseGl() }
    }

    private class SamplePreviewRenderer : Renderer {

        private val vertexBuffer: FloatBuffer = FilmShaderRenderer.createFloatBuffer(QUAD_VERTICES)
        private val texCoordBuffer: FloatBuffer = FilmShaderRenderer.createFloatBuffer(QUAD_TEX_COORDS)
        private val identityMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

        @Volatile
        private var currentPack: FilmPack = FilmPack(
            id = "creator_live_preview",
            name = "Custom Lab",
            category = "Custom"
        )

        @Volatile
        private var activeSampleIndex: Int = 0

        @Volatile
        private var pendingSamples: List<Bitmap> = emptyList()

        // GL-thread-only state
        private var programId: Int = 0
        private val sampleTextures = IntArray(MAX_SAMPLES)
        private val sampleWidths = IntArray(MAX_SAMPLES)
        private val sampleHeights = IntArray(MAX_SAMPLES)
        private var uploadedCount: Int = 0
        private var uploadedSamplesRef: List<Bitmap>? = null

        private val lutTexture = IntArray(1)
        private var loadedLutPath: String? = null
        private var loadedLutSize: Float = 0f

        private var viewWidth: Int = 1
        private var viewHeight: Int = 1

        // Cached static vertex/core uniform handles
        private var aPositionLoc: Int = -1
        private var aTexCoordLoc: Int = -1
        private var uTexMatrixLoc: Int = -1
        private var uCropScaleLoc: Int = -1
        private var uTexelSizeLoc: Int = -1
        private var uTextureLoc: Int = -1
        private var uTimeLoc: Int = -1
        private var uFocusLoupeZoomLoc: Int = -1

        fun setSampleBitmaps(bitmaps: List<Bitmap>): Boolean {
            if (pendingSamples === bitmaps) return false
            pendingSamples = bitmaps
            return true
        }

        fun setActiveSampleIndex(index: Int): Boolean {
            val clamped = index.coerceIn(0, MAX_SAMPLES - 1)
            if (activeSampleIndex == clamped) return false
            activeSampleIndex = clamped
            return true
        }

        fun updateFilmPack(pack: FilmPack) {
            currentPack = pack
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.08f, 0.08f, 0.09f, 1.0f)

            // Reset GL handles in case EGL context was recreated
            programId = 0
            uploadedCount = 0
            uploadedSamplesRef = null
            loadedLutPath = null
            loadedLutSize = 0f

            runCatching {
                programId = FilmShaderRenderer.createProgram(
                    FilmShaderSource.VERTEX_SHADER,
                    FilmShaderSource.FRAGMENT_SHADER_2D
                )
            }.onFailure { err ->
                Log.e(TAG, "Failed to compile live preview shader program", err)
                programId = 0
                return
            }

            aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
            aTexCoordLoc = GLES20.glGetAttribLocation(programId, "aTexCoord")
            uTexMatrixLoc = GLES20.glGetUniformLocation(programId, "uTexMatrix")
            uCropScaleLoc = GLES20.glGetUniformLocation(programId, "uCropScale")
            uTexelSizeLoc = GLES20.glGetUniformLocation(programId, "uTexelSize")
            uTextureLoc = GLES20.glGetUniformLocation(programId, "uTexture")
            uTimeLoc = GLES20.glGetUniformLocation(programId, "uTime")
            uFocusLoupeZoomLoc = GLES20.glGetUniformLocation(programId, "uFocusLoupeZoom")

            GLES20.glGenTextures(MAX_SAMPLES, sampleTextures, 0)
            for (i in 0 until MAX_SAMPLES) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sampleTextures[i])
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            }

            GLES20.glGenTextures(1, lutTexture, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTexture[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

            uploadSamplesIfNeeded()
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
        }

        override fun onDrawFrame(gl: GL10?) {
            if (programId == 0) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                return
            }

            uploadSamplesIfNeeded()
            if (uploadedCount <= 0) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                return
            }

            val pack = currentPack
            syncCustomLutIfNeeded(pack.customLutPath)

            val idx = activeSampleIndex.coerceIn(0, uploadedCount - 1)
            val srcW = sampleWidths[idx].coerceAtLeast(1)
            val srcH = sampleHeights[idx].coerceAtLeast(1)

            // Center-crop source bitmap aspect into the Polaroid viewport aspect (ContentScale.Crop)
            val srcAspect = srcW.toFloat() / srcH.toFloat()
            val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
            val cropScaleX: Float
            val cropScaleY: Float
            if (viewAspect > srcAspect) {
                cropScaleX = 1f
                cropScaleY = (srcAspect / viewAspect).coerceIn(0.01f, 1f)
            } else {
                cropScaleX = (viewAspect / srcAspect).coerceIn(0.01f, 1f)
                cropScaleY = 1f
            }

            GLES20.glUseProgram(programId)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sampleTextures[idx])
            GLES20.glUniform1i(uTextureLoc, 0)

            if (loadedLutSize >= 2f && lutTexture[0] != 0) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTexture[0])
            }

            GLES20.glUniformMatrix4fv(uTexMatrixLoc, 1, false, identityMatrix, 0)
            GLES20.glUniform2f(uCropScaleLoc, cropScaleX, cropScaleY)
            GLES20.glUniform2f(uTexelSizeLoc, 1f / srcW, 1f / srcH)
            GLES20.glUniform1f(uTimeLoc, (idx + 1) * 1.37f)
            GLES20.glUniform1f(uFocusLoupeZoomLoc, 1f)

            FilmShaderRenderer.bindFilmPackUniforms(programId, pack)
            FilmShaderRenderer.bindProModeUniforms(
                program = programId,
                proEnabled = false,
                settings = ProSettings.Default,
                lutSize = loadedLutSize,
                includeLiveAssists = false
            )

            vertexBuffer.position(0)
            texCoordBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPositionLoc)
            GLES20.glVertexAttribPointer(aPositionLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(aTexCoordLoc)
            GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            GLES20.glDisableVertexAttribArray(aPositionLoc)
            GLES20.glDisableVertexAttribArray(aTexCoordLoc)
        }

        private fun uploadSamplesIfNeeded() {
            val samples = pendingSamples
            if (samples.isEmpty() || samples === uploadedSamplesRef) return

            val count = samples.size.coerceAtMost(MAX_SAMPLES)
            var validUploaded = 0
            for (i in 0 until count) {
                val bmp = samples[i]
                if (bmp.isRecycled) continue
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sampleTextures[validUploaded])
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                sampleWidths[validUploaded] = bmp.width
                sampleHeights[validUploaded] = bmp.height
                validUploaded++
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            uploadedCount = validUploaded
            uploadedSamplesRef = samples
        }

        private fun syncCustomLutIfNeeded(lutPath: String?) {
            val normalized = lutPath?.takeIf { it.isNotBlank() }
            if (normalized == loadedLutPath) return

            loadedLutPath = normalized
            loadedLutSize = 0f
            if (normalized == null || lutTexture[0] == 0) return

            val parsed = runCatching { CubeLutParser.parseFile(File(normalized)) }.getOrNull() ?: return
            try {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTexture[0])
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, parsed.packedBitmap, 0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
                loadedLutSize = parsed.size.toFloat()
            } finally {
                if (!parsed.packedBitmap.isRecycled) {
                    parsed.packedBitmap.recycle()
                }
            }
        }

        fun releaseGl() {
            if (sampleTextures.any { it != 0 }) {
                GLES20.glDeleteTextures(MAX_SAMPLES, sampleTextures, 0)
                sampleTextures.fill(0)
            }
            if (lutTexture[0] != 0) {
                GLES20.glDeleteTextures(1, lutTexture, 0)
                lutTexture[0] = 0
            }
            if (programId != 0) {
                GLES20.glDeleteProgram(programId)
                programId = 0
            }
            uploadedCount = 0
            uploadedSamplesRef = null
            loadedLutPath = null
            loadedLutSize = 0f
        }
    }

    companion object {
        private const val TAG = "SamplePreviewGLView"
        private const val MAX_SAMPLES = 3

        private val QUAD_VERTICES = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f
        )

        // Flip V relative to offscreen PBuffer readback because Android Bitmaps uploaded via
        // GLUtils.texImage2D have row 0 (top of image) at V = 0, while OpenGL NDC y = +1 is top.
        private val QUAD_TEX_COORDS = floatArrayOf(
            0f, 1f,
            1f, 1f,
            0f, 0f,
            1f, 0f
        )
    }
}
