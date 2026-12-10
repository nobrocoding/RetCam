package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.FilmPack
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Loads data-driven [FilmPack] configurations exclusively from assets/film_packs.json.
 * Supports either a top-level JSON array or an object wrapping the array under "packs" / "filmPacks" / "film_packs".
 */
class FilmPackRepository(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, FilmPack::class.java)
    private val listAdapter: JsonAdapter<List<FilmPack>> = moshi.adapter(listType)

    @Volatile
    private var cachedPacks: List<FilmPack>? = null

    suspend fun loadFilmPacks(forceReload: Boolean = false): List<FilmPack> =
        withContext(Dispatchers.IO) {
            if (!forceReload) {
                cachedPacks?.let { return@withContext it }
            }

            val parsed = runCatching {
                val rawJson = context.assets.open(ASSET_FILE_NAME).bufferedReader().use { it.readText() }.trim()
                val arrayJson = extractArrayJson(rawJson)
                listAdapter.fromJson(arrayJson).orEmpty()
            }.onFailure { error ->
                Log.e(TAG, "Failed to parse assets/$ASSET_FILE_NAME", error)
            }.getOrDefault(emptyList())

            val result = parsed.ifEmpty { listOf(FilmPack.FallbackPlaceholder) }
            cachedPacks = result
            result
        }

    private fun extractArrayJson(rawJson: String): String {
        if (rawJson.startsWith("[")) return rawJson
        val root = JSONObject(rawJson)
        val array = root.optJSONArray("packs")
            ?: root.optJSONArray("filmPacks")
            ?: root.optJSONArray("film_packs")
            ?: return "[]"
        return array.toString()
    }

    companion object {
        private const val TAG = "FilmPackRepository"
        const val ASSET_FILE_NAME = "film_packs.json"
    }
}
