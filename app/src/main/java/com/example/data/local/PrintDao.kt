package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PrintDao {
    @Query("SELECT * FROM prints WHERE deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeAllPrints(): Flow<List<PrintEntity>>

    @Query("SELECT * FROM prints WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeletedPrints(): Flow<List<PrintEntity>>

    @Query("SELECT * FROM prints WHERE id = :id")
    fun observePrintById(id: Long): Flow<PrintEntity?>

    @Query("SELECT * FROM prints WHERE id = :id")
    suspend fun getPrintById(id: Long): PrintEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrint(print: PrintEntity): Long

    @Query("UPDATE prints SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("UPDATE prints SET isDeveloped = :developed WHERE id = :id")
    suspend fun updateDeveloped(id: Long, developed: Boolean)

    @Query("UPDATE prints SET isExported = 1 WHERE id = :id")
    suspend fun markExported(id: Long)

    @Query("UPDATE prints SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun moveToRecycleBin(id: Long, deletedAt: Long)

    @Query("UPDATE prints SET deletedAt = :deletedAt WHERE id IN (:ids)")
    suspend fun movePrintsToRecycleBin(ids: List<Long>, deletedAt: Long)

    @Query("UPDATE prints SET deletedAt = NULL WHERE id = :id")
    suspend fun restoreFromRecycleBin(id: Long)

    @Query("UPDATE prints SET deletedAt = NULL WHERE id IN (:ids)")
    suspend fun restorePrintsFromRecycleBin(ids: List<Long>)

    @Query("SELECT * FROM prints WHERE deletedAt IS NOT NULL AND deletedAt <= :cutoffMillis")
    suspend fun getExpiredDeletedPrints(cutoffMillis: Long): List<PrintEntity>

    @Query("SELECT * FROM prints WHERE deletedAt IS NOT NULL")
    suspend fun getAllDeletedPrints(): List<PrintEntity>

    @Query("DELETE FROM prints WHERE id = :id")
    suspend fun deletePrintById(id: Long)

    @Query("DELETE FROM prints WHERE id IN (:ids)")
    suspend fun deletePrintsByIds(ids: List<Long>)
}
