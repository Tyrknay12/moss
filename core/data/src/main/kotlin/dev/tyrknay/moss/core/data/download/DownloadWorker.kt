package dev.tyrknay.moss.core.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.db.entity.DownloadEntity
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.R
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.network.SubsonicApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection

/**
 * Resumable, atomic per-song download. The body is written to `<name>.part` and
 * renamed only after the size is verified, so a killed worker never leaves a
 * playable-looking but truncated file.
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val db: MossDatabase,
    private val api: SubsonicApi,
    private val settings: SettingsRepository,
    private val client: OkHttpClient,
) : CoroutineWorker(context, params) {

    private val songId: String by lazy { inputData.getString(KEY_SONG_ID).orEmpty() }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (songId.isBlank()) return@withContext Result.failure(workDataOf(KEY_ERROR to "Missing song id"))
        val song = db.songDao().getById(songId) ?: return@withContext Result.failure(
            workDataOf(KEY_ERROR to "Unknown song"),
        )
        val appSettings = settings.settings.first()
        val quality = appSettings.downloadQuality
        val dir = File(context.filesDir, DOWNLOAD_DIR).apply { mkdirs() }
        val extension = song.suffix
            ?.replace(Regex("[^A-Za-z0-9]"), "")
            ?.take(8)
            ?.takeIf { it.isNotBlank() }
            ?: "audio"
        val safeName = songId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val finalFile = File(dir, "$safeName.$extension")
        val partFile = File(dir, "$safeName.$extension.part")

        if (finalFile.exists() && finalFile.length() > 0) {
            markDownloaded(finalFile)
            return@withContext Result.success()
        }

        val url = api.downloadUrl(songId, quality.maxBitRate, quality.format)
        val existing = if (partFile.exists()) partFile.length() else 0L

        val stat = StatFs(dir.absolutePath)
        if (stat.availableBytes < MIN_FREE_BYTES) {
            markFailed("Not enough free space")
            return@withContext Result.failure(workDataOf(KEY_ERROR to "Not enough free space"))
        }

        val requestBuilder = Request.Builder().url(url).get()
        if (existing > 0) requestBuilder.header("Range", "bytes=$existing-")

        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == HttpURLConnection.HTTP_OK && existing > 0) {
                    // Server ignored Range: start over.
                    partFile.delete()
                } else if (response.code != HttpURLConnection.HTTP_OK && response.code != HttpURLConnection.HTTP_PARTIAL) {
                    throw IOException("HTTP ${response.code}")
                }
                if (response.code == HttpURLConnection.HTTP_PARTIAL && existing > 0) {
                    // Never append bytes that do not belong at our offset.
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
                    if (length > 0) length + (if (response.code == HttpURLConnection.HTTP_PARTIAL) existing else 0) else null
                }
                updateProgress(existing, total)
                runCatching { setForeground(foregroundInfo(song.title, existing, total)) }
                body.byteStream().use { input ->
                    FileOutputStream(partFile, existing > 0 && response.code == HttpURLConnection.HTTP_PARTIAL).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = if (response.code == HttpURLConnection.HTTP_PARTIAL) existing else 0L
                        var lastReport = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            if (isStopped) return@withContext Result.retry()
                            output.write(buffer, 0, read)
                            written += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport > 500) {
                                lastReport = now
                                updateProgress(written, total)
                                runCatching { setForeground(foregroundInfo(song.title, written, total)) }
                            }
                        }
                        output.fd.sync()
                    }
                }
                // Only verify when the server told us the exact length: transcoded
                // responses may be chunked and differ from the original file size.
                val expected = total
                if (expected != null && partFile.length() != expected) {
                    throw IOException("Size mismatch: got ${partFile.length()}, expected $expected")
                }
            }
            if (!partFile.renameTo(finalFile)) {
                // Some filesystems refuse rename over an existing file; copy atomically-ish.
                finalFile.delete()
                if (!partFile.renameTo(finalFile)) throw IOException("Cannot finalize download")
            }
            markDownloaded(finalFile)
            Result.success()
        } catch (e: IOException) {
            Timber.w(e, "Download failed for %s", songId)
            if (runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                markFailed(e.message ?: "Download failed")
                Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Download failed")))
            }
        }
    }

    private suspend fun updateProgress(bytes: Long, total: Long?) {
        db.downloadDao().upsert(
            DownloadEntity(
                songId = songId,
                state = DownloadState.DOWNLOADING.name,
                filePath = null,
                bytesDownloaded = bytes,
                totalBytes = total,
                error = null,
                albumId = inputData.getString(KEY_ALBUM_ID),
                playlistId = inputData.getString(KEY_PLAYLIST_ID),
                requestedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            ),
        )
        setProgress(workDataOf(KEY_PROGRESS to if (total != null && total > 0) bytes.toFloat() / total else 0f))
    }

    private suspend fun markDownloaded(file: File) {
        db.downloadDao().upsert(
            DownloadEntity(
                songId = songId,
                state = DownloadState.DOWNLOADED.name,
                filePath = file.absolutePath,
                bytesDownloaded = file.length(),
                totalBytes = file.length(),
                error = null,
                albumId = inputData.getString(KEY_ALBUM_ID),
                playlistId = inputData.getString(KEY_PLAYLIST_ID),
                requestedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun markFailed(message: String) {
        db.downloadDao().upsert(
            DownloadEntity(
                songId = songId,
                state = DownloadState.FAILED.name,
                filePath = null,
                bytesDownloaded = 0,
                totalBytes = null,
                error = message,
                albumId = inputData.getString(KEY_ALBUM_ID),
                playlistId = inputData.getString(KEY_PLAYLIST_ID),
                requestedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private fun foregroundInfo(title: String, bytes: Long, total: Long?): ForegroundInfo {
        ensureChannel()
        val progress = if (total != null && total > 0) ((bytes * 100) / total).toInt() else 0
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(context.getString(R.string.download_notification_title))
            .setContentText(
                if (total != null) context.getString(R.string.download_notification_progress, title, progress) else title,
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, total == null)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.download_channel_name), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    companion object {
        const val DOWNLOAD_DIR = "downloads"
        const val CHANNEL_ID = "downloads"
        const val NOTIFICATION_ID = 4201
        const val MAX_RETRIES = 3
        const val MIN_FREE_BYTES = 32L * 1024 * 1024
        const val KEY_SONG_ID = "songId"
        const val KEY_ALBUM_ID = "albumId"
        const val KEY_PLAYLIST_ID = "playlistId"
        const val KEY_PROGRESS = "progress"
        const val KEY_ERROR = "error"

        fun uniqueName(songId: String) = "moss-download-$songId"
    }
}
