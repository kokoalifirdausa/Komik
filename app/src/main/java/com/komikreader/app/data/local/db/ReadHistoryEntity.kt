package com.komikreader.app.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.komikreader.app.data.model.ReadHistory

@Entity(tableName = "read_history")
data class ReadHistoryEntity(
    @PrimaryKey val comicId: String,
    val title: String,
    val uriString: String,
    val coverEntryName: String?,
    val pageIndex: Int,
    val pageCount: Int,
    val readAt: Long,
    val coverUrl: String? = null
) {
    fun toDomain(): ReadHistory = ReadHistory(
        comicId = comicId,
        title = title,
        uriString = uriString,
        coverEntryName = coverEntryName,
        pageIndex = pageIndex,
        pageCount = pageCount,
        readAt = readAt,
        coverUrl = coverUrl
    )

    companion object {
        fun fromDomain(history: ReadHistory): ReadHistoryEntity = ReadHistoryEntity(
            comicId = history.comicId,
            title = history.title,
            uriString = history.uriString,
            coverEntryName = history.coverEntryName,
            pageIndex = history.pageIndex,
            pageCount = history.pageCount,
            readAt = history.readAt,
            coverUrl = history.coverUrl
        )
    }
}
