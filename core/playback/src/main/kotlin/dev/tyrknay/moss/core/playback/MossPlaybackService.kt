package dev.tyrknay.moss.core.playback

import android.content.Intent
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import dagger.hilt.android.AndroidEntryPoint
import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.AppSettings
import dev.tyrknay.moss.core.model.AlbumListType
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.network.SubsonicApi
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.math.min

@OptIn(UnstableApi::class)
@AndroidEntryPoint
class MossPlaybackService : MediaLibraryService() {

    @Inject lateinit var streamCache: StreamCache
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var musicRepository: MusicRepository
    @Inject lateinit var downloadRepository: DownloadRepository
    @Inject lateinit var bitmapLoader: BitmapLoader
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var api: SubsonicApi

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val downloadedFiles = ConcurrentHashMap<String, String>()

    private lateinit var playerA: ExoPlayer
    private lateinit var player: ExoPlayer
    private var standby: ExoPlayer? = null
    private var crossfadeJob: Job? = null
    private var crossfadeSeconds = 0
    private var audioFocusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false
    private var focusHeld = false
    private var pausedForFocusLoss = false
    private var ducked = false
    private var mediaSession: MediaLibrarySession? = null
    private var castContext: CastContext? = null
    private var castPlayer: CastPlayer? = null
    private var castSessionListener: SessionManagerListener<CastSession>? = null
    private var saveQueueJob: Job? = null
    private var scrobbleJob: Job? = null
    private var startedScrobbleFor: String? = null
    private var submittedScrobbleFor: String? = null

    private val isPlayingState = MutableStateFlow(false)
    private var appSettings = AppSettings()
    private var replayGainFactor = 1f
    private var userVolume = 1f
    private var applyingVolume = false

