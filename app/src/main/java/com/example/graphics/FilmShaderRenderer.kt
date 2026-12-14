package com.example.graphics

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.data.model.FilmPack
import com.example.data.model.FocusPeakingColor
import com.example.data.model.ProColorProfile
import com.example.data.model.ProSettings
import com.example.data.model.ZebraMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Offscreen hardware-accelerated OpenGL ES 2.0 renderer that processes a captured bitmap through
 * [FilmShaderSource.FRAGMENT_SHADER_2D], applying both the loaded [FilmPack] and optional Pro Mode
 * color profile / Kelvin / Tint / Contrast / Saturation / Sharpness / custom `.cube` LUT settings.
 */
object FilmShaderRenderer {

    private const val TAG = "FilmShaderRenderer"

    private val QUAD_VERTICES = floatArrayOf(
        -1f, -1f,
        1f, -1f,
        -1f, 1f,
        1f, 1f
    )

    private val QUAD_TEX_COORDS = floatArrayOf(
        0f, 0f,
        1f, 0f,
        0f, 1f,
        1f, 1f
    )

    private val eglLock = Any()

    suspend fun renderSquareBitmap(
        source: Bitmap,
        pack: FilmPack,
        proModeEnabled: Boolean = false,
        proSettings: ProSettings = ProSettings.Default
    ): Bitmap = withContext(Dispatchers.Default) {
        synchronized(eglLock) {
            runCatching {
                renderWithEgl(source, pack, proModeEnabled, proSettings)
            }.onFailure { error ->
                Log.e(TAG, "Offscreen EGL render failed; returning original bitmap", error)
            }.getOrElse {
                source.copy(Bitmap.Config.ARGB_8888, false)
            }
        }
    }

    /**
     * Renders a batch of same-sized preview bitmaps through [FilmShaderSource.FRAGMENT_SHADER_2D]
     * using a single shared EGL context & shader program so switching film packs updates all 3
     * sample previews in ~15-25ms.
     */
    suspend fun renderBatchBitmaps(
        sources: List<Bitmap>,
        pack: FilmPack
    ): List<Bitmap> = withContext(Dispatchers.Default) {
        if (sources.isEmpty()) return@withContext emptyList()
        synchronized(eglLock) {
            runCatching {
                renderBatchWithEgl(sources, pack)
            }.onFailure { error ->
                Log.e(TAG, "Batch EGL render failed; returning ungraded copies", error)
            }.getOrElse {
                sources.map { it.copy(Bitmap.Config.ARGB_8888, false) }
            }
        }
    }

