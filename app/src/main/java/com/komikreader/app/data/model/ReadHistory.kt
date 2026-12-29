package com.komikreader.app.data.model

data class ReadHistory(
    val comicId: String,
    val title: String,
    val uriString: String,
    val coverEntryName: String?,
    val pageIndex: Int,
    val pageCount: Int,
    val readAt: Long,
    val coverUrl: String? = null
)
