package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import com.example.R
import com.example.data.model.FilmPack
import com.example.graphics.FilmShaderRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Resolves and caches film pack preview images locally so the Film Packs carousel renders
 * 100% offline with instant scrolling:
 *
 * Resolution priority per pack:
 * 1. Bundled APK asset: `assets/previews/<pack_id>.jpg`
 * 2. Cached local file: `context.filesDir/previews/<pack_id>.jpg`
 * 3. First-launch download from `assets/film_previews.json` saved to `context.filesDir/previews/<pack_id>.jpg`
 * 4. Automatic local OpenGL ES GPU shader render of the bundled neutral sample photograph
 *    (`R.drawable.img_film_preview_base_1796841668368`) saved to `context.filesDir/previews/<pack_id>.jpg`
 *    if the remote URL is unreachable or offline.
 */
class FilmPreviewCache(private val context: Context) {

    private val previewsDir: File by lazy {
        File(context.filesDir, LOCAL_CACHE_DIR_NAME).apply { mkdirs() }
    }

    private val _previewModels = MutableStateFlow<Map<String, String>>(emptyMap())
    val previewModels: StateFlow<Map<String, String>> = _previewModels.asStateFlow()

    private val gpuRenderMutex = Mutex()
    private val networkSemaphore = Semaphore(MAX_CONCURRENT_DOWNLOADS)

    @Volatile
    private var cachedBaseSample: Bitmap? = null

    /**
     * Immediately publishes any already-bundled or locally cached previews, then downloads or
     * GPU-renders any missing packs into `context.filesDir/previews/<pack_id>.jpg`.
     */
    suspend fun prefetchAll(packs: List<FilmPack>) = withContext(Dispatchers.IO) {
        val bundledAssetNames = runCatching {
            context.assets.list(PREVIEWS_DIR_NAME)?.toSet().orEmpty()
        }.getOrDefault(emptySet())

        val previewUrlMap = loadPreviewUrlsFromAssets()

        // Pass 1: Immediately register every bundled asset or already-cached local JPEG
        val initialResolved = mutableMapOf<String, String>()
        val missingPacks = mutableListOf<FilmPack>()

        for (pack in packs) {
            val fileName = "${pack.id}.jpg"
            when {
                bundledAssetNames.contains(fileName) -> {
                    initialResolved[pack.id] = "file:///android_asset/$PREVIEWS_DIR_NAME/$fileName"
                }

                localPreviewFile(pack.id).let { it.exists() && it.length() > MIN_VALID_BYTES } -> {
                    initialResolved[pack.id] = localPreviewFile(pack.id).absolutePath
                }

                else -> {
                    missingPacks += pack
                }
            }
        }

        if (initialResolved.isNotEmpty()) {
            _previewModels.update { current -> current + initialResolved }
        }

        if (missingPacks.isEmpty()) return@withContext

        // Pass 2: Populate missing previews in bounded parallel coroutines
        coroutineScope {
            missingPacks.map { pack ->
                async(Dispatchers.IO) {
                    val targetFile = localPreviewFile(pack.id)
                    val remoteUrl = previewUrlMap[pack.id]

                    val downloaded = if (!remoteUrl.isNullOrBlank()) {
                        networkSemaphore.withPermit {
                            downloadAndSavePreview(remoteUrl, targetFile)
                        }
                    } else {
                        false
                    }

                    val ready = if (downloaded) {
                        true
                    } else {
                        renderAndSaveGpuPreview(pack, targetFile)
                    }

                    if (ready && targetFile.exists()) {
                        _previewModels.update { current ->
                            current + (pack.id to targetFile.absolutePath)
                        }
                    }
                }
            }.awaitAll()
        }
    }

    /**
     * Generates and caches a local GPU-graded preview JPEG for a newly created custom film pack.
     */
    suspend fun cachePreviewForPack(pack: FilmPack) = withContext(Dispatchers.IO) {
        val targetFile = localPreviewFile(pack.id)
        if (renderAndSaveGpuPreview(pack, targetFile) && targetFile.exists()) {
            _previewModels.update { current ->
                current + (pack.id to targetFile.absolutePath)
            }
        }
    }

    private fun localPreviewFile(packId: String): File = File(previewsDir, "$packId.jpg")

