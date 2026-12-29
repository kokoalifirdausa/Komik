package com.komikreader.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ComicDao {
    @Query("SELECT * FROM comics ORDER BY CASE WHEN lastReadAt > 0 THEN lastReadAt ELSE addedAt END DESC")
    fun observeAll(): Flow<List<ComicEntity>>

    @Query("SELECT * FROM comics")
    suspend fun getAllOnce(): List<ComicEntity>

    @Query("SELECT * FROM comics WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ComicEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(comic: ComicEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(comics: List<ComicEntity>)

    @Query("UPDATE comics SET lastReadPage = :page, lastReadAt = :timestamp WHERE id = :id")
    suspend fun updateProgress(id: String, page: Int, timestamp: Long)

    @Query("UPDATE comics SET readingMode = :mode WHERE id = :id")
    suspend fun updateReadingMode(id: String, mode: String)

    @Query("UPDATE comics SET category = :category WHERE id = :id")
    suspend fun updateCategory(id: String, category: String)

    @Query("UPDATE comics SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE comics SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: String, title: String)

    @Query("DELETE FROM comics WHERE id = :id")
    suspend fun deleteById(id: String)
}
