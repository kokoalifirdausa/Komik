package com.komikreader.app.data.source.local

import android.net.Uri
import com.komikreader.app.data.model.Chapter
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.Page
import com.komikreader.app.data.source.ComicSource
import java.security.MessageDigest

/**
 * Implementasi [ComicSource] untuk membaca file .cbz lokal melalui Storage Access Framework.
 */
class LocalCbzSource(
    private val cbzReader: CbzReader
) : ComicSource {

    override val id: String = SOURCE_ID
    override val name: String = "File CBZ Lokal"
    override val lang: String = "all"
    override val isRemote: Boolean = false

    override suspend fun fetchComics(query: String, page: Int): List<Comic> {
        // File lokal dikelola melalui Room DB setelah diimpor pengguna lewat SAF picker.
        return emptyList()
    }

    override suspend fun fetchComicDetails(comicId: String): Comic? = null

    override suspend fun fetchChapters(comic: Comic): List<Chapter> {
        return listOf(
            Chapter(
                id = "${comic.id}_ch1",
                comicId = comic.id,
                title = comic.title,
                uriString = comic.uriString,
                chapterNumber = 1f,
                lastReadPage = comic.lastReadPage
            )
        )
    }

    override suspend fun fetchPages(chapter: Chapter): List<Page> {
        val uri = Uri.parse(chapter.uriString)
        val entries = cbzReader.listImageEntries(uri)
        return entries.mapIndexed { index, entryName ->
            Page(
                index = index,
                archiveUri = chapter.uriString,
                entryName = entryName
            )
        }
    }

    /**
     * Memindai file CBZ baru yang dipilih pengguna dan menghasilkan objek [Comic].
     */
    suspend fun inspectLocalCbz(uri: Uri): Comic {
        val entries = cbzReader.listImageEntries(uri)
        if (entries.isEmpty()) {
            throw IllegalArgumentException("File CBZ tidak berisi gambar yang didukung.")
        }
        val uriString = uri.toString()
        val id = stableId(uriString)
        return Comic(
            id = id,
            sourceId = SOURCE_ID,
            title = cbzReader.getDisplayTitle(uri),
            uriString = uriString,
            coverEntryName = entries.firstOrNull(),
            pageCount = entries.size
        )
    }

    private fun stableId(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val SOURCE_ID = "local_cbz"
    }
}
