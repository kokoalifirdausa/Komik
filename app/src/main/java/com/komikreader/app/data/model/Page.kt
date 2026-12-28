package com.komikreader.app.data.model

/**
 * Representasi satu halaman komik.
 * Untuk sumber CBZ lokal, [archiveUri] berisi content:// URI file .cbz
 * dan [entryName] berisi nama file gambar di dalam arsip ZIP.
 * Untuk sumber remote (server pribadi / sumber legal online),
 * [imageUrl] dapat diisi URL gambar langsung.
 */
data class Page(
    val index: Int,
    val archiveUri: String? = null,
    val entryName: String? = null,
    val imageUrl: String? = null
)
