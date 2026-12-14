package com.example.data.model

import com.squareup.moshi.JsonClass

/**
 * Data-driven instant film color grading & optical effect profile loaded from assets/film_packs.json.
 */
@JsonClass(generateAdapter = true)
data class FilmPack(
    val id: String,
    val name: String,
    val category: String,
    val exposureBias: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val liftedBlacks: Float = 0f,
    val grainIntensity: Float = 0f,
    val vignette: Float = 0f,
    val halation: Float = 0f,
    val isMonochrome: Boolean = false,
    val doubleVisionOffset: Float = 0f,
    val vhsScanlines: Float = 0f,
    val directFlashFalloff: Float = 0f,
    val cartridgeColorHex: String = "#2A2A2D",
    val cartridgeAccentHex: String = "#E87A3E",
    val customLutPath: String? = null
) {
    val isPhotoBooth: Boolean
        get() = id == PHOTO_BOOTH_PACK_ID

    val defaultShotCount: Int
        get() = shotCountForPackId(id)

    companion object {
        const val PHOTO_BOOTH_PACK_ID = "photo_booth_strip"
        const val STANDARD_SHOTS_PER_PACK = 8
        const val PHOTO_BOOTH_SHOTS_PER_PACK = 4

        fun shotCountForPackId(packId: String): Int =
            if (packId == PHOTO_BOOTH_PACK_ID) PHOTO_BOOTH_SHOTS_PER_PACK else STANDARD_SHOTS_PER_PACK

        val FallbackPlaceholder = FilmPack(
            id = "kodak_funsaver",
            name = "Fun 800",
            category = "Disposable 35mm",
            cartridgeColorHex = "#FFB800",
            cartridgeAccentHex = "#E52521"
        )
    }
}
