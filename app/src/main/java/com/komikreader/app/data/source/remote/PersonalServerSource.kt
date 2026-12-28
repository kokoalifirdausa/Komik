package com.komikreader.app.data.source.remote

import com.komikreader.app.data.model.Chapter
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.Page
import com.komikreader.app.data.source.ComicSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class RemoteComicItem(
    val id: String,
    val title: String,
    val downloadUrl: String,
    val coverUrl: String? = null,
    val category: String = "Server",
    val pageCount: Int = 0
)

/**
 * Implementasi [ComicSource] untuk katalog komik dari server pribadi (HTTP/HTTPS JSON).
 * Format catalog.json yang didukung:
 * ```json
 * {
 *   "comics": [
 *     {
 *       "id": "komik-01",
 *       "title": "Contoh Komik",
 *       "downloadUrl": "komik-01.cbz",
 *       "coverUrl": "covers/komik-01.jpg",
 *       "category": "Manga",
 *       "pageCount": 24
 *     }
 *   ]
 * }
 * ```
 * (Bisa juga berupa JSON Array langsung `[...]`).
 */
class PersonalServerSource(
    private val baseUrlProvider: () -> String
) : ComicSource {

    override val id: String = SOURCE_ID
    override val name: String = "Server Pribadi"
    override val lang: String = "all"
    override val isRemote: Boolean = true

    override suspend fun fetchComics(query: String, page: Int): List<Comic> {
        val items = fetchCatalog()
        val filtered = if (query.isBlank()) items else {
            items.filter { it.title.contains(query, ignoreCase = true) }
        }
        return filtered.map { item ->
            Comic(
                id = "${SOURCE_ID}_${item.id}",
                sourceId = SOURCE_ID,
                title = item.title,
                uriString = item.downloadUrl,
                coverEntryName = null,
                pageCount = item.pageCount,
                category = item.category
            )
        }
    }

    override suspend fun fetchComicDetails(comicId: String): Comic? {
        return fetchComics().firstOrNull { it.id == comicId }
    }

    override suspend fun fetchChapters(comic: Comic): List<Chapter> {
        return listOf(
            Chapter(
                id = "${comic.id}_ch1",
                comicId = comic.id,
                title = comic.title,
                uriString = comic.uriString
            )
        )
    }

    override suspend fun fetchPages(chapter: Chapter): List<Page> {
        // File dari server pribadi diunduh sebagai CBZ lokal agar bisa dibaca offline penuh.
        return emptyList()
    }

    suspend fun fetchCatalog(overrideUrl: String? = null): List<RemoteComicItem> =
        withContext(Dispatchers.IO) {
            val rawInput = (overrideUrl ?: baseUrlProvider()).trim()
            if (rawInput.isBlank()) {
                throw IllegalArgumentException("Masukkan alamat server terlebih dahulu.")
            }

            val catalogUrl = when {
                rawInput.endsWith(".json", ignoreCase = true) -> rawInput
                else -> "${rawInput.trimEnd('/')}/catalog.json"
            }

            val baseDirUrl = catalogUrl.substringBeforeLast('/') + "/"
            val connection = (URL(catalogUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
            }

            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IOException("Server merespons HTTP $code saat mengambil $catalogUrl")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }.trim()
                parseCatalogJson(body, baseDirUrl)
            } finally {
                connection.disconnect()
            }
        }

    private fun parseCatalogJson(jsonText: String, baseDirUrl: String): List<RemoteComicItem> {
        val array: JSONArray = if (jsonText.startsWith("[")) {
            JSONArray(jsonText)
        } else {
            val root = JSONObject(jsonText)
            root.optJSONArray("comics")
                ?: root.optJSONArray("items")
                ?: throw IOException("Format JSON tidak memiliki array 'comics' atau 'items'.")
        }

        val results = mutableListOf<RemoteComicItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val rawDownload = obj.optString("downloadUrl").ifBlank { obj.optString("url") }
            if (rawDownload.isBlank()) continue

            val rawTitle = obj.optString("title").ifBlank {
                rawDownload.substringAfterLast('/').removeSuffix(".cbz").ifBlank { "Komik #${i + 1}" }
            }
            val rawId = obj.optString("id").ifBlank { "item_$i" }
            val rawCover = obj.optString("coverUrl").ifBlank { obj.optString("cover") }
            val category = obj.optString("category").ifBlank { "Server" }
            val pageCount = obj.optInt("pageCount", 0).coerceAtLeast(0)

            results.add(
                RemoteComicItem(
                    id = sanitizeId(rawId),
                    title = rawTitle,
                    downloadUrl = resolveUrl(baseDirUrl, rawDownload),
                    coverUrl = rawCover.takeIf { it.isNotBlank() }?.let { resolveUrl(baseDirUrl, it) },
                    category = category,
                    pageCount = pageCount
                )
            )
        }
        return results
    }

    private fun resolveUrl(baseDirUrl: String, maybeRelative: String): String {
        return if (maybeRelative.startsWith("http://", ignoreCase = true) ||
            maybeRelative.startsWith("https://", ignoreCase = true)
        ) {
            maybeRelative
        } else {
            baseDirUrl + maybeRelative.trimStart('/')
        }
    }

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "comic" }
    }

    companion object {
        const val SOURCE_ID = "personal_server"
    }
}
