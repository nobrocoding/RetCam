package com.example.data.model

/**
 * Supported instant-film aspect ratios cycled by the Row 1 Frame / Aspect Ratio button,
 * plus the special 1x4 vertical Photo Booth strip format used by the `photo_booth_strip` pack.
 */
enum class AspectFormat(
    val shortLabel: String,
    val displayName: String,
    val photoAspectRatio: Float,
    val frameAspectRatio: Float,
    val sideMarginRatio: Float,
    val compositeWidth: Int,
    val compositeHeight: Int
) {
    /** Classic 1:1 square photo inside a 3.5" x 4.2" (~1 : 1.21) Polaroid frame. */
    SQUARE_1_1(
        shortLabel = "1:1",
        displayName = "Classic Polaroid",
        photoAspectRatio = 1f,
        frameAspectRatio = 1f / 1.21f,
        sideMarginRatio = 0.056f,
        compositeWidth = 1050,
        compositeHeight = 1270
    ),

    /** Vertical 3:4 photo inside a 1 : 1.38 Mini / Instax frame. */
    MINI_3_4(
        shortLabel = "3:4",
        displayName = "Mini / Instax",
        photoAspectRatio = 3f / 4f,
        frameAspectRatio = 1f / 1.38f,
        sideMarginRatio = 0.072f,
        compositeWidth = 900,
        compositeHeight = 1242
    ),

    /** Horizontal 4:3 photo inside a Wide instant frame. */
    WIDE_4_3(
        shortLabel = "4:3",
        displayName = "Wide",
        photoAspectRatio = 4f / 3f,
        frameAspectRatio = 1.14f,
        sideMarginRatio = 0.055f,
        compositeWidth = 1320,
        compositeHeight = 1158
    ),

    /** Vertical 1x4 Photo Booth strip (4 stacked 4:3 frames with generous bottom chin for imprint). */
    PHOTO_BOOTH_STRIP(
        shortLabel = "1×4",
        displayName = "Photo Booth Strip",
        photoAspectRatio = 552f / 1628f,
        frameAspectRatio = 640f / 2040f,
        sideMarginRatio = 44f / 640f,
        compositeWidth = 640,
        compositeHeight = 2040
    );

    /** Cycles through the 3 user-selectable camera viewfinder aspect formats. */
    fun next(): AspectFormat = when (this) {
        SQUARE_1_1 -> MINI_3_4
        MINI_3_4 -> WIDE_4_3
        WIDE_4_3 -> SQUARE_1_1
        PHOTO_BOOTH_STRIP -> SQUARE_1_1
    }

    companion object {
        fun fromName(name: String?): AspectFormat =
            entries.firstOrNull { it.name == name } ?: SQUARE_1_1
    }
}
