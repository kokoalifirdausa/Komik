package com.komikreader.app.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.ReadingMode

@Entity(tableName = "comics")
data class ComicEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val title: String,
    val uriString: String,
    val coverEntryName: String?,
    val pageCount: Int,
    val lastReadPage: Int,
    val lastReadAt: Long,
    val addedAt: Long,
    val category: String,
    val readingMode: String,
    val isFavorite: Boolean = false,
    val coverUrl: String? = null
) {
    fun toDomain(): Comic = Comic(
        id = id,
        sourceId = sourceId,
        title = title,
        uriString = uriString,
        coverEntryName = coverEntryName,
        pageCount = pageCount,
        lastReadPage = lastReadPage,
        lastReadAt = lastReadAt,
        addedAt = addedAt,
        category = category,
        readingMode = runCatching { ReadingMode.valueOf(readingMode) }
            .getOrDefault(ReadingMode.LEFT_TO_RIGHT),
        isFavorite = isFavorite,
        coverUrl = coverUrl
    )

    companion object {
        fun fromDomain(comic: Comic): ComicEntity = ComicEntity(
            id = comic.id,
            sourceId = comic.sourceId,
            title = comic.title,
            uriString = comic.uriString,
            coverEntryName = comic.coverEntryName,
            pageCount = comic.pageCount,
            lastReadPage = comic.lastReadPage,
            lastReadAt = comic.lastReadAt,
            addedAt = comic.addedAt,
            category = comic.category,
            readingMode = comic.readingMode.name,
            isFavorite = comic.isFavorite,
            coverUrl = comic.coverUrl
        )
    }
}
