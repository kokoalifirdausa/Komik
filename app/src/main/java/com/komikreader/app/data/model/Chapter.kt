package com.komikreader.app.data.model

data class Chapter(
    val id: String,
    val comicId: String,
    val title: String,
    val uriString: String,
    val chapterNumber: Float = 1f,
    val lastReadPage: Int = 0,
    val isRead: Boolean = false
)
