package dev.tyrknay.moss.core.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-wide connection to [MossPlaybackService]. UI code observes [state] and
 * [positionMs] and never touches ExoPlayer directly.
 */
@Singleton
class PlaybackConnection @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicRepository: MusicRepository,
    private val settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var cachedTimeline: Any? = null
    private var cachedQueue: List<QueueItem> = emptyList()
    private var cachedCount = -1
    private var positionJob: Job? = null
    private var sleepJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            sync(player)
        }
    }

    init {
        connect()
    }

    fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, MossPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { mediaController ->
                        controller = mediaController
                        mediaController.addListener(listener)
                        sync(mediaController)
                        startPositionTicker()
                    }
                    .onFailure { error ->
                        Timber.w(error, "Cannot connect to playback service")
                        _state.update { it.copy(connected = false, error = error.message) }
                    }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    suspend fun playSongs(songs: List<Song>, startIndex: Int = 0, positionMs: Long = 0L) {
        if (songs.isEmpty()) return
        val mediaController = awaitController() ?: return
        val settings = settingsRepository.settings.first()
        val items = songs.map { it.toMediaItem(settings.streamQuality) }
        mediaController.setMediaItems(items, startIndex.coerceIn(items.indices), positionMs)
        mediaController.prepare()
        mediaController.play()
    }

    suspend fun playSong(song: Song) = playSongs(listOf(song))

    suspend fun playNext(song: Song) {
        val mediaController = awaitController() ?: return
        val settings = settingsRepository.settings.first()
        val index = (mediaController.currentMediaItemIndex + 1)
            .coerceIn(0, mediaController.mediaItemCount)
        mediaController.addMediaItem(index, song.toMediaItem(settings.streamQuality))
    }

    suspend fun addToQueue(song: Song) {
        val mediaController = awaitController() ?: return
        val settings = settingsRepository.settings.first()
        mediaController.addMediaItem(song.toMediaItem(settings.streamQuality))
    }

    fun stopPlayback() {
        val mediaController = controller ?: return
        mediaController.stop()
        mediaController.clearMediaItems()
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) mediaController.pause() else mediaController.play()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0))
        _positionMs.value = positionMs.coerceAtLeast(0)
    }

    fun seekToNext() {
        controller?.seekToNextMediaItem()
    }

    fun seekToPrevious() {
        val mediaController = controller ?: return
        if (mediaController.currentPosition > 3000) mediaController.seekTo(0) else mediaController.seekToPreviousMediaItem()
    }

    fun setShuffle(enabled: Boolean) {
        controller?.shuffleModeEnabled = enabled
    }

    fun cycleRepeat() {
        val mediaController = controller ?: return
        mediaController.repeatMode = when (mediaController.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val mediaController = controller ?: return
        if (from !in 0 until mediaController.mediaItemCount) return
        if (to !in 0 until mediaController.mediaItemCount) return
        mediaController.moveMediaItem(from, to)
    }

    fun removeQueueItem(index: Int) {
        controller?.removeMediaItem(index)
    }

    fun playQueueItem(index: Int) {
        val mediaController = controller ?: return
        if (index !in 0 until mediaController.mediaItemCount) return
        mediaController.seekTo(index, 0)
        mediaController.play()
    }

    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerEndsAt = null) }
            return
        }
        val endsAt = System.currentTimeMillis() + minutes * 60_000L
        _state.update { it.copy(sleepTimerEndsAt = endsAt) }
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            controller?.pause()
            _state.update { it.copy(sleepTimerEndsAt = null) }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    /** Waits for the service connection, so a tap right after launch is not lost. */
    private suspend fun awaitController(): MediaController? {
        controller?.let { return it }
        val future = controllerFuture ?: return null
        return suspendCancellableCoroutine { continuation ->
            future.addListener(
                {
                    val result = runCatching { future.get() }.getOrNull()
                    if (result != null) continuation.resume(result) else continuation.resume(null)
                },
                ContextCompat.getMainExecutor(context),
            )
        }
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        positionJob = scope.launch {
            // No subscribers (screen off / app in background) means no ticks.
            _positionMs.subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .collectLatest { hasSubscribers ->
                    if (!hasSubscribers) return@collectLatest
                    while (isActive) {
                        val mediaController = controller
                        if (mediaController != null) {
                            _positionMs.value = mediaController.currentPosition.coerceAtLeast(0)
                        }
                        delay(if (mediaController?.isPlaying == true) 250 else 1_000)
                    }
                }
        }
    }

    private fun sync(player: Player) {
        val timeline = player.currentTimeline
        val queue = if (timeline !== cachedTimeline || player.mediaItemCount != cachedCount) {
            cachedTimeline = timeline
            cachedCount = player.mediaItemCount
            (0 until cachedCount)
                .map { index -> player.getMediaItemAt(index).toQueueItem() }
                .also { cachedQueue = it }
        } else {
            cachedQueue
        }
        val index = player.currentMediaItemIndex.takeIf { it in queue.indices } ?: 0
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: queue.getOrNull(index)?.durationMs ?: 0
        _state.update {
            it.copy(
                connected = true,
                current = queue.getOrNull(index),
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                durationMs = duration,
                queue = queue,
                currentIndex = index,
                shuffle = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
            )
        }
    }

    private fun Song.toMediaItem(quality: dev.tyrknay.moss.core.model.StreamQuality): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setDurationMs(durationMs)
            .setArtworkUri(musicRepository.coverArtUrl(coverArtId, 512)?.toUri())
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(musicRepository.streamUrl(id, quality))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toQueueItem(): QueueItem {
        val metadata = mediaMetadata
        return QueueItem(
            id = mediaId ?: "",
            title = metadata.title?.toString().orEmpty().ifBlank { "Unknown title" },
            artist = metadata.artist?.toString(),
            album = metadata.albumTitle?.toString(),
            artworkUri = metadata.artworkUri?.toString(),
            durationMs = metadata.durationMs ?: 0L,
        )
    }
}

private fun String.toUri() = android.net.Uri.parse(this)
