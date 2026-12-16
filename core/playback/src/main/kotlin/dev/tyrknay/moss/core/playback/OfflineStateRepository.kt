package dev.tyrknay.moss.core.playback

import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.DownloadStatus
import dev.tyrknay.moss.core.model.OfflineState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for "can I play this offline": explicit downloads are
 * pinned, the streaming cache is best effort and may be evicted at any time.
 */
@Singleton
class OfflineStateRepository @Inject constructor(
    private val db: MossDatabase,
    private val cache: StreamCache,
    private val musicRepository: MusicRepository,
    private val settingsRepository: SettingsRepository,
) {
    fun observeDownloads(): Flow<Map<String, DownloadStatus>> =
        db.downloadDao().observeAll().map { downloads ->
            downloads.associate { entity ->
                entity.songId to DownloadStatus(
                    songId = entity.songId,
                    state = runCatching { DownloadState.valueOf(entity.state) }.getOrDefault(DownloadState.NOT_AVAILABLE),
                    bytesDownloaded = entity.bytesDownloaded,
                    totalBytes = entity.totalBytes,
                    error = entity.error,
                )
            }
        }

    suspend fun stateFor(songId: String): OfflineState {
        val download = db.downloadDao().get(songId)
        when (download?.state) {
            DownloadState.DOWNLOADED.name -> return OfflineState.DOWNLOADED
            DownloadState.QUEUED.name, DownloadState.DOWNLOADING.name -> return OfflineState.DOWNLOADING
            else -> Unit
        }
        val settings = settingsRepository.settings.first()
        val url = musicRepository.streamUrl(songId, settings.streamQuality)
        return if (cache.isCached(url)) OfflineState.CACHED else OfflineState.NOT_AVAILABLE
    }
}
