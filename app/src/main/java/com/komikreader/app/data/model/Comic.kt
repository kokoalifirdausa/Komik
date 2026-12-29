package com.komikreader.app.data.model

data class Comic(
    val id: String,
    val sourceId: String,
    val title: String,
    val uriString: String,
    val coverEntryName: String?,
    val pageCount: Int,
    val lastReadPage: Int = 0,
    val lastReadAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val category: String = "Lokal",
    val readingMode: ReadingMode = ReadingMode.LEFT_TO_RIGHT,
    val isFavorite: Boolean = false,
    val coverUrl: String? = null
) {
    val isUnread: Boolean get() = lastReadAt == 0L && lastReadPage == 0
    val isCompleted: Boolean get() = pageCount > 0 && lastReadPage >= pageCount - 1
    val isInProgress: Boolean get() = !isUnread && !isCompleted
    val progressFraction: Float
        get() = if (pageCount <= 0) 0f else ((lastReadPage + 1).toFloat() / pageCount).coerceIn(0f, 1f)
}
