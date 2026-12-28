package com.komikreader.app.data.download

import android.content.Context
import android.net.Uri
import com.komikreader.app.data.source.remote.RemoteComicItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Mengunduh file .cbz dari server pribadi ke penyimpanan internal aplikasi
 * agar dapat dibaca 100% offline.
 */
class OfflineDownloader(context: Context) {

    private val downloadsDir = File(context.applicationContext.filesDir, "downloads").apply {
        if (!exists()) mkdirs()
    }

    fun getLocalFile(itemId: String): File = File(downloadsDir, "$itemId.cbz")

    fun isDownloaded(itemId: String): Boolean {
        val file = getLocalFile(itemId)
        return file.exists() && file.length() > 0L
    }

    suspend fun downloadCbz(
        item: RemoteComicItem,
        onProgress: (Float) -> Unit
    ): Uri = withContext(Dispatchers.IO) {
        val targetFile = getLocalFile(item.id)
        val tempFile = File(downloadsDir, "${item.id}.cbz.part")

        val connection = (URL(item.downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Gagal mengunduh (HTTP $code) dari ${item.downloadUrl}")
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            onProgress((downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            onProgress(1f)
            Uri.fromFile(targetFile)
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }
}