    private fun renderBatchWithEgl(
        sources: List<Bitmap>,
        pack: FilmPack
    ): List<Bitmap> {
        val width = sources.first().width
        val height = sources.first().height
        if (sources.any { it.width != width || it.height != height }) {
            return sources.map { renderWithEgl(it, pack, false, ProSettings.Default) }
        }

        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var program = 0
        val textures = IntArray(2)
        var parsedLut: ParsedCubeLut? = null

        try {
            if (!pack.customLutPath.isNullOrBlank()) {
                parsedLut = CubeLutParser.parseFile(File(pack.customLutPath))
            }
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }

            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "Unable to initialize EGL14" }

            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            check(
                EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) &&
                    numConfigs[0] > 0 && configs[0] != null
            ) { "Unable to find RGB8888 EGLConfig" }

            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
            )
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            check(context != EGL14.EGL_NO_CONTEXT) { "Unable to create EGLContext" }

            val surfaceAttribs = intArrayOf(
                EGL14.EGL_WIDTH, width,
                EGL14.EGL_HEIGHT, height,
                EGL14.EGL_NONE
            )
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], surfaceAttribs, 0)
            check(surface != EGL14.EGL_NO_SURFACE) { "Unable to create EGL PBuffer surface" }
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent failed" }

            program = createProgram(FilmShaderSource.VERTEX_SHADER, FilmShaderSource.FRAGMENT_SHADER_2D)
            GLES20.glUseProgram(program)

            GLES20.glGenTextures(2, textures, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            var lutSize = 0f
            if (parsedLut != null) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[1])
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, parsedLut.packedBitmap, 0)
                lutSize = parsedLut.size.toFloat()
            }

            GLES20.glViewport(0, 0, width, height)

            val vertexBuffer = createFloatBuffer(QUAD_VERTICES)
            val texBuffer = createFloatBuffer(QUAD_TEX_COORDS)
            val posHandle = GLES20.glGetAttribLocation(program, "aPosition")
            val texHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texBuffer)

            val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, identity, 0)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uCropScale"), 1f, 1f)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uTexelSize"), 1f / width, 1f / height)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFocusLoupeZoom"), 1f)

            bindFilmPackUniforms(program, pack)
            bindProModeUniforms(
                program = program,
                proEnabled = false,
                settings = ProSettings.Default,
                lutSize = lutSize,
                includeLiveAssists = false
            )

            val timeLoc = GLES20.glGetUniformLocation(program, "uTime")
            val pixelBuffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
            val outputs = ArrayList<Bitmap>(sources.size)

            sources.forEachIndexed { idx, src ->
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, src, 0)
                GLES20.glUniform1f(timeLoc, (idx + 1) * 1.37f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GLES20.glFinish()

                pixelBuffer.rewind()
                GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuffer)
                pixelBuffer.rewind()

                val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                output.copyPixelsFromBuffer(pixelBuffer)
                outputs += output
            }

            return outputs
        } finally {
            parsedLut?.packedBitmap?.let { if (!it.isRecycled) it.recycle() }
            if (textures[0] != 0 || textures[1] != 0) GLES20.glDeleteTextures(2, textures, 0)
            if (program != 0) GLES20.glDeleteProgram(program)
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    display,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglReleaseThread()
            }
        }
    }

    private fun renderWithEgl(
        source: Bitmap,
        pack: FilmPack,
        proModeEnabled: Boolean,
        proSettings: ProSettings
    ): Bitmap {
        val width = source.width
        val height = source.height

        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var program = 0
        val textures = IntArray(2) // [0] = source photo, [1] = optional 3D LUT texture
        var parsedLut: ParsedCubeLut? = null

        try {
            val effectiveLutPath = (if (proModeEnabled) proSettings.customLutPath else null)
                ?.takeIf { it.isNotBlank() }
                ?: pack.customLutPath?.takeIf { it.isNotBlank() }
            if (effectiveLutPath != null) {
                parsedLut = CubeLutParser.parseFile(File(effectiveLutPath))
            }

            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }

            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "Unable to initialize EGL14" }

            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            check(
                EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) &&
                    numConfigs[0] > 0 && configs[0] != null
            ) { "Unable to find RGB8888 EGLConfig" }

            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
            )
            context = EGL14.eglCreateContext(
                display,
                configs[0],
                EGL14.EGL_NO_CONTEXT,
                contextAttribs,
                0
            )
            check(context != EGL14.EGL_NO_CONTEXT) { "Unable to create EGLContext" }

            val surfaceAttribs = intArrayOf(
                EGL14.EGL_WIDTH, width,
                EGL14.EGL_HEIGHT, height,
                EGL14.EGL_NONE
            )
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], surfaceAttribs, 0)
            check(surface != EGL14.EGL_NO_SURFACE) { "Unable to create EGL PBuffer surface" }

            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent failed" }

            program = createProgram(FilmShaderSource.VERTEX_SHADER, FilmShaderSource.FRAGMENT_SHADER_2D)
            GLES20.glUseProgram(program)

            GLES20.glGenTextures(2, textures, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, source, 0)

            var lutSize = 0f
            if (parsedLut != null) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[1])
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, parsedLut.packedBitmap, 0)
                lutSize = parsedLut.size.toFloat()
            }

            GLES20.glViewport(0, 0, width, height)

            val vertexBuffer = createFloatBuffer(QUAD_VERTICES)
            val texBuffer = createFloatBuffer(QUAD_TEX_COORDS)

            val posHandle = GLES20.glGetAttribLocation(program, "aPosition")
            val texHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texBuffer)

            val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, identity, 0)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uCropScale"), 1f, 1f)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uTexelSize"), 1f / width, 1f / height)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), (System.nanoTime() % 10000L) / 1000f)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFocusLoupeZoom"), 1f)

            bindFilmPackUniforms(program, pack)
            bindProModeUniforms(
                program = program,
                proEnabled = proModeEnabled,
                settings = proSettings,
                lutSize = lutSize,
                includeLiveAssists = false
            )

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glFinish()

            val pixelBuffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuffer)
            pixelBuffer.rewind()

            val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            output.copyPixelsFromBuffer(pixelBuffer)
            return output
        } finally {
            parsedLut?.packedBitmap?.let { if (!it.isRecycled) it.recycle() }
            if (textures[0] != 0 || textures[1] != 0) GLES20.glDeleteTextures(2, textures, 0)
            if (program != 0) GLES20.glDeleteProgram(program)
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    display,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglReleaseThread()
            }
        }
    }

    internal fun bindFilmPackUniforms(program: Int, pack: FilmPack) {
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uExposureBias"), pack.exposureBias)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uContrast"), pack.contrast)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSaturation"), pack.saturation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uWarmth"), pack.warmth)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTint"), pack.tint)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uLiftedBlacks"), pack.liftedBlacks)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uGrainIntensity"), pack.grainIntensity)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVignette"), pack.vignette)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHalation"), pack.halation)
        GLES20.glUniform1f(
            GLES20.glGetUniformLocation(program, "uIsMonochrome"),
            if (pack.isMonochrome) 1f else 0f
        )
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uDoubleVisionOffset"), pack.doubleVisionOffset)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVhsScanlines"), pack.vhsScanlines)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uDirectFlashFalloff"), pack.directFlashFalloff)
    }

    internal fun bindProModeUniforms(
        program: Int,
        proEnabled: Boolean,
        settings: ProSettings,
        lutSize: Float,
        includeLiveAssists: Boolean
    ) {
        GLES20.glUniform1f(
            GLES20.glGetUniformLocation(program, "uProEnabled"),
            if (proEnabled) 1f else 0f
        )
        // Subtle Kelvin warmth bias around neutral 5500K so manual WB stays visually responsive
        // even on hardware/emulator cameras that ignore Camera2 COLOR_CORRECTION_GAINS
        val wbWarmth = if (proEnabled && !settings.wbAuto) {
            ((settings.wbKelvin - 5500f) / 3000f).coerceIn(-0.95f, 0.95f) * 0.65f
        } else {
            0f
        }
        val tintShift = if (proEnabled) settings.tintShift.coerceIn(-1f, 1f) * 0.7f else 0f
        val profileVal = when (settings.colorProfile) {
            ProColorProfile.STANDARD -> 0f
            ProColorProfile.FLAT_LOG -> 1f
            ProColorProfile.MONOCHROME -> 2f
        }
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uProWbWarmth"), wbWarmth)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uProTintShift"), tintShift)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uProColorProfile"), profileVal)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uProContrast"), settings.contrastAdjust)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uProSaturation"), settings.saturationAdjust)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uProSharpness"), settings.sharpnessAdjust)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uLutTexture"), 1)
        GLES20.glUniform1f(
            GLES20.glGetUniformLocation(program, "uLutEnabled"),
            if (lutSize >= 2f) 1f else 0f
        )
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uLutSize"), lutSize)

        val peakingVal = if (proEnabled && includeLiveAssists) {
            when (settings.focusPeakingColor) {
                FocusPeakingColor.OFF -> 0f
                FocusPeakingColor.RED -> 1f
                FocusPeakingColor.YELLOW -> 2f
                FocusPeakingColor.GREEN -> 3f
            }
        } else {
            0f
        }
        val zebraVal = if (proEnabled && includeLiveAssists) {
            when (settings.zebraMode) {
                ZebraMode.OFF -> 0f
                ZebraMode.HIGHLIGHTS -> 1f
                ZebraMode.SHADOWS -> 2f
                ZebraMode.BOTH -> 3f
            }
        } else {
            0f
        }
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFocusPeakingMode"), peakingVal)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uZebraMode"), zebraVal)
    }

    internal fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)

        if (linkStatus[0] != GLES20.GL_TRUE) {
            val infoLog = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            error("GL program link failed: $infoLog")
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            val infoLog = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("GL shader compile failed ($type): $infoLog")
        }
        return shader
    }

    internal fun createFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
}
