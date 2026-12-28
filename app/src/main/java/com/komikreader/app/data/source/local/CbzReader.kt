package com.komikreader.app.data.source.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * Helper untuk membaca struktur dan isi gambar dari file .cbz (arsip ZIP)
 * menggunakan Android ContentResolver (mendukung content:// URI dari SAF).
 */
class CbzReader(private val context: Context) {

    private val supportedExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    /**
     * Mengambil nama file asli dari URI SAF (tanpa ekstensi .cbz untuk dijadikan judul).
     */
    fun getDisplayTitle(uri: Uri): String {
        val rawName = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "Komik Lokal"

        return rawName
            .substringAfterLast('/')
            .removeSuffix(".cbz")
            .removeSuffix(".CBZ")
            .removeSuffix(".zip")
            .removeSuffix(".ZIP")
            .ifBlank { "Komik Lokal" }
    }

    /**
     * Memindai arsip CBZ dan mengembalikan daftar nama entry gambar yang sudah diurutkan natural
     * (contoh: page_2.jpg sebelum page_10.jpg).
     */
    suspend fun listImageEntries(uri: Uri): List<String> = withContext(Dispatchers.IO) {
        val entries = mutableListOf<String>()
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Tidak dapat membuka file CBZ: $uri")

        inputStream.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory && isValidImageEntry(name)) {
                        entries.add(name)
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        entries.sortedWith(naturalOrderComparator)
    }

    /**
     * Membaca satu halaman gambar dari arsip CBZ berdasarkan nama entry.
     * Dipakai oleh Coil Fetcher agar tidak perlu mengekstrak seluruh file CBZ ke disk.
     */
    fun readEntryBytes(uri: Uri, targetEntryName: String): ByteArray? {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        return inputStream.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name == targetEntryName) {
                        return@use zip.readBytes()
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
                null
            }
        }
    }

    private fun isValidImageEntry(entryName: String): Boolean {
        val normalized = entryName.replace('\\', '/')
        val fileName = normalized.substringAfterLast('/')
        if (normalized.contains("__MACOSX/")) return false
        if (fileName.startsWith(".")) return false
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in supportedExtensions
    }

    companion object {
        private val tokenRegex = Regex("(\\d+)|(\\D+)")

        /**
         * Natural sort comparator agar urutan halaman seperti 1, 2, 10 tidak menjadi 1, 10, 2.
         */
        val naturalOrderComparator: Comparator<String> = Comparator { a, b ->
            val tokensA = tokenRegex.findAll(a.lowercase()).map { it.value }.toList()
            val tokensB = tokenRegex.findAll(b.lowercase()).map { it.value }.toList()
            val minSize = minOf(tokensA.size, tokensB.size)

            for (i in 0 until minSize) {
                val partA = tokensA[i]
                val partB = tokensB[i]
                val numA = partA.toBigIntegerOrNull()
                val numB = partB.toBigIntegerOrNull()

                val cmp = if (numA != null && numB != null) {
                    numA.compareTo(numB)
                } else {
                    partA.compareTo(partB)
                }
                if (cmp != 0) return@Comparator cmp
            }
            tokensA.size.compareTo(tokensB.size)
        }
    }
}
