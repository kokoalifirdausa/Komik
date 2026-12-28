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
    val readingMode: ReadingMode = ReadingMode.LEFT_TO_RIGHT
)
