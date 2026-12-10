package com.example.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.roundToInt

/**
 * Parses standard Adobe `.cube` 3D LUT files into a 2D tiled RGBA [Bitmap] (width = N*N, height = N)
 * ready for hardware-accelerated trilinear lookup inside OpenGL ES 2.0 shaders.
 */
data class ParsedCubeLut(
    val title: String,
    val size: Int,
    val packedBitmap: Bitmap
)

object CubeLutParser {
    private const val TAG = "CubeLutParser"
    private const val MAX_GPU_LUT_SIZE = 17 // 17x17x17 -> 289x17 texture (fast & safe on every GLES 2.0 GPU)

    /**
     * Copies a user-selected `.cube` file from a SAF [Uri] into app-private storage so it persists
     * cleanly across restarts and presets without requiring storage permissions.
     */
    fun importLutFromUri(context: Context, uri: Uri): Pair<String, File>? {
        return runCatching {
            val displayName = resolveDisplayName(context, uri)
                ?.substringBeforeLast('.')
                ?.ifBlank { null }
                ?: "Custom LUT"
            val lutDir = File(context.filesDir, "luts").apply { mkdirs() }
            val safeFileName = "lut_${System.currentTimeMillis()}.cube"
            val destFile = File(lutDir, safeFileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            // Validate immediately by parsing
            val parsed = parseFile(destFile)
            if (parsed == null) {
                destFile.delete()
                return null
            }
            parsed.packedBitmap.recycle()
            val resolvedTitle = parsed.title.ifBlank { displayName }
            resolvedTitle to destFile
        }.onFailure { err ->
            Log.e(TAG, "Failed to import .cube LUT", err)
        }.getOrNull()
    }

    fun parseFile(file: File): ParsedCubeLut? {
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            FileInputStream(file).use { input ->
                parseStream(input, file.nameWithoutExtension)
            }
        }.onFailure { err ->
            Log.e(TAG, "Unable to parse .cube file: ${file.name}", err)
        }.getOrNull()
    }

    fun parseStream(input: InputStream, fallbackTitle: String = "Custom LUT"): ParsedCubeLut? {
        var title = fallbackTitle
        var lutSize = 0
        val domainMin = floatArrayOf(0f, 0f, 0f)
        val domainMax = floatArrayOf(1f, 1f, 1f)
        val values = ArrayList<Float>(17 * 17 * 17 * 3)

        BufferedReader(InputStreamReader(input)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line?.trim().orEmpty()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

                when {
                    trimmed.startsWith("TITLE", ignoreCase = true) -> {
                        val rawTitle = trimmed.substringAfter(" ").trim().trim('"')
                        if (rawTitle.isNotEmpty()) title = rawTitle
                    }

                    trimmed.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
                        lutSize = trimmed.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: 0
                    }

                    trimmed.startsWith("DOMAIN_MIN", ignoreCase = true) -> {
                        val parts = trimmed.split(Regex("\\s+"))
                        if (parts.size >= 4) {
                            domainMin[0] = parts[1].toFloatOrNull() ?: 0f
                            domainMin[1] = parts[2].toFloatOrNull() ?: 0f
                            domainMin[2] = parts[3].toFloatOrNull() ?: 0f
                        }
                    }

                    trimmed.startsWith("DOMAIN_MAX", ignoreCase = true) -> {
                        val parts = trimmed.split(Regex("\\s+"))
                        if (parts.size >= 4) {
                            domainMax[0] = parts[1].toFloatOrNull() ?: 1f
                            domainMax[1] = parts[2].toFloatOrNull() ?: 1f
                            domainMax[2] = parts[3].toFloatOrNull() ?: 1f
                        }
                    }

                    trimmed[0].isDigit() || trimmed[0] == '-' || trimmed[0] == '.' -> {
                        val parts = trimmed.split(Regex("\\s+"))
                        if (parts.size >= 3) {
                            val r = parts[0].toFloatOrNull()
                            val g = parts[1].toFloatOrNull()
                            val b = parts[2].toFloatOrNull()
                            if (r != null && g != null && b != null) {
                                values.add(r)
                                values.add(g)
                                values.add(b)
                            }
                        }
                    }
                }
            }
        }

        if (lutSize < 2 || lutSize > 128) return null
        val expectedFloats = lutSize * lutSize * lutSize * 3
        if (values.size < expectedFloats) return null

        val targetSize = lutSize.coerceAtMost(MAX_GPU_LUT_SIZE)
        val bitmap = Bitmap.createBitmap(targetSize * targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(targetSize * targetSize * targetSize)

        val rangeR = (domainMax[0] - domainMin[0]).takeIf { it > 1e-5f } ?: 1f
        val rangeG = (domainMax[1] - domainMin[1]).takeIf { it > 1e-5f } ?: 1f
        val rangeB = (domainMax[2] - domainMin[2]).takeIf { it > 1e-5f } ?: 1f

        // Pack slices horizontally along B: x = b * N + r, y = g
        for (bOut in 0 until targetSize) {
            val bSrc = ((bOut.toFloat() / (targetSize - 1)) * (lutSize - 1)).roundToInt()
                .coerceIn(0, lutSize - 1)
            for (gOut in 0 until targetSize) {
                val gSrc = ((gOut.toFloat() / (targetSize - 1)) * (lutSize - 1)).roundToInt()
                    .coerceIn(0, lutSize - 1)
                for (rOut in 0 until targetSize) {
                    val rSrc = ((rOut.toFloat() / (targetSize - 1)) * (lutSize - 1)).roundToInt()
                        .coerceIn(0, lutSize - 1)
                    // Standard .cube order: Red varies fastest, then Green, then Blue
                    val srcIdx = ((bSrc * lutSize + gSrc) * lutSize + rSrc) * 3
                    val rNorm = ((values[srcIdx] - domainMin[0]) / rangeR).coerceIn(0f, 1f)
                    val gNorm = ((values[srcIdx + 1] - domainMin[1]) / rangeG).coerceIn(0f, 1f)
                    val bNorm = ((values[srcIdx + 2] - domainMin[2]) / rangeB).coerceIn(0f, 1f)

                    val px = bOut * targetSize + rOut
                    val py = gOut
                    pixels[py * (targetSize * targetSize) + px] = Color.argb(
                        255,
                        (rNorm * 255f).roundToInt().coerceIn(0, 255),
                        (gNorm * 255f).roundToInt().coerceIn(0, 255),
                        (bNorm * 255f).roundToInt().coerceIn(0, 255)
                    )
                }
            }
        }

        bitmap.setPixels(pixels, 0, targetSize * targetSize, 0, 0, targetSize * targetSize, targetSize)
        return ParsedCubeLut(title = title, size = targetSize, packedBitmap = bitmap)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
