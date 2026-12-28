package com.komikreader.app.data.source

import com.komikreader.app.data.model.Chapter
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.Page

/**
 * Kontrak standar untuk semua sumber komik legal (mirip arsitektur ekstensi Mihon).
 * Implementasi baru bisa ditambahkan tanpa mengubah ViewModel atau UI, misalnya:
 * - LocalCbzSource (file .cbz lokal via SAF)
 * - PersonalServerSource (server pribadi OPDS / REST / Komga / Kavita)
 * - PublicDomainSource (sumber komik domain publik resmi)
 */
interface ComicSource {
    /** ID unik permanen untuk sumber ini, misal: "local_cbz" */
    val id: String

    /** Nama tampilan sumber untuk pengguna */
    val name: String

    /** Bahasa utama sumber (ISO 639-1), misal: "id", "en", atau "all" */
    val lang: String

    /** Menandakan apakah sumber membutuhkan koneksi internet */
    val isRemote: Boolean

    /** Mencari atau mengambil daftar komik terbaru dari sumber */
    suspend fun fetchComics(query: String = "", page: Int = 1): List<Comic>

    /** Mengambil detail komik */
    suspend fun fetchComicDetails(comicId: String): Comic?

    /** Mengambil daftar chapter dari sebuah komik */
    suspend fun fetchChapters(comic: Comic): List<Chapter>

    /** Mengambil daftar halaman dari sebuah chapter */
    suspend fun fetchPages(chapter: Chapter): List<Page>
}
