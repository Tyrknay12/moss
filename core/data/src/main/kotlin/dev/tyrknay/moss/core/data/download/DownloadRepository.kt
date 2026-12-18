package dev.tyrknay.moss.core.data.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.db.entity.DownloadEntity
import dev.tyrknay.moss.core.data.mapper.toDomain
import dev.tyrknay.moss.core.data.mapper.toEntity
import dev.tyrknay.moss.core.data.mapper.toStatus
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.DownloadStatus
import dev.tyrknay.moss.core.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: MossDatabase,
    private val musicRepository: MusicRepository,
    private val settings: SettingsRepository,
) {
    private val workManager: WorkManager get() = WorkManager.getInstance(context)
    private val downloadDao get() = db.downloadDao()

    fun observeStates(): Flow<Map<String, DownloadStatus>> =
        downloadDao.observeAll().map { list -> list.associate { it.songId to it.toStatus() } }

    /** Only state changes, not byte progress - safe to keep in screen state. */
    fun observeIndicators(): Flow<Map<String, DownloadState>> =
        downloadDao.observeAll()
            .map { list ->
                list.mapNotNull { entity ->
                    runCatching { entity.songId to DownloadState.valueOf(entity.state) }.getOrNull()
                }.toMap()
            }
            .distinctUntilChanged()

    fun observeState(songId: String): Flow<DownloadStatus?> =
        downloadDao.observe(songId).map { it?.toStatus() }

    fun observeTotalBytes(): Flow<Long> = downloadDao.observeTotalBytes()

    fun observeDownloadedCount(): Flow<Int> = downloadDao.observeDownloadedCount()

    suspend fun enqueueSong(song: Song, albumId: String? = null, playlistId: String? = null) {
        db.songDao().upsert(song.toEntity())
        val existing = downloadDao.get(song.id)
        if (existing?.state == DownloadState.DOWNLOADED.name) return
        downloadDao.upsert(
            DownloadEntity(
                songId = song.id,
                state = DownloadState.QUEUED.name,
                filePath = existing?.filePath,
                bytesDownloaded = existing?.bytesDownloaded ?: 0,
                totalBytes = existing?.totalBytes ?: song.sizeBytes,
                error = null,
                albumId = albumId ?: existing?.albumId,
                playlistId = playlistId ?: existing?.playlistId,
                requestedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            ),
        )
        val wifiOnly = settings.settings.first().wifiOnlyDownloads
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresStorageNotLow(true)
            .build()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .setInputData(
                workDataOf(
                    DownloadWorker.KEY_SONG_ID to song.id,
                    DownloadWorker.KEY_ALBUM_ID to albumId,
                    DownloadWorker.KEY_PLAYLIST_ID to playlistId,
                ),
            )
            .build()
        workManager.enqueueUniqueWork(DownloadWorker.uniqueName(song.id), ExistingWorkPolicy.KEEP, request)
    }

    suspend fun enqueueAlbum(albumId: String) {
        val album = musicRepository.album(albumId) ?: return
        album.songs.forEach { song -> enqueueSong(song, albumId = albumId) }
    }

    suspend fun enqueuePlaylist(playlistId: String) {
        val playlist = musicRepository.playlist(playlistId) ?: return
        playlist.songs.forEach { song -> enqueueSong(song, playlistId = playlistId) }
    }

    suspend fun cancel(songId: String) {
        workManager.cancelUniqueWork(DownloadWorker.uniqueName(songId))
        downloadDao.delete(songId)
    }

    suspend fun remove(songId: String) {
        workManager.cancelUniqueWork(DownloadWorker.uniqueName(songId))
        val entry = downloadDao.get(songId)
        val dir = File(context.filesDir, DownloadWorker.DOWNLOAD_DIR)
        val prefix = songId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val files = buildList {
            entry?.filePath?.let { add(File(it)) }
            dir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { add(it) }
        }
        files.forEach { file -> runCatching { file.delete() } }
        downloadDao.delete(songId)
    }

    suspend fun removeAll() {
        downloadDao.active().forEach { workManager.cancelUniqueWork(DownloadWorker.uniqueName(it.songId)) }
        workManager.cancelAllWorkByTag(TAG)
        val dir = File(context.filesDir, DownloadWorker.DOWNLOAD_DIR)
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        downloadDao.clear()
    }

    suspend fun localFile(songId: String): File? {
        val entry = downloadDao.get(songId) ?: return null
        if (entry.state != DownloadState.DOWNLOADED.name) return null
        return entry.filePath?.let(::File)?.takeIf { it.exists() }
    }

    fun observeDownloadedSongs(): Flow<List<Song>> = db.songDao().observeDownloaded().map { list -> list.map { it.toDomain() } }

    fun observeSongsWithDownloads(): Flow<List<Song>> =
        db.songDao().observeSongsWithDownloads().map { list -> list.map { it.toDomain() } }

    fun retry(songId: String) {
        Timber.i("Retry requested for %s", songId)
        workManager.enqueueUniqueWork(
            DownloadWorker.uniqueName(songId),
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DownloadWorker>()
                .setInputData(workDataOf(DownloadWorker.KEY_SONG_ID to songId))
                .build(),
        )
    }

    private companion object {
        const val TAG = "moss-download"
    }
}
