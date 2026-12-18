package dev.tyrknay.moss.core.data.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resumable HTTP download into a `.part` file with atomic rename.
 * Pure Java/OkHttp so it can be unit tested without Android.
 */
@Singleton
class FileDownloader @Inject constructor(
    private val client: OkHttpClient,
) {
    suspend fun download(
        url: String,
        partFile: File,
        finalFile: File,
        onProgress: suspend (downloaded: Long, total: Long?) -> Unit = { _, _ -> },
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (finalFile.exists() && finalFile.length() > 0) return@runCatching finalFile
            partFile.parentFile?.mkdirs()
            var existing = if (partFile.exists()) partFile.length() else 0L
            val request = Request.Builder().url(url).get()
            if (existing > 0) request.header("Range", "bytes=$existing-")

            client.newCall(request.build()).execute().use { response ->
                if (response.code == HttpURLConnection.HTTP_OK && existing > 0) {
                    // Server ignored Range: start over.
                    partFile.delete()
                    existing = 0
                } else if (response.code != HttpURLConnection.HTTP_OK && response.code != HttpURLConnection.HTTP_PARTIAL) {
                    throw IOException("HTTP ${response.code}")
                }
                if (response.code == HttpURLConnection.HTTP_PARTIAL && existing > 0) {
                    val rangeStart = response.header("Content-Range")
                        ?.substringAfter("bytes ", "")
                        ?.substringBefore('-')
                        ?.toLongOrNull()
                    if (rangeStart != existing) {
                        partFile.delete()
                        throw IOException("Unexpected Content-Range start: $rangeStart")
                    }
                }
                val body = response.body ?: throw IOException("Empty body")
                val total = body.contentLength().let { length ->
                    if (length > 0) {
                        length + (if (response.code == HttpURLConnection.HTTP_PARTIAL) existing else 0)
                    } else {
                        null
                    }
                }
                body.byteStream().use { input ->
                    FileOutputStream(
                        partFile,
                        existing > 0 && response.code == HttpURLConnection.HTTP_PARTIAL,
                    ).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = if (response.code == HttpURLConnection.HTTP_PARTIAL) existing else 0L
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            written += read
                            onProgress(written, total)
                        }
                        output.fd.sync()
                    }
                }
                // Only verify when the server told us the exact length: transcoded
                // responses may be chunked and differ from the original file size.
                if (total != null && partFile.length() != total) {
                    throw IOException("Size mismatch: got ${partFile.length()}, expected $total")
                }
            }
            if (!partFile.renameTo(finalFile)) {
                finalFile.delete()
                if (!partFile.renameTo(finalFile)) throw IOException("Cannot finalize download")
            }
            finalFile
        }
    }
}
