package dev.tyrknay.moss.core.playback

data class QueueItem(
    val id: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUri: String?,
    val durationMs: Long,
)

data class PlaybackState(
    val connected: Boolean = false,
    val current: QueueItem? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val sleepTimerEndsAt: Long? = null,
    val error: String? = null,
)

enum class RepeatMode { OFF, ALL, ONE }
