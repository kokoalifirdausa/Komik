package com.komikreader.app.data.backup

import android.content.Context
import android.net.Uri
import com.komikreader.app.data.local.ServerPreferences
import com.komikreader.app.data.local.ThemePreferences
import com.komikreader.app.data.local.db.ComicDao
import com.komikreader.app.data.local.db.ComicEntity
import com.komikreader.app.data.local.db.ReadHistoryDao
import com.komikreader.app.data.local.db.ReadHistoryEntity
import com.komikreader.app.data.model.ReadingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class BackupSummary(
    val comicCount: Int,
    val historyCount: Int
)

/**
 * Mengelola ekspor (backup) dan impor (restore) data perpustakaan, riwayat baca,
 * serta preferensi aplikasi dalam format JSON melalui Android SAF.
 */
class BackupManager(
    private val context: Context,
    private val comicDao: ComicDao,
    private val readHistoryDao: ReadHistoryDao,
    private val themePreferences: ThemePreferences,
    private val serverPreferences: ServerPreferences
) {
    suspend fun exportToUri(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val comics = comicDao.getAllOnce()
        val history = readHistoryDao.getAllOnce()

        val root = JSONObject().apply {
            put("version", BACKUP_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put(
                "settings",
                JSONObject().apply {
                    put("isDarkMode", themePreferences.isDarkMode.value)
                    put("serverUrl", serverPreferences.serverUrl.value)
                }
            )
            put(
                "comics",
                JSONArray().apply {
                    comics.forEach { comic ->
                        put(
                            JSONObject().apply {
                                put("id", comic.id)
                                put("sourceId", comic.sourceId)
                                put("title", comic.title)
                                put("uriString", comic.uriString)
                                put("coverEntryName", comic.coverEntryName ?: JSONObject.NULL)
                                put("pageCount", comic.pageCount)
                                put("lastReadPage", comic.lastReadPage)
                                put("lastReadAt", comic.lastReadAt)
                                put("addedAt", comic.addedAt)
                                put("category", comic.category)
                                put("readingMode", comic.readingMode)
                                put("isFavorite", comic.isFavorite)
                                put("coverUrl", comic.coverUrl ?: JSONObject.NULL)
                            }
                        )
                    }
                }
            )
            put(
                "history",
                JSONArray().apply {
                    history.forEach { item ->
                        put(
                            JSONObject().apply {
                                put("comicId", item.comicId)
                                put("title", item.title)
                                put("uriString", item.uriString)
                                put("coverEntryName", item.coverEntryName ?: JSONObject.NULL)
                                put("pageIndex", item.pageIndex)
                                put("pageCount", item.pageCount)
                                put("readAt", item.readAt)
                                put("coverUrl", item.coverUrl ?: JSONObject.NULL)
                            }
                        )
                    }
                }
            )
        }

        val outputStream = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("Tidak dapat menulis ke file backup yang dipilih.")

        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(root.toString(2))
        }

        BackupSummary(comicCount = comics.size, historyCount = history.size)
    }

    suspend fun restoreFromUri(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Tidak dapat membaca file backup yang dipilih.")

        val rawText = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = runCatching { JSONObject(rawText) }
            .getOrElse { throw IOException("File backup bukan format JSON yang valid.") }

        val version = root.optInt("version", 0)
        if (version !in 1..BACKUP_VERSION) {
            throw IOException("Versi file backup ($version) tidak didukung.")
        }

        val comicsArray = root.optJSONArray("comics") ?: JSONArray()
        val parsedComics = mutableListOf<ComicEntity>()
        for (i in 0 until comicsArray.length()) {
            val obj = comicsArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val uriString = obj.optString("uriString")
            if (id.isBlank() || uriString.isBlank()) continue

            val modeStr = obj.optString("readingMode", ReadingMode.LEFT_TO_RIGHT.name)
            val safeMode = runCatching { ReadingMode.valueOf(modeStr) }
                .getOrDefault(ReadingMode.LEFT_TO_RIGHT).name

            parsedComics.add(
                ComicEntity(
                    id = id,
                    sourceId = obj.optString("sourceId", "local_cbz"),
                    title = obj.optString("title", "Komik Lokal"),
                    uriString = uriString,
                    coverEntryName = if (obj.isNull("coverEntryName")) null else obj.optString("coverEntryName"),
                    pageCount = obj.optInt("pageCount", 0).coerceAtLeast(0),
                    lastReadPage = obj.optInt("lastReadPage", 0).coerceAtLeast(0),
                    lastReadAt = obj.optLong("lastReadAt", 0L),
                    addedAt = obj.optLong("addedAt", System.currentTimeMillis()),
                    category = obj.optString("category", "Lokal").ifBlank { "Lokal" },
                    readingMode = safeMode,
                    isFavorite = obj.optBoolean("isFavorite", false),
                    coverUrl = if (obj.isNull("coverUrl")) null else obj.optString("coverUrl").takeIf { it.isNotBlank() }
                )
            )
        }

        val historyArray = root.optJSONArray("history") ?: JSONArray()
        val parsedHistory = mutableListOf<ReadHistoryEntity>()
        for (i in 0 until historyArray.length()) {
            val obj = historyArray.optJSONObject(i) ?: continue
            val comicId = obj.optString("comicId")
            val uriString = obj.optString("uriString")
            if (comicId.isBlank() || uriString.isBlank()) continue

            parsedHistory.add(
                ReadHistoryEntity(
                    comicId = comicId,
                    title = obj.optString("title", "Komik Lokal"),
                    uriString = uriString,
                    coverEntryName = if (obj.isNull("coverEntryName")) null else obj.optString("coverEntryName"),
                    pageIndex = obj.optInt("pageIndex", 0).coerceAtLeast(0),
                    pageCount = obj.optInt("pageCount", 0).coerceAtLeast(0),
                    readAt = obj.optLong("readAt", System.currentTimeMillis()),
                    coverUrl = if (obj.isNull("coverUrl")) null else obj.optString("coverUrl").takeIf { it.isNotBlank() }
                )
            )
        }

        if (parsedComics.isNotEmpty()) {
            comicDao.upsertAll(parsedComics)
        }
        if (parsedHistory.isNotEmpty()) {
            readHistoryDao.upsertAll(parsedHistory)
        }

        val settings = root.optJSONObject("settings")
        if (settings != null) {
            if (settings.has("isDarkMode")) {
                themePreferences.setDarkMode(settings.optBoolean("isDarkMode", true))
            }
            if (settings.has("serverUrl")) {
                serverPreferences.saveServerUrl(settings.optString("serverUrl", ""))
            }
        }

        BackupSummary(comicCount = parsedComics.size, historyCount = parsedHistory.size)
    }

    companion object {
        private const val BACKUP_VERSION = 2
    }
}
