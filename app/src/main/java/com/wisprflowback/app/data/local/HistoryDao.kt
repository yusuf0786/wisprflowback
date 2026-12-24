package com.wisprflowback.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Query("SELECT * FROM history_entries ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history_entries WHERE createdAtMillis >= :sinceMillis ORDER BY createdAtMillis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history_entries WHERE syncedToCloud = 0 ORDER BY createdAtMillis ASC")
    suspend fun getUnsynced(): List<HistoryEntity>

    @Query("SELECT * FROM history_entries ORDER BY createdAtMillis DESC")
    suspend fun getAllSnapshot(): List<HistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HistoryEntity): Long

    @Query("UPDATE history_entries SET syncedToCloud = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("DELETE FROM history_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history_entries")
    suspend fun deleteAll()
}
