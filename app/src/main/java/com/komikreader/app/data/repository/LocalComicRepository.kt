package com.komikreader.app.data.repository

import android.net.Uri
import com.komikreader.app.data.local.db.ComicDao
import com.komikreader.app.data.local.db.ComicEntity
import com.komikreader.app.data.local.db.ReadHistoryDao
import com.komikreader.app.data.local.db.ReadHistoryEntity
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.Page
import com.komikreader.app.data.model.ReadHistory
import com.komikreader.app.data.model.ReadingMode
import com.komikreader.app.data.source.local.LocalCbzSource
import com.komikreader.app.data.source.remote.ComicApiSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

class LocalComicRepository(
    private val comicDao: ComicDao,
    private val readHistoryDao: ReadHistoryDao,
    private val localCbzSource: LocalCbzSource,
    private val comicApiSource: ComicApiSource
) {
    fun observeComics(): Flow<List<Comic>> =
        comicDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    fun observeHistory(): Flow<List<ReadHistory>> =
        readHistoryDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun getComicById(id: String): Comic? =
        comicDao.getById(id)?.toDomain()

    suspend fun importCbz(
        uri: Uri,
        overrideTitle: String? = null,
        overrideCategory: String? = null
    ): Comic {
        val inspected = localCbzSource.inspectLocalCbz(uri)
        val existing = comicDao.getById(inspected.id)
        val merged = if (existing != null) {
            inspected.copy(
                title = existing.title,
                lastReadPage = existing.lastReadPage.coerceIn(0, (inspected.pageCount - 1).coerceAtLeast(0)),
                lastReadAt = existing.lastReadAt,
                addedAt = existing.addedAt,
                category = existing.category,
                readingMode = runCatching { ReadingMode.valueOf(existing.readingMode) }
                    .getOrDefault(ReadingMode.LEFT_TO_RIGHT),
                isFavorite = existing.isFavorite
            )
        } else {
            inspected.copy(
                title = overrideTitle?.takeIf { it.isNotBlank() } ?: inspected.title,
                category = overrideCategory?.takeIf { it.isNotBlank() } ?: inspected.category
            )
        }
        comicDao.upsert(ComicEntity.fromDomain(merged))
        return merged
    }

    suspend fun loadPages(comic: Comic): List<Page> {
        if (comic.sourceId == ComicApiSource.SOURCE_ID) {
            val parts = comic.uriString.split('|')
            if (parts.size >= 3) {
                val source = parts[0]
                val chapterId = parts.drop(2).joinToString("|")
                return comicApiSource.fetchPages(source, chapterId)
            }
        }
        val chapter = localCbzSource.fetchChapters(comic).first()
        return localCbzSource.fetchPages(chapter)
    }

    /**
     * Menyimpan chapter dari comic-api sebagai entri perpustakaan agar bisa dibaca
     * dan dilanjutkan lewat Reader yang sama dengan komik lokal.
     */
    suspend fun importOnlineChapter(
        source: String,
        comicId: String,
        comicTitle: String,
        coverUrl: String?,
        chapterId: String,
        chapterTitle: String?,
        chapterNumber: Double?,
        pageCount: Int,
        type: String?
    ): Comic {
        val stableId = "api_" + sha256("$source|$comicId|$chapterId").take(24)
        val chapterLabel = chapterTitle?.takeIf { it.isNotBlank() }
            ?: chapterNumber?.let { "Chapter ${formatChapterNumber(it)}" }
            ?: "Chapter"
        val generatedTitle = if (chapterLabel.startsWith(comicTitle, ignoreCase = true)) {
            chapterLabel
        } else {
            "$comicTitle — $chapterLabel"
        }
        val cleanType = type?.trim()?.takeIf { it.isNotEmpty() }
        val defaultMode = if (cleanType.equals("Manhwa", ignoreCase = true) || cleanType.equals("Manhua", ignoreCase = true)) {
            ReadingMode.VERTICAL
        } else {
            ReadingMode.LEFT_TO_RIGHT
        }
        val candidate = Comic(
            id = stableId,
            sourceId = ComicApiSource.SOURCE_ID,
            title = generatedTitle,
            uriString = "$source|$comicId|$chapterId",
            coverEntryName = null,
            pageCount = pageCount,
            category = cleanType ?: "Online",
            readingMode = defaultMode,
            coverUrl = coverUrl
        )
        val existing = comicDao.getById(stableId)
        val merged = if (existing != null) {
            candidate.copy(
                title = existing.title,
                lastReadPage = existing.lastReadPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                lastReadAt = existing.lastReadAt,
                addedAt = existing.addedAt,
                category = existing.category,
                readingMode = runCatching { ReadingMode.valueOf(existing.readingMode) }
                    .getOrDefault(defaultMode),
                isFavorite = existing.isFavorite,
                coverUrl = existing.coverUrl ?: coverUrl
            )
        } else {
            candidate
        }
        comicDao.upsert(ComicEntity.fromDomain(merged))
        return merged
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun formatChapterNumber(value: Double): String {
        return if (value == Math.floor(value)) value.toLong().toString() else value.toString()
    }

    suspend fun saveProgress(comicId: String, pageIndex: Int) {
        val now = System.currentTimeMillis()
        val safePage = pageIndex.coerceAtLeast(0)
        comicDao.updateProgress(
            id = comicId,
            page = safePage,
            timestamp = now
        )
        val comic = comicDao.getById(comicId)
        if (comic != null) {
            readHistoryDao.upsert(
                ReadHistoryEntity(
                    comicId = comic.id,
                    title = comic.title,
                    uriString = comic.uriString,
                    coverEntryName = comic.coverEntryName,
                    pageIndex = safePage,
                    pageCount = comic.pageCount,
                    readAt = now,
                    coverUrl = comic.coverUrl
                )
            )
        }
    }

    suspend fun updateReadingMode(comicId: String, mode: ReadingMode) {
        comicDao.updateReadingMode(id = comicId, mode = mode.name)
    }

    suspend fun updateCategory(comicId: String, category: String) {
        val clean = category.trim().ifBlank { "Lokal" }
        comicDao.updateCategory(id = comicId, category = clean)
    }

    suspend fun updateFavorite(comicId: String, isFavorite: Boolean) {
        comicDao.updateFavorite(id = comicId, isFavorite = isFavorite)
    }

    suspend fun updateTitle(comicId: String, title: String) {
        val clean = title.trim()
        if (clean.isNotEmpty()) {
            comicDao.updateTitle(id = comicId, title = clean)
        }
    }

    suspend fun deleteComic(comicId: String) {
        comicDao.deleteById(comicId)
        readHistoryDao.deleteByComicId(comicId)
    }

    suspend fun deleteHistoryItem(comicId: String) {
        readHistoryDao.deleteByComicId(comicId)
    }

    suspend fun clearAllHistory() {
        readHistoryDao.clearAll()
    }
}
