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

    suspend fun markExported(id: Long) {
        printDao.markExported(id)
    }

    /** Soft-deletes a print into the Recycle Bin without erasing its image files yet. */
    suspend fun moveToRecycleBin(print: PrintEntity) = withContext(Dispatchers.IO) {
        printDao.moveToRecycleBin(print.id, System.currentTimeMillis())
    }

    /** Soft-deletes a batch of prints into the Recycle Bin without erasing their image files yet. */
    suspend fun movePrintsToRecycleBin(prints: List<PrintEntity>) = withContext(Dispatchers.IO) {
        if (prints.isEmpty()) return@withContext
        printDao.movePrintsToRecycleBin(prints.map { it.id }, System.currentTimeMillis())
    }

    /** Restores a print from the Recycle Bin back to the active gallery. */
    suspend fun restoreFromRecycleBin(print: PrintEntity) = withContext(Dispatchers.IO) {
        printDao.restoreFromRecycleBin(print.id)
    }

    /** Restores a batch of prints from the Recycle Bin back to the active gallery. */
    suspend fun restorePrintsFromRecycleBin(prints: List<PrintEntity>) = withContext(Dispatchers.IO) {
        if (prints.isEmpty()) return@withContext
        printDao.restorePrintsFromRecycleBin(prints.map { it.id })
    }

    /** Permanently deletes a print from Room and erases its local JPEG files from disk. */
    suspend fun deletePermanently(print: PrintEntity) = withContext(Dispatchers.IO) {
        printDao.deletePrintById(print.id)
        runCatching { File(print.imagePath).delete() }
        runCatching { File(print.compositePath).delete() }
    }

    /** Permanently deletes a batch of prints from Room and erases their local JPEG files from disk. */
    suspend fun deletePrintsPermanently(prints: List<PrintEntity>) = withContext(Dispatchers.IO) {
        if (prints.isEmpty()) return@withContext
        printDao.deletePrintsByIds(prints.map { it.id })
        prints.forEach { print ->
            runCatching { File(print.imagePath).delete() }
            runCatching { File(print.compositePath).delete() }
        }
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

    /** Auto-deletes any Recycle Bin items older than [retentionDays] from both Room and disk. */
    suspend fun purgeExpiredRecycleBin(
        retentionDays: Int = RECYCLE_BIN_RETENTION_DAYS
    ) = withContext(Dispatchers.IO) {
        val safeDays = retentionDays.coerceAtLeast(1)
        val cutoff = System.currentTimeMillis() - (safeDays * DAY_MILLIS)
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

        fun daysRemaining(
            deletedAt: Long?,
            retentionDays: Int = RECYCLE_BIN_RETENTION_DAYS,
            now: Long = System.currentTimeMillis()
        ): Int {
            val safeDays = retentionDays.coerceAtLeast(1)
            if (deletedAt == null) return safeDays
            val retentionMs = safeDays * DAY_MILLIS
            val remainingMs = (deletedAt + retentionMs - now).coerceAtLeast(0L)
            return ceil(remainingMs.toDouble() / DAY_MILLIS.toDouble()).toInt()
                .coerceIn(1, safeDays)
        }
    }
}
