package com.example.data.local

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * High-speed in-memory LRU thumbnail cache for Gallery prints.
 * Decodes ~512px downsampled thumbnails strictly on [Dispatchers.IO] and stores pre-wrapped
 * Compose [ImageBitmap] instances in RAM so `LazyVerticalGrid` scrolling hits RAM synchronously
 * with zero blank-card flicker and zero main-thread I/O.
 *
 * Crash-safety guarantees:
 * - Guards against `null` / blank paths, missing or corrupt files, recycled bitmaps, and `OutOfMemoryError`.
 * - Every file I/O, EXIF parse, decode, scale, and cache lookup is isolated inside `try / catch`
 *   using `supervisorScope` so one broken or huge image can never crash `GalleryViewModel` or `GalleryScreen`.
 */
object GalleryThumbnailCache {

    const val DEFAULT_THUMB_MAX_PX = 512

    private data class CachedThumb(
        val bitmap: Bitmap,
        val imageBitmap: ImageBitmap
    ) {
        fun isValid(): Boolean = !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0
    }

    private val maxCacheKb: Int = run {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxMemoryKb / 7).coerceIn(16 * 1024, 64 * 1024)
    }

    private val cache = object : LruCache<String, CachedThumb>(maxCacheKb) {
        override fun sizeOf(key: String, value: CachedThumb): Int {
            return try {
                if (value.bitmap.isRecycled) 1
                else (value.bitmap.allocationByteCount / 1024).coerceAtLeast(1)
            } catch (_: Throwable) {
                1
            }
        }
    }

    private val inFlightPaths = ConcurrentHashMap.newKeySet<String>()
    private val decodeSemaphore = Semaphore(permits = 4)

    /**
     * Synchronous, zero-I/O RAM lookup safe to call directly during Compose composition.
     * Automatically evicts and returns `null` if a cached bitmap was recycled or invalid.
     */
    fun getIfCached(imagePath: String?): ImageBitmap? {
        if (imagePath.isNullOrBlank()) return null
        return try {
            val cached = cache.get(imagePath) ?: return null
            if (cached.isValid()) {
                cached.imageBitmap
            } else {
                cache.remove(imagePath)
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Returns a cached thumbnail immediately or decodes a downsampled (~512px) thumbnail on
     * [Dispatchers.IO] and stores it in RAM. Never throws for missing, corrupt, or oversized files.
     */
    suspend fun loadOrGet(
        imagePath: String?,
        maxSizePx: Int = DEFAULT_THUMB_MAX_PX
    ): ImageBitmap? {
        if (imagePath.isNullOrBlank()) return null
        getIfCached(imagePath)?.let { return it }
        return withContext(Dispatchers.IO) {
            getIfCached(imagePath)?.let { return@withContext it }
            try {
                decodeSemaphore.withPermit {
                    getIfCached(imagePath)?.let { return@withPermit it }
                    val decoded = decodeDownsampledBitmap(imagePath, maxSizePx) ?: return@withPermit null
                    if (decoded.isRecycled || decoded.width <= 0 || decoded.height <= 0) {
                        return@withPermit null
                    }
                    val imageBitmap = decoded.asImageBitmap()
                    cache.put(imagePath, CachedThumb(decoded, imageBitmap))
                    imageBitmap
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
        }
    }

    /**
     * Preloads a list of print paths into RAM in parallel on [Dispatchers.IO] with bounded
     * concurrency (`supervisorScope`) so one missing, corrupt, or oversized print never cancels
     * sibling preloads or crashes `GalleryViewModel` / `GalleryScreen`.
     */
    suspend fun preloadPaths(
        paths: List<String?>,
        maxSizePx: Int = DEFAULT_THUMB_MAX_PX
    ) {
        if (paths.isEmpty()) return
        withContext(Dispatchers.IO) {
            val missing = paths
                .asSequence()
                .filterNotNull()
                .filter { it.isNotBlank() }
                .distinct()
                .filter { path ->
                    getIfCached(path) == null && inFlightPaths.add(path)
                }
                .toList()
            if (missing.isEmpty()) return@withContext
            try {
                supervisorScope {
                    missing.map { path ->
                        async(Dispatchers.IO) {
                            try {
                                decodeSemaphore.withPermit {
                                    if (getIfCached(path) == null) {
                                        val decoded = decodeDownsampledBitmap(path, maxSizePx)
                                        if (decoded != null && !decoded.isRecycled && decoded.width > 0 && decoded.height > 0) {
                                            cache.put(path, CachedThumb(decoded, decoded.asImageBitmap()))
                                        }
                                    }
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Throwable) {
                                // Ignore corrupt/missing/OOM print so Gallery never crashes
                            } finally {
                                inFlightPaths.remove(path)
                            }
                        }
                    }.awaitAll()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Defensive catch so preloading never crashes callers
            } finally {
                missing.forEach { inFlightPaths.remove(it) }
            }
        }
    }

    fun evict(imagePath: String?) {
        if (!imagePath.isNullOrBlank()) {
            try {
                cache.remove(imagePath)
            } catch (_: Throwable) {
                // Ignore
            }
        }
    }

    private fun decodeDownsampledBitmap(imagePath: String, maxSizePx: Int): Bitmap? {
        return try {
            val file = File(imagePath)
            if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) {
                return null
            }

            val safeTargetPx = maxSizePx.coerceIn(64, 1024)
            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(imagePath, boundsOpts)
            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            val sampleSize = computeInSampleSize(rawW, rawH, safeTargetPx)
            val sampled = decodeWithOomFallback(imagePath, sampleSize) ?: return null
            if (sampled.isRecycled || sampled.width <= 0 || sampled.height <= 0) return null

            val oriented = applyExifOrientationIfNeeded(imagePath, sampled)
            if (oriented.isRecycled || oriented.width <= 0 || oriented.height <= 0) return null

            val longest = maxOf(oriented.width, oriented.height)
            if (longest <= (safeTargetPx * 1.35f).toInt()) {
                return oriented
            }

            val scale = safeTargetPx.toFloat() / longest.toFloat()
            val dstW = (oriented.width * scale).toInt().coerceAtLeast(1)
            val dstH = (oriented.height * scale).toInt().coerceAtLeast(1)
            val scaled = try {
                Bitmap.createScaledBitmap(oriented, dstW, dstH, true)
            } catch (_: Throwable) {
                return oriented
            }
            if (scaled != null && scaled !== oriented) {
                runCatching { oriented.recycle() }
                if (!scaled.isRecycled && scaled.width > 0 && scaled.height > 0) scaled else null
            } else {
                oriented
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeWithOomFallback(imagePath: String, initialSampleSize: Int): Bitmap? {
        var sample = initialSampleSize.coerceAtLeast(1)
        repeat(3) {
            try {
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                    inDither = false
                }
                val bmp = BitmapFactory.decodeFile(imagePath, decodeOpts)
                if (bmp != null && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
                    return bmp
                }
                return null
            } catch (_: OutOfMemoryError) {
                sample *= 2
            } catch (_: Throwable) {
                return null
            }
        }
        return null
    }

    private fun computeInSampleSize(width: Int, height: Int, targetMaxPx: Int): Int {
        var sample = 1
        val longest = maxOf(width, height)
        while ((longest / (sample * 2)) >= targetMaxPx) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun applyExifOrientationIfNeeded(imagePath: String, bitmap: Bitmap): Bitmap {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return bitmap
        val rotationDegrees = try {
            val exif = ExifInterface(imagePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Throwable) {
            0f
        }

        if (rotationDegrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        val rotated = try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Throwable) {
            return bitmap
        }
        if (rotated !== bitmap) {
            runCatching { bitmap.recycle() }
        }
        return rotated
    }
}
