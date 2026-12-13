package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AspectFormat

/**
 * Persisted Polaroid instant print stored in Room.
 * [imagePath] points to the GPU-graded emulsion file cropped to [aspectFormat].
 * [compositePath] points to the full instant-film frame composite JPEG ready for export/share.
 * [deletedAt] is null for active prints, or an epoch timestamp when moved to the 10-day Recycle Bin.
 */
@Entity(tableName = "prints")
data class PrintEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val imagePath: String,
    val compositePath: String,
    val filmPackId: String,
    val filmPackName: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isDeveloped: Boolean = false,
    val aspectFormat: String = AspectFormat.SQUARE_1_1.name,
    val deletedAt: Long? = null,
    val isExported: Boolean = false
) {
    val resolvedAspectFormat: AspectFormat
        get() = AspectFormat.fromName(aspectFormat)

    val isInRecycleBin: Boolean
        get() = deletedAt != null
}
