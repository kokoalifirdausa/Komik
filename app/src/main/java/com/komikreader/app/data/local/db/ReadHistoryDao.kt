package com.komikreader.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadHistoryDao {
    @Query("SELECT * FROM read_history ORDER BY readAt DESC")
    fun observeAll(): Flow<List<ReadHistoryEntity>>

    @Query("SELECT * FROM read_history")
    suspend fun getAllOnce(): List<ReadHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ReadHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<ReadHistoryEntity>)

    @Query("DELETE FROM read_history WHERE comicId = :comicId")
    suspend fun deleteByComicId(comicId: String)

    @Query("DELETE FROM read_history")
    suspend fun clearAll()
}
