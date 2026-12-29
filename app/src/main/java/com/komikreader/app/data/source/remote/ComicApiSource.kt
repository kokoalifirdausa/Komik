package com.komikreader.app.data.source.remote

import com.komikreader.app.data.model.Page
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ApiSource(
    val id: String,
    val name: String,
    val baseUrl: String = ""
)

data class ApiComic(
    val source: String,
    val id: String,
    val slug: String? = null,
    val title: String,
    val altTitle: String? = null,
    val type: String? = null,
    val status: String? = null,
    val cover: String? = null,
    val rating: Double? = null,
    val totalChapters: Int? = null,
    val latestChapter: Double? = null,
    val latestChapterAt: String? = null,
    val url: String = "",
    val description: String? = null,
    val genres: List<String> = emptyList(),
    val authors: List<String> = emptyList(),
    val releaseYear: String? = null,
    val views: Long? = null,
    val similar: List<ApiComic> = emptyList()
)

data class ApiHomeSection(
    val key: String,
    val title: String,
    val items: List<ApiComic>
)

data class ApiHomeResult(
    val source: String,
    val sections: List<ApiHomeSection>
)

data class ApiComicList(
    val source: String,
    val page: Int,
    val limit: Int,
    val hasNext: Boolean,
    val total: Int?,
    val items: List<ApiComic>
)

data class ApiChapter(
    val source: String,
    val id: String,
    val number: Double? = null,
    val title: String? = null,
    val releasedAt: String? = null
)

data class ApiChapterList(
    val source: String,
    val comicId: String? = null,
    val page: Int,
    val limit: Int,
    val order: String,
    val hasNext: Boolean,
    val total: Int,
    val items: List<ApiChapter>
)

data class ApiChapterPage(
    val index: Int,
    val url: String,
    val fallbackUrls: List<String> = emptyList()
)

data class ApiChapterDetail(
    val source: String,
    val chapterId: String,
    val comicId: String? = null,
    val comicTitle: String? = null,
    val number: Double? = null,
    val title: String? = null,
    val pages: List<ApiChapterPage> = emptyList(),
    val prevChapterId: String? = null,
    val nextChapterId: String? = null
)

/**
 * Klien untuk REST API comic-api (lihat C:\Users\acer\comic-api).
 * Dipakai tab Jelajah untuk katalog online, pencarian, chapter, dan gambar via proxy /api/image.
 */