    private fun loadPreviewUrlsFromAssets(): Map<String, String> = runCatching {
        val raw = context.assets.open(PREVIEW_URLS_ASSET_FILE).bufferedReader().use { it.readText() }
        val json = JSONObject(raw)
        val result = mutableMapOf<String, String>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val url = json.optString(key, "").trim()
            if (url.isNotEmpty()) {
                result[key] = url
            }
        }
        result
    }.onFailure { error ->
        Log.w(TAG, "Unable to read assets/$PREVIEW_URLS_ASSET_FILE", error)
    }.getOrDefault(emptyMap())

    private fun downloadAndSavePreview(urlString: String, targetFile: File): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RetCam/1.0 (Android)")
                setRequestProperty("Accept", "image/*")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return false
            }

            val bytes = connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_DOWNLOAD_BYTES) return false
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }

            if (bytes.size < MIN_VALID_BYTES) return false

            // Verify bytes decode as a real image (guards against HTML error pages)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            writeBytesAtomically(bytes, targetFile)
            true
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun renderAndSaveGpuPreview(pack: FilmPack, targetFile: File): Boolean {
        return runCatching {
            val baseSample = getOrDecodeBaseSample() ?: return false
            val rendered = gpuRenderMutex.withLock {
                if (pack.isPhotoBooth) {
                    renderPhotoBoothPreview(baseSample, pack)
                } else {
                    FilmShaderRenderer.renderSquareBitmap(baseSample, pack)
                }
            }
            try {
                writeBitmapAtomically(rendered, targetFile)
                true
            } finally {
                if (rendered !== baseSample && !rendered.isRecycled) {
                    rendered.recycle()
                }
            }
        }.onFailure { error ->
            Log.e(TAG, "Failed to generate local GPU preview for ${pack.id}", error)
        }.getOrDefault(false)
    }

    /**
     * Renders a crisp 1:1 preview showcasing a 4-frame vertical Photo Booth strip centered
     * on a dark studio mat so the carousel card reflects the exact 1x4 strip output.
     */
    private suspend fun renderPhotoBoothPreview(baseSample: Bitmap, pack: FilmPack): Bitmap {
        val size = PREVIEW_DIMENSION_PX
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.parseColor("#242327"))

        val stripW = size * 0.44f
        val stripH = size * 0.90f
        val stripLeft = (size - stripW) / 2f
        val stripTop = (size - stripH) / 2f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 0, 0, 0)
        }
        canvas.drawRoundRect(
            RectF(stripLeft + 4f, stripTop + 6f, stripLeft + stripW + 4f, stripTop + stripH + 6f),
            6f,
            6f,
            shadowPaint
        )

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F1EA")
        }
        canvas.drawRoundRect(
            RectF(stripLeft, stripTop, stripLeft + stripW, stripTop + stripH),
            4f,
            4f,
            paperPaint
        )

        val gradedFull = FilmShaderRenderer.renderSquareBitmap(baseSample, pack)
        try {
            val pad = stripW * 0.085f
            val frameW = stripW - pad * 2f
            val frameH = frameW * 0.72f
            val gap = pad * 0.65f
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            // Four subtle crop regions across the graded sample to feel like 4 distinct booth snaps
            val crops = listOf(
                Rect(0, 0, (gradedFull.width * 0.82f).toInt(), (gradedFull.height * 0.65f).toInt()),
                Rect((gradedFull.width * 0.14f).toInt(), (gradedFull.height * 0.10f).toInt(), gradedFull.width, (gradedFull.height * 0.75f).toInt()),
                Rect((gradedFull.width * 0.08f).toInt(), (gradedFull.height * 0.25f).toInt(), (gradedFull.width * 0.92f).toInt(), (gradedFull.height * 0.90f).toInt()),
                Rect((gradedFull.width * 0.18f).toInt(), (gradedFull.height * 0.22f).toInt(), gradedFull.width, gradedFull.height)
            )

            for (i in 0 until 4) {
                val top = stripTop + pad + i * (frameH + gap)
                val dst = RectF(stripLeft + pad, top, stripLeft + pad + frameW, top + frameH)
                canvas.drawBitmap(gradedFull, crops[i], dst, bitmapPaint)
            }
        } finally {
            if (!gradedFull.isRecycled) gradedFull.recycle()
        }

        return output
    }

    private fun getOrDecodeBaseSample(): Bitmap? {
        cachedBaseSample?.let { if (!it.isRecycled) return it }
        synchronized(this) {
            cachedBaseSample?.let { if (!it.isRecycled) return it }
            val decoded = BitmapFactory.decodeResource(
                context.resources,
                R.drawable.img_film_preview_base_1796841668368
            ) ?: return null
            val scaled = if (decoded.width != PREVIEW_DIMENSION_PX || decoded.height != PREVIEW_DIMENSION_PX) {
                Bitmap.createScaledBitmap(decoded, PREVIEW_DIMENSION_PX, PREVIEW_DIMENSION_PX, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            cachedBaseSample = scaled
            return scaled
        }
    }

    private fun writeBitmapAtomically(bitmap: Bitmap, targetFile: File) {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        FileOutputStream(tempFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
            fos.flush()
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
    }

    private fun writeBytesAtomically(bytes: ByteArray, targetFile: File) {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        FileOutputStream(tempFile).use { fos ->
            fos.write(bytes)
            fos.flush()
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
    }

    companion object {
        private const val TAG = "FilmPreviewCache"
        private const val PREVIEWS_DIR_NAME = "previews"
        private const val LOCAL_CACHE_DIR_NAME = "previews_v2"
        private const val PREVIEW_URLS_ASSET_FILE = "film_previews.json"
        private const val PREVIEW_DIMENSION_PX = 360
        private const val JPEG_QUALITY = 88
        private const val CONNECT_TIMEOUT_MS = 2_500
        private const val READ_TIMEOUT_MS = 3_500
        private const val MAX_CONCURRENT_DOWNLOADS = 6
        private const val MAX_DOWNLOAD_BYTES = 2 * 1024 * 1024
        private const val MIN_VALID_BYTES = 1_024
    }
}
