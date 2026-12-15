package com.example.data.local

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * High-speed in-memory LRU thumbnail cache for Gallery prints.
 * Decodes ~512px downsampled thumbnails strictly on Dispatchers.IO and stores pre-wrapped
 * Compose [ImageBitmap] instances in RAM so LazyVerticalGrid scrolling hits RAM synchronously
 * with zero blank-card flicker and zero main-thread I/O.
 */
object GalleryThumbnailCache {

    const val DEFAULT_THUMB_MAX_PX = 512

    private data class CachedThumb(
        val bitmap: Bitmap,
        val imageBitmap: ImageBitmap
    )

    private val maxCacheKb: Int = run {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxMemoryKb / 7).coerceIn(24 * 1024, 64 * 1024)
    }

    private val cache = object : LruCache<String, CachedThumb>(maxCacheKb) {
        override fun sizeOf(key: String, value: CachedThumb): Int {
            return (value.bitmap.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    private val inFlightPaths = ConcurrentHashMap.newKeySet<String>()
    private val decodeSemaphore = Semaphore(permits = 4)

    /**
     * Synchronous, zero-I/O RAM lookup safe to call directly during Compose composition.
     */
    fun getIfCached(imagePath: String): ImageBitmap? {
        if (imagePath.isEmpty()) return null
        return cache.get(imagePath)?.imageBitmap
    }

    /**
     * Returns a cached thumbnail immediately or decodes a downsampled (~512px) thumbnail on
     * [Dispatchers.IO] and stores it in RAM.
     */
    suspend fun loadOrGet(
        imagePath: String,
        maxSizePx: Int = DEFAULT_THUMB_MAX_PX
    ): ImageBitmap? {
        if (imagePath.isEmpty()) return null
        cache.get(imagePath)?.let { return it.imageBitmap }
        return withContext(Dispatchers.IO) {
            cache.get(imagePath)?.let { return@withContext it.imageBitmap }
            decodeSemaphore.withPermit {
                cache.get(imagePath)?.let { return@withPermit it.imageBitmap }
                val decoded = decodeDownsampledBitmap(imagePath, maxSizePx) ?: return@withPermit null
                val imageBitmap = decoded.asImageBitmap()
                cache.put(imagePath, CachedThumb(decoded, imageBitmap))
                imageBitmap
            }
        }
    }

    /**
     * Preloads a list of print paths into RAM in parallel on [Dispatchers.IO] with bounded
     * concurrency so fast gallery scrolling is instant without starving UI frame rendering.
     */
    suspend fun preloadPaths(
        paths: List<String>,
        maxSizePx: Int = DEFAULT_THUMB_MAX_PX
    ) {
        if (paths.isEmpty()) return
        withContext(Dispatchers.IO) {
            val missing = paths.distinct().filter { path ->
                path.isNotEmpty() && cache.get(path) == null && inFlightPaths.add(path)
            }
            if (missing.isEmpty()) return@withContext
            try {
                coroutineScope {
                    missing.map { path ->
                        async(Dispatchers.IO) {
                            try {
                                decodeSemaphore.withPermit {
                                    if (cache.get(path) == null) {
                                        val decoded = decodeDownsampledBitmap(path, maxSizePx)
                                        if (decoded != null) {
                                            cache.put(path, CachedThumb(decoded, decoded.asImageBitmap()))
                                        }
                                    }
                                }
                            } finally {
                                inFlightPaths.remove(path)
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                missing.forEach { inFlightPaths.remove(it) }
            }
        }
    }

    fun evict(imagePath: String) {
        if (imagePath.isNotEmpty()) {
            cache.remove(imagePath)
        }
    }

    private fun decodeDownsampledBitmap(imagePath: String, maxSizePx: Int): Bitmap? {
        val file = File(imagePath)
        if (!file.exists() || !file.isFile) return null

        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(imagePath, boundsOpts)
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        val sampleSize = computeInSampleSize(rawW, rawH, maxSizePx)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
            inDither = false
        }

        val sampled = runCatching {
            BitmapFactory.decodeFile(imagePath, decodeOpts)
        }.getOrNull() ?: return null

        val oriented = applyExifOrientationIfNeeded(imagePath, sampled)
        val longest = maxOf(oriented.width, oriented.height)
        if (longest <= (maxSizePx * 1.35f).toInt()) {
            return oriented
        }

        val scale = maxSizePx.toFloat() / longest.toFloat()
        val dstW = (oriented.width * scale).toInt().coerceAtLeast(1)
        val dstH = (oriented.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(oriented, dstW, dstH, true)
        if (scaled !== oriented) {
            oriented.recycle()
        }
        return scaled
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
        val rotationDegrees = runCatching {
            val exif = ExifInterface(imagePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

        if (rotationDegrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        val rotated = runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrNull() ?: return bitmap
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        return rotated
    }
}
