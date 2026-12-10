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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Offscreen hardware-accelerated OpenGL ES 2.0 renderer that processes a captured 1:1 square
 * bitmap through the exact [FilmShaderSource.FRAGMENT_SHADER_2D] pipeline for a given [FilmPack].
 */
object FilmShaderRenderer {

    private const val TAG = "FilmShaderRenderer"

    private val QUAD_VERTICES = floatArrayOf(
        -1f, -1f,
        1f, -1f,
        -1f, 1f,
        1f, 1f
    )

    // Flip Y on texture coordinates because glReadPixels reads bottom-up while Android Bitmap is top-down
    private val QUAD_TEX_COORDS = floatArrayOf(
        0f, 0f,
        1f, 0f,
        0f, 1f,
        1f, 1f
    )

    suspend fun renderSquareBitmap(
        source: Bitmap,
        pack: FilmPack
    ): Bitmap = withContext(Dispatchers.Default) {
        runCatching {
            renderWithEgl(source, pack)
        }.onFailure { error ->
            Log.e(TAG, "Offscreen EGL render failed; returning original bitmap", error)
        }.getOrElse {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }
    }

    private fun renderWithEgl(source: Bitmap, pack: FilmPack): Bitmap {
        val width = source.width
        val height = source.height

        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var program = 0
        val textures = IntArray(1)

        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }

            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "Unable to initialize EGL14" }

            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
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

            GLES20.glGenTextures(1, textures, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, source, 0)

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

            bindFilmPackUniforms(program, pack)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glFinish()

            val pixelBuffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuffer)
            pixelBuffer.rewind()

            val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            output.copyPixelsFromBuffer(pixelBuffer)
            return output
        } finally {
            if (textures[0] != 0) GLES20.glDeleteTextures(1, textures, 0)
            if (program != 0) GLES20.glDeleteProgram(program)
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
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
