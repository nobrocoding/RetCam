package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.graphics.PolaroidFrameCompositor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Exports a Polaroid composite JPEG (with the film stock name, capture date, and credit line
 * burned onto the bottom chin) to the user's shared Pictures/RetCam gallery via MediaStore.
 */
object PrintMediaExporter {

    /**
     * Saves the stamped Polaroid print into MediaStore and returns its content [Uri] so callers
     * can launch it directly in the device's system Gallery/Photos app.
     */
    suspend fun saveCompositeToGallery(context: Context, print: PrintEntity): Uri? =
        withContext(Dispatchers.IO) {
            runCatching {
                val renderedBitmap = renderStampedExportBitmap(print)
                val fallbackFile = File(print.compositePath).takeIf { it.exists() }
                    ?: File(print.imagePath).takeIf { it.exists() }

                if (renderedBitmap == null && fallbackFile == null) {
                    return@withContext null
                }

                try {
                    val filename = "RetCam_${print.createdAt}.jpg"
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RetCam")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }

                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext null

                    val wrote = resolver.openOutputStream(uri)?.use { out ->
                        if (renderedBitmap != null) {
                            renderedBitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
                            out.flush()
                            true
                        } else {
                            fallbackFile!!.inputStream().use { input ->
                                input.copyTo(out)
                            }
                            true
                        }
                    } ?: false

                    if (!wrote) {
                        runCatching { resolver.delete(uri, null, null) }
                        return@withContext null
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    }
                    uri
                } finally {
                    renderedBitmap?.let { if (!it.isRecycled) it.recycle() }
                }
            }.getOrNull()
        }

    /**
     * Opens a MediaStore-saved Polaroid print directly in the device's system Gallery/Photos app.
     */
    fun openInSystemGallery(context: Context, imageUri: Uri) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(imageUri, "image/jpeg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(viewIntent)
        }.onFailure {
            val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(imageUri, "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
    }

    /**
     * Re-renders the Polaroid composite from the clean graded photo file with the film stock name
     * and capture date burned directly onto the bottom chin so every exported photo has them baked in.
     */
    private suspend fun renderStampedExportBitmap(print: PrintEntity): Bitmap? {
        val emulsionFile = File(print.imagePath).takeIf { it.exists() } ?: return null
        val decoded = BitmapFactory.decodeFile(emulsionFile.absolutePath) ?: return null
        return try {
            PolaroidFrameCompositor.composite(
                gradedPhoto = decoded,
                aspectFormat = print.resolvedAspectFormat,
                filmPackName = print.filmPackName,
                createdAt = print.createdAt
            )
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }
}
