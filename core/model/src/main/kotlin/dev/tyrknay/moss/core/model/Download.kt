package dev.tyrknay.moss.core.model

/**
 * Single source of truth for the offline state of a song, shared by every screen.
 * [CACHED] means the stream cache may still evict it; [DOWNLOADED] is pinned and
 * is only removed explicitly by the user.
 */
enum class DownloadState {
    NOT_AVAILABLE,
    QUEUED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED,
}

data class DownloadStatus(
    val songId: String,
    val state: DownloadState,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long? = null,
    val error: String? = null,
) {
    val progress: Float
        get() = when {
            state == DownloadState.DOWNLOADED -> 1f
            totalBytes != null && totalBytes > 0 -> (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
            else -> 0f
        }
}

/** Unified offline indicator: explicit downloads win over the streaming cache. */
enum class OfflineState { NOT_AVAILABLE, CACHED, DOWNLOADING, DOWNLOADED }