class ComicApiSource(
    private val baseUrlProvider: () -> String
) {

    suspend fun fetchSources(): List<ApiSource> {
        val root = getJson("/api/sources")
        return parseSources(root)
    }

    suspend fun fetchHome(source: String): ApiHomeResult {
        val root = getJson("/api/${encodePath(source)}/home")
        val sectionsArray = root.optJSONArray("sections") ?: JSONArray()
        val sections = buildList {
            for (i in 0 until sectionsArray.length()) {
                val obj = sectionsArray.optJSONObject(i) ?: continue
                val items = parseComicArray(obj.optJSONArray("items"))
                if (items.isNotEmpty()) {
                    add(
                        ApiHomeSection(
                            key = obj.optString("key"),
                            title = obj.optString("title").ifBlank { obj.optString("key") },
                            items = items
                        )
                    )
                }
            }
        }
        return ApiHomeResult(source = root.optString("source", source), sections = sections)
    }

    suspend fun fetchRanking(
        source: String,
        period: String,
        page: Int = 1,
        limit: Int = 20,
        type: String? = null
    ): ApiComicList {
        val root = getJson(
            "/api/${encodePath(source)}/ranking",
            mapOf(
                "period" to period,
                "page" to page.toString(),
                "limit" to limit.toString(),
                "type" to type
            )
        )
        return parseComicList(root, source)
    }

    suspend fun fetchComics(
        source: String,
        query: String? = null,
        page: Int = 1,
        limit: Int = 30,
        type: String? = null,
        status: String? = null,
        genre: String? = null,
        sort: String? = null
    ): ApiComicList {
        val root = getJson(
            "/api/${encodePath(source)}/comics",
            mapOf(
                "q" to query,
                "page" to page.toString(),
                "limit" to limit.toString(),
                "type" to type,
                "status" to status,
                "genre" to genre,
                "sort" to sort
            )
        )
        return parseComicList(root, source)
    }

    suspend fun fetchComic(source: String, idOrSlug: String): ApiComic {
        val root = getJson("/api/${encodePath(source)}/comics/${encodePath(idOrSlug)}")
        return parseComic(root)
    }

    suspend fun fetchChapters(
        source: String,
        idOrSlug: String,
        page: Int = 1,
        limit: Int = 50,
        order: String = "desc"
    ): ApiChapterList {
        val root = getJson(
            "/api/${encodePath(source)}/comics/${encodePath(idOrSlug)}/chapters",
            mapOf("page" to page.toString(), "limit" to limit.toString(), "order" to order)
        )
        val items = buildList {
            val arr = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    ApiChapter(
                        source = obj.optString("source", source),
                        id = obj.optString("id"),
                        number = obj.nullableDouble("number"),
                        title = obj.nullableString("title"),
                        releasedAt = obj.nullableString("releasedAt")
                    )
                )
            }
        }
        return ApiChapterList(
            source = root.optString("source", source),
            comicId = root.nullableString("comicId"),
            page = root.optInt("page", page),
            limit = root.optInt("limit", limit),
            order = root.optString("order", order),
            hasNext = root.optBoolean("hasNext", false),
            total = root.optInt("total", items.size),
            items = items
        )
    }

    suspend fun fetchChapter(source: String, chapterId: String): ApiChapterDetail {
        val root = getJson("/api/${encodePath(source)}/chapters/${encodePath(chapterId)}")
        val pages = buildList {
            val arr = root.optJSONArray("pages") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    ApiChapterPage(
                        index = obj.optInt("index", i),
                        url = obj.optString("url"),
                        fallbackUrls = obj.stringList("fallbackUrls")
                    )
                )
            }
        }
        return ApiChapterDetail(
            source = root.optString("source", source),
            chapterId = root.optString("chapterId", chapterId),
            comicId = root.nullableString("comicId"),
            comicTitle = root.nullableString("comicTitle"),
            number = root.nullableDouble("number"),
            title = root.nullableString("title"),
            pages = pages,
            prevChapterId = root.nullableString("prevChapterId"),
            nextChapterId = root.nullableString("nextChapterId")
        )
    }

    /** Mengambil halaman chapter online sebagai [Page] dengan URL gambar yang sudah di-proxy. */
    suspend fun fetchPages(source: String, chapterId: String): List<Page> {
        val chapter = fetchChapter(source, chapterId)
        return chapter.pages
            .filter { it.url.isNotBlank() }
            .mapIndexed { index, page ->
                Page(
                    index = index,
                    imageUrl = imageProxyUrl(page.url, source)
                )
            }
    }

    /** URL proxy gambar comic-api; dipakai juga untuk cover agar bebas hotlink/CORS. */
    fun imageProxyUrl(imageUrl: String, source: String): String {
        val base = baseUrlProvider().trim().trimEnd('/')
        if (base.isEmpty()) return imageUrl
        return "$base/api/image?url=${encode(imageUrl)}&source=${encode(source)}"
    }

    private fun parseSources(root: JSONObject): List<ApiSource> {
        val arr = root.optJSONArray("sources") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isNotBlank()) {
                    add(ApiSource(id = id, name = obj.optString("name", id), baseUrl = obj.optString("baseUrl")))
                }
            }
        }
    }

    private fun parseComicList(root: JSONObject, source: String): ApiComicList {
        return ApiComicList(
            source = root.optString("source", source),
            page = root.optInt("page", 1),
            limit = root.optInt("limit", 0),
            hasNext = root.optBoolean("hasNext", false),
            total = root.nullableInt("total"),
            items = parseComicArray(root.optJSONArray("items"))
        )
    }

    private fun parseComicArray(arr: JSONArray?): List<ApiComic> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val comic = parseComic(obj)
                if (comic.id.isNotBlank() && comic.title.isNotBlank()) add(comic)
            }
        }
    }

    private fun parseComic(json: JSONObject): ApiComic {
        val similarArr = json.optJSONArray("similar")
        return ApiComic(
            source = json.optString("source"),
            id = json.optString("id"),
            slug = json.nullableString("slug"),
            title = json.optString("title"),
            altTitle = json.nullableString("altTitle"),
            type = json.nullableString("type"),
            status = json.nullableString("status"),
            cover = json.nullableString("cover"),
            rating = json.nullableDouble("rating"),
            totalChapters = json.nullableInt("totalChapters"),
            latestChapter = json.nullableDouble("latestChapter"),
            latestChapterAt = json.nullableString("latestChapterAt"),
            url = json.optString("url"),
            description = json.nullableString("description"),
            genres = json.stringList("genres"),
            authors = json.stringList("authors"),
            releaseYear = json.nullableString("releaseYear"),
            views = if (!json.has("views") || json.isNull("views")) null else json.optLong("views"),
            similar = parseComicArray(similarArr)
        )
    }

    private suspend fun getJson(path: String, params: Map<String, String?> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val base = baseUrlProvider().trim().trimEnd('/')
            if (base.isEmpty()) throw IOException("Alamat server comic-api belum diatur.")

            val query = params.entries
                .filter { (_, value) -> !value.isNullOrBlank() }
                .joinToString("&") { (key, value) -> "${encode(key)}=${encode(value.orEmpty())}" }
            val fullUrl = if (query.isEmpty()) "$base$path" else "$base$path?$query"

            val connection = try {
                URL(fullUrl).openConnection() as HttpURLConnection
            } catch (e: Exception) {
                throw IOException("URL comic-api tidak valid: $base")
            }

            connection.requestMethod = "GET"
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept", "application/json")

            try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val message = runCatching {
                        JSONObject(body).optJSONObject("error")?.optString("message")
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                    throw IOException(message ?: "Server comic-api merespons HTTP $code")
                }
                runCatching { JSONObject(body) }.getOrElse {
                    throw IOException("Respons comic-api bukan JSON yang valid.")
                }
            } finally {
                connection.disconnect()
            }
        }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun encodePath(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun JSONObject.nullableString(name: String): String? {
        if (!has(name) || isNull(name)) return null
        return optString(name).trim().takeIf { it.isNotEmpty() && it != "null" }
    }

    private fun JSONObject.nullableInt(name: String): Int? {
        if (!has(name) || isNull(name)) return null
        val value = optInt(name, Int.MIN_VALUE)
        return if (value == Int.MIN_VALUE) null else value
    }

    private fun JSONObject.nullableDouble(name: String): Double? {
        if (!has(name) || isNull(name)) return null
        val value = optDouble(name, Double.NaN)
        return if (value.isNaN()) null else value
    }

    private fun JSONObject.stringList(name: String): List<String> {
        val arr = optJSONArray(name) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val value = arr.optString(i).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    companion object {
        const val SOURCE_ID = "comic_api"
    }
}
