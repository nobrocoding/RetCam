package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.example.data.local.PrintDao
import com.example.data.local.PrintEntity
import com.example.data.model.AspectFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil

class PrintRepository(
    private val context: Context,
    private val printDao: PrintDao
) {
    val allPrints: Flow<List<PrintEntity>> = printDao.observeAllPrints()

    val deletedPrints: Flow<List<PrintEntity>> = printDao.observeDeletedPrints()

    fun observePrint(id: Long): Flow<PrintEntity?> = printDao.observePrintById(id)

    suspend fun getPrint(id: Long): PrintEntity? = printDao.getPrintById(id)

    suspend fun saveNewPrint(
        gradedBitmap: Bitmap,
        polaroidCompositeBitmap: Bitmap,
        filmPackId: String,
        filmPackName: String,
        aspectFormat: AspectFormat,
        createdAt: Long = System.currentTimeMillis()
    ): PrintEntity = withContext(Dispatchers.IO) {
        val printsDir = File(context.filesDir, "prints").apply { mkdirs() }
        val photoFile = File(printsDir, "retcam_img_$createdAt.jpg")
        val compositeFile = File(printsDir, "retcam_polaroid_$createdAt.jpg")

        FileOutputStream(photoFile).use { out ->
            gradedBitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }
        FileOutputStream(compositeFile).use { out ->
            polaroidCompositeBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        val entity = PrintEntity(
            imagePath = photoFile.absolutePath,
            compositePath = compositeFile.absolutePath,
            filmPackId = filmPackId,
            filmPackName = filmPackName,
            note = "",
            createdAt = createdAt,
            isDeveloped = false,
            aspectFormat = aspectFormat.name,
            deletedAt = null
        )
        val generatedId = printDao.insertPrint(entity)
        entity.copy(id = generatedId)
    }

    suspend fun updateNote(id: Long, note: String) {
        printDao.updateNote(id, note)
    }

    suspend fun markDeveloped(id: Long) {
        printDao.updateDeveloped(id, true)
    }

    /** Soft-deletes a print into the 10-day Recycle Bin without erasing its image files yet. */
    suspend fun moveToRecycleBin(print: PrintEntity) = withContext(Dispatchers.IO) {
        printDao.moveToRecycleBin(print.id, System.currentTimeMillis())
    }

    /** Restores a print from the Recycle Bin back to the active gallery. */
    suspend fun restoreFromRecycleBin(print: PrintEntity) = withContext(Dispatchers.IO) {
        printDao.restoreFromRecycleBin(print.id)
    }

    /** Permanently deletes a print from Room and erases its local JPEG files from disk. */
    suspend fun deletePermanently(print: PrintEntity) = withContext(Dispatchers.IO) {
        printDao.deletePrintById(print.id)
        runCatching { File(print.imagePath).delete() }
        runCatching { File(print.compositePath).delete() }
    }

    /** Empties every item currently in the Recycle Bin permanently. */
    suspend fun emptyRecycleBin() = withContext(Dispatchers.IO) {
        val allDeleted = printDao.getAllDeletedPrints()
        allDeleted.forEach { print ->
            printDao.deletePrintById(print.id)
            runCatching { File(print.imagePath).delete() }
            runCatching { File(print.compositePath).delete() }
        }
    }

    /** Auto-deletes any Recycle Bin items older than 10 days from both Room and disk. */
    suspend fun purgeExpiredRecycleBin() = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - RECYCLE_BIN_RETENTION_MS
        val expired = printDao.getExpiredDeletedPrints(cutoff)
        expired.forEach { print ->
            printDao.deletePrintById(print.id)
            runCatching { File(print.imagePath).delete() }
            runCatching { File(print.compositePath).delete() }
        }
    }

    companion object {
        const val RECYCLE_BIN_RETENTION_DAYS = 10
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
        const val RECYCLE_BIN_RETENTION_MS = RECYCLE_BIN_RETENTION_DAYS * DAY_MILLIS

        fun daysRemaining(deletedAt: Long?, now: Long = System.currentTimeMillis()): Int {
            if (deletedAt == null) return RECYCLE_BIN_RETENTION_DAYS
            val remainingMs = (deletedAt + RECYCLE_BIN_RETENTION_MS - now).coerceAtLeast(0L)
            return ceil(remainingMs.toDouble() / DAY_MILLIS.toDouble()).toInt()
                .coerceIn(1, RECYCLE_BIN_RETENTION_DAYS)
        }
    }
}
