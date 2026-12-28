package com.komikreader.app.data.repository

import android.net.Uri
import com.komikreader.app.data.local.db.ComicDao
import com.komikreader.app.data.local.db.ComicEntity
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.Page
import com.komikreader.app.data.model.ReadingMode
import com.komikreader.app.data.source.local.LocalCbzSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalComicRepository(
    private val comicDao: ComicDao,
    private val localCbzSource: LocalCbzSource
) {
    fun observeComics(): Flow<List<Comic>> =
        comicDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun getComicById(id: String): Comic? =
        comicDao.getById(id)?.toDomain()

    suspend fun importCbz(uri: Uri): Comic {
        val inspected = localCbzSource.inspectLocalCbz(uri)
        val existing = comicDao.getById(inspected.id)
        val merged = if (existing != null) {
            inspected.copy(
                lastReadPage = existing.lastReadPage.coerceIn(0, (inspected.pageCount - 1).coerceAtLeast(0)),
                lastReadAt = existing.lastReadAt,
                addedAt = existing.addedAt,
                category = existing.category,
                readingMode = runCatching { ReadingMode.valueOf(existing.readingMode) }
                    .getOrDefault(ReadingMode.LEFT_TO_RIGHT)
            )
        } else {
            inspected
        }
        comicDao.upsert(ComicEntity.fromDomain(merged))
        return merged
    }

    suspend fun loadPages(comic: Comic): List<Page> {
        val chapter = localCbzSource.fetchChapters(comic).first()
        return localCbzSource.fetchPages(chapter)
    }

    suspend fun saveProgress(comicId: String, pageIndex: Int) {
        comicDao.updateProgress(
            id = comicId,
            page = pageIndex.coerceAtLeast(0),
            timestamp = System.currentTimeMillis()
        )
    }

    suspend fun updateReadingMode(comicId: String, mode: ReadingMode) {
        comicDao.updateReadingMode(id = comicId, mode = mode.name)
    }

    suspend fun deleteComic(comicId: String) {
        comicDao.deleteById(comicId)
    }
}