    private val playerListener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                scheduleSaveQueue()
                applyReplayGain(mediaItem?.mediaId)
            }

            override fun onVolumeChanged(volume: Float) {
                if (!applyingVolume && !ducked && replayGainFactor > 0f) {
                    userVolume = (volume / replayGainFactor).coerceIn(0f, 1f)
                }
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                scheduleSaveQueue()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) scheduleSaveQueue()
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Timber.w(error, "Playback error")
            }
        }

    override fun onCreate() {
        super.onCreate()
        playerA = buildPlayer()
        player = playerA

        mediaSession = MediaLibrarySession.Builder(this, player, SessionCallback())
            .setBitmapLoader(bitmapLoader)
            .build()
        setupCast()
        player.addListener(playerListener)
        startCrossfadeWatcher()



        scope.launch {
            settingsRepository.settings.collect {
                appSettings = it
                crossfadeSeconds = it.crossfadeSeconds
            }
        }
        scope.launch {
            downloadRepository.observeStates().collect { states ->
                states.forEach { (songId, status) ->
                    if (status.state == DownloadState.DOWNLOADED) {
                        downloadRepository.localFile(songId)?.let { downloadedFiles[songId] = it.absolutePath }
                    }
                }
            }
        }
        startScrobbleWatcher()
        scope.launch { restoreQueueIfEmpty() }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        saveQueueJob?.cancel()
        scrobbleJob?.cancel()
        crossfadeJob?.cancel()
        abandonAudioFocus()
        scope.cancel()
        castSessionListener?.let { listener ->
            castContext?.sessionManager?.removeSessionManagerListener(listener, CastSession::class.java)
        }
        castSessionListener = null
        castPlayer?.release()
        castPlayer = null
        mediaSession?.run { release() }
        buildSet {
            add(playerA)
            standby?.let { add(it) }
        }.forEach { it.release() }
        mediaSession = null
        super.onDestroy()
    }

    private fun setupCast() {
        castContext = runCatching { CastContext.getSharedInstance(this) }.getOrNull() ?: return
        val listener = object : SessionManagerListener<CastSession> {
            override fun onSessionStarted(session: CastSession, sessionId: String) = startCasting()
            override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = startCasting()
            override fun onSessionEnded(session: CastSession, error: Int) = stopCasting()
            override fun onSessionStarting(session: CastSession) = Unit
            override fun onSessionStartFailed(session: CastSession, error: Int) = Unit
            override fun onSessionEnding(session: CastSession) = Unit
            override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
            override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit
            override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
        }
        castSessionListener = listener
        castContext?.sessionManager?.addSessionManagerListener(listener, CastSession::class.java)
    }

    private fun startCasting() {
        val context = castContext ?: return
        if (castPlayer != null) return
        crossfadeJob?.cancel()
        scope.launch {
            runCatching {
                val castItems = buildCastItems()
                if (castItems.isEmpty()) return@launch
                val cp = CastPlayer(context)
                cp.setMediaItems(castItems, player.currentMediaItemIndex, player.currentPosition)
                cp.prepare()
                cp.playWhenReady = player.playWhenReady
                castPlayer = cp
                mediaSession?.setPlayer(cp)
                player.pause()
                isPlayingState.value = false
            }.onFailure { Timber.w(it, "Cast start failed") }
        }
    }

    private suspend fun buildCastItems(): List<MediaItem> {
        val settings = runCatching { settingsRepository.settings.first() }.getOrNull() ?: return emptyList()
        return (0 until player.mediaItemCount).map { index ->
            val item = player.getMediaItemAt(index)
            val id = item.mediaId
            if (id.isNullOrBlank()) {
                item
            } else {
                val song = runCatching { musicRepository.cachedSong(id) }.getOrNull()
                val artwork = song?.coverArtId?.let { api.authenticatedCoverArtUrl(it, 512) }
                item.buildUpon()
                    .setUri(api.authenticatedStreamUrl(id, settings.streamQuality.maxBitRate, settings.streamQuality.format))
                    .setMediaMetadata(
                        item.mediaMetadata.buildUpon()
                            .setArtworkUri(artwork?.let(Uri::parse))
                            .build(),
                    )
                    .build()
            }
        }
    }

    private fun stopCasting() {
        val cp = castPlayer ?: return
        castPlayer = null
        val index = cp.currentMediaItemIndex
        val position = cp.currentPosition
        val playing = cp.playWhenReady
        mediaSession?.setPlayer(player)
        runCatching { player.seekTo(index, position) }
        player.playWhenReady = playing
        isPlayingState.value = playing
        cp.release()
    }

    @OptIn(UnstableApi::class)
    private fun buildPlayer(): ExoPlayer = ExoPlayer.Builder(this)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory()))
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(30_000, 120_000, 3_000, 8_000)
                .setBackBuffer(30_000, true)
                .build(),
        )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            false,
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    private fun requestAudioFocusIfNeeded() {
        if (focusHeld) return
        val attributes = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        focusHeld = false
                        pausedForFocusLoss = false
                        resumeOnFocusGain = false
                        player.pause()
                        standby?.pause()
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        pausedForFocusLoss = true
                        resumeOnFocusGain = player.playWhenReady
                        player.pause()
                        standby?.pause()
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        ducked = true
                        player.volume = 0.2f
                        standby?.volume = 0.2f
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        ducked = false
                        pausedForFocusLoss = false
                        applyVolume()
                        standby?.volume = 1f
                        if (resumeOnFocusGain) player.play()
                        resumeOnFocusGain = false
                    }
                }
            }
            .build()
        audioFocusRequest = request
        focusHeld = getSystemService(AudioManager::class.java).requestAudioFocus(request) ==
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        audioFocusRequest = null
        focusHeld = false
    }

    private fun startCrossfadeWatcher() {
        scope.launch {
            isPlayingState
                .collectLatest { playing ->
                    if (!playing) return@collectLatest
                    while (isActive) {
                        maybeCrossfade()
                        delay(500)
                    }
                }
        }
    }

    private fun maybeCrossfade() {
        if (crossfadeSeconds <= 0 || castPlayer != null || crossfadeJob?.isActive == true) return
        if (!player.isPlaying || !player.hasNextMediaItem()) return
        val duration = player.duration
        if (duration <= 0) return
        val remaining = duration - player.currentPosition
        val fadeMs = crossfadeSeconds * 1000L
        if (remaining in 1..fadeMs) startCrossfade(remaining)
    }

    private fun startCrossfade(remainingMs: Long) {
        crossfadeJob = scope.launch {
            val old = player
            val next = standby ?: buildPlayer().also { standby = it }
            val nextIndex = old.currentMediaItemIndex + 1
            if (nextIndex !in 0 until old.mediaItemCount) return@launch
            val items = (0 until old.mediaItemCount).map { old.getMediaItemAt(it) }
            Timber.d("Crossfade start in %d ms", remainingMs)
            old.pauseAtEndOfMediaItems = true
            var swapped = false
            try {
                next.volume = 0f
                next.setMediaItems(items, nextIndex, 0)
                next.prepare()
                next.play()
                val steps = 20
                val stepMs = (remainingMs / steps).coerceAtLeast(20)
                for (step in 1..steps) {
                    if (castPlayer != null) return@launch
                    old.volume = (1f - step.toFloat() / steps).coerceIn(0f, 1f)
                    next.volume = (step.toFloat() / steps).coerceIn(0f, 1f)
                    delay(stepMs)
                }
                if (castPlayer != null) return@launch
                old.pause()
                old.clearMediaItems()
                old.removeListener(playerListener)
                old.volume = 1f
                old.pauseAtEndOfMediaItems = false
                next.addListener(playerListener)
                player = next
                standby = old
                mediaSession?.setPlayer(next)
                isPlayingState.value = next.isPlaying
                swapped = true
                applyReplayGain(next.currentMediaItem?.mediaId)
                Timber.d("Crossfade complete")
            } finally {
                if (!swapped) {
                    runCatching {
                        next.pause()
                        next.clearMediaItems()
                    }
                    next.volume = 1f
                    old.pauseAtEndOfMediaItems = false
                    old.volume = (userVolume * replayGainFactor).coerceIn(0f, 1f)
                }
            }
        }
    }

    private fun dataSourceFactory(): CacheDataSource.Factory {
        val http = OkHttpDataSource.Factory(okHttpClient)
        val upstream = DefaultDataSource.Factory(this, http)
        return CacheDataSource.Factory()
            .setCache(streamCache.get())
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private suspend fun restoreQueueIfEmpty() {
        if (player.mediaItemCount > 0) return
        runCatching { musicRepository.playQueue() }.getOrNull()?.let { queue ->
            if (queue.songs.isEmpty()) return
            musicRepository.cacheSongsLocally(queue.songs)
            val settings = runCatching { settingsRepository.settings.first() }.getOrNull() ?: return
            val items = queue.songs.map { song ->
                song.toMediaItem(
                    streamUrl = musicRepository.streamUrl(song.id, settings.streamQuality),
                    artworkUrl = musicRepository.coverArtUrl(song.coverArtId, 512),
                )
            }
            if (player.mediaItemCount > 0) return
            val index = queue.songs.indexOfFirst { it.id == queue.currentId }.coerceAtLeast(0)
            player.setMediaItems(items, index, queue.positionMs)
            player.prepare()
        }
    }

    private fun applyReplayGain(mediaId: String?) {
        scope.launch {
            replayGainFactor = if (appSettings.replayGainEnabled) {
                val gain = mediaId?.let { musicRepository.cachedSong(it) }?.replayGain
                val gainDb = gain?.trackGain ?: gain?.albumGain
                if (gainDb != null) Math.pow(10.0, gainDb / 20.0).toFloat().coerceIn(0f, 1f) else 1f
            } else {
                1f
            }
            applyVolume()
        }
    }

    private fun applyVolume() {
        applyingVolume = true
        player.volume = (userVolume * replayGainFactor).coerceIn(0f, 1f)
        applyingVolume = false
    }

    private fun scheduleSaveQueue() {
        saveQueueJob?.cancel()
        saveQueueJob = scope.launch {
            delay(SAVE_QUEUE_DEBOUNCE_MS)
            val ids = (0 until player.mediaItemCount).mapNotNull { index ->
                player.getMediaItemAt(index).mediaId
            }
            if (ids.isEmpty()) return@launch
            runCatching {
                musicRepository.savePlayQueue(ids, player.currentMediaItem?.mediaId, player.currentPosition)
            }.onFailure { Timber.i(it, "savePlayQueue failed") }
        }
    }

    private fun startScrobbleWatcher() {
        scrobbleJob?.cancel()
        scrobbleJob = scope.launch {
            isPlayingState
                .collectLatest { playing ->
                    if (!playing) return@collectLatest
                    while (isActive) {
                val item = player.currentMediaItem
                val id = item?.mediaId
                if (id != null && player.isPlaying) {
                    if (startedScrobbleFor != id) {
                        startedScrobbleFor = id
                        submittedScrobbleFor = null
                        if (appSettings.scrobbleEnabled) {
                            runCatching { musicRepository.scrobble(id, System.currentTimeMillis(), false) }
                        }
                        musicRepository.recordRecentPlay(id)
                    }
                    val duration = player.duration.takeIf { it > 0 }
                    val threshold = duration?.let { min(it / 2, 240_000L) } ?: 240_000L
                    if (submittedScrobbleFor != id && player.currentPosition >= threshold) {
                        submittedScrobbleFor = id
                        if (appSettings.scrobbleEnabled) {
                            runCatching { musicRepository.scrobble(id, System.currentTimeMillis(), true) }
                        }
                    }
                }
                        delay(1_000)
                    }
                }
        }
    }

    private inner class SessionCallback : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val allowed = controller.packageName == packageName ||
                controller.isTrusted ||
                controller.packageName in CAR_CONTROLLERS
            return if (allowed) {
                MediaSession.ConnectionResult.AcceptedResultBuilder(session).build()
            } else {
                Timber.w("Rejecting media controller %s", controller.packageName)
                MediaSession.ConnectionResult.reject()
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item -> resolve(item) }.toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(rootItem(), params))

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> =
            Futures.immediateFuture(LibraryResult.ofVoid(params))

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            scope.launch {
                val result = runCatching {
                    val settings = settingsRepository.settings.first()
                    musicRepository.search(query).songs.map { song ->
                        song.toMediaItem(
                            streamUrl = musicRepository.streamUrl(song.id, settings.streamQuality),
                            artworkUrl = musicRepository.coverArtUrl(song.coverArtId, 320),
                        )
                    }
                }.fold(
                    onSuccess = { LibraryResult.ofItemList(ImmutableList.copyOf(it), params) },
                    onFailure = { LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_UNKNOWN) },
                )
                future.set(result)
            }
            return future
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            scope.launch {
                val result = runCatching { childrenOf(parentId, page, pageSize) }
                    .fold(
                        onSuccess = { LibraryResult.ofItemList(ImmutableList.copyOf(it), params) },
                        onFailure = {
                            Timber.w(it, "Car browse failed for %s", parentId)
                            LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_UNKNOWN)
                        },
                    )
                future.set(result)
            }
            return future
        }
    }

    private suspend fun childrenOf(parentId: String, page: Int, pageSize: Int): List<MediaItem> {
        val settings = settingsRepository.settings.first()
        fun songItem(song: Song) = song.toMediaItem(
            streamUrl = musicRepository.streamUrl(song.id, settings.streamQuality),
            artworkUrl = musicRepository.coverArtUrl(song.coverArtId, 320),
        )
        val all = when {
            parentId == ROOT_ID -> listOf(
                browseItem("albums", "Альбомы"),
                browseItem("artists", "Исполнители"),
                browseItem("playlists", "Плейлисты"),
                browseItem("favorites", "Избранное"),
            )
            parentId == "albums" -> musicRepository.albums(AlbumListType.Alphabetical, size = 100).map(::albumItem)
            parentId == "artists" -> musicRepository.artists().map(::artistItem)
            parentId == "playlists" -> musicRepository.playlists().map(::playlistItem)
            parentId == "favorites" -> musicRepository.starred().let { starred ->
                starred.songs.map(::songItem) + starred.albums.map(::albumItem) + starred.artists.map(::artistItem)
            }
            parentId.startsWith("album:") ->
                musicRepository.album(parentId.removePrefix("album:"))?.songs.orEmpty().map(::songItem)
            parentId.startsWith("artist:") ->
                musicRepository.artist(parentId.removePrefix("artist:"))?.albums.orEmpty().map(::albumItem)
            parentId.startsWith("playlist:") ->
                musicRepository.playlist(parentId.removePrefix("playlist:"))?.songs.orEmpty().map(::songItem)
            else -> emptyList()
        }
        return if (pageSize > 0) all.drop(page * pageSize).take(pageSize) else all
    }

    private fun rootItem(): MediaItem = browseItem(ROOT_ID, "Moss")

    private fun browseItem(id: String, title: String, subtitle: String? = null, artwork: String? = null): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(subtitle)
                    .setArtworkUri(artwork?.let(Uri::parse))
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build(),
            )
            .build()

    private fun albumItem(album: dev.tyrknay.moss.core.model.Album): MediaItem =
        browseItem("album:${album.id}", album.name, album.artist, musicRepository.coverArtUrl(album.coverArtId, 320))

    private fun artistItem(artist: dev.tyrknay.moss.core.model.Artist): MediaItem =
        browseItem("artist:${artist.id}", artist.name, null, musicRepository.coverArtUrl(artist.coverArtId, 320))

    private fun playlistItem(playlist: dev.tyrknay.moss.core.model.Playlist): MediaItem =
        browseItem("playlist:${playlist.id}", playlist.name, playlist.owner, musicRepository.coverArtUrl(playlist.coverArtId, 320))

    private fun resolve(item: MediaItem): MediaItem {
        val id = item.mediaId
        downloadedFiles[id]?.let { path ->
            return item.buildUpon().setUri(Uri.fromFile(java.io.File(path))).build()
        }
        return item
    }

    private companion object {
        const val SAVE_QUEUE_DEBOUNCE_MS = 5_000L
        const val ROOT_ID = "root"
        val CAR_CONTROLLERS = setOf(
            "com.google.android.projection.gearhead",
            "com.google.android.gms",
            "com.google.android.googlequicksearchbox",
            "com.android.bluetooth",
            "com.android.systemui",
        )
    }
}
