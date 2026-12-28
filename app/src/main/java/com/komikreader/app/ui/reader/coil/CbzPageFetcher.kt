package com.komikreader.app.ui.reader.coil

import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import com.komikreader.app.data.source.local.CbzReader
import okio.Buffer
import java.io.IOException

/**
 * Request model khusus untuk Coil agar dapat memuat satu gambar langsung dari dalam file .cbz.
 */
data class CbzPageRequest(
    val uriString: String,
    val entryName: String
)

class CbzPageKeyer : Keyer<CbzPageRequest> {
    override fun key(data: CbzPageRequest, options: Options): String {
        return "cbz:${data.uriString}::${data.entryName}"
    }
}

class CbzPageFetcher(
    private val data: CbzPageRequest,
    private val options: Options,
    private val cbzReader: CbzReader
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val bytes = cbzReader.readEntryBytes(Uri.parse(data.uriString), data.entryName)
            ?: throw IOException("Halaman tidak ditemukan di CBZ: ${data.entryName}")

        val buffer = Buffer().write(bytes)
        val mimeType = when (data.entryName.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            else -> "image/jpeg"
        }

        return SourceResult(
            source = ImageSource(source = buffer, context = options.context),
            mimeType = mimeType,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val cbzReader: CbzReader) : Fetcher.Factory<CbzPageRequest> {
        override fun create(
            data: CbzPageRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = CbzPageFetcher(data, options, cbzReader)
    }
}
