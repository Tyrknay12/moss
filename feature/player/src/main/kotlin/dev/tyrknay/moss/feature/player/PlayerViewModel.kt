package dev.tyrknay.moss.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.OfflineState
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.OfflineStateRepository
import dev.tyrknay.moss.core.playback.PlaybackConnection
import dev.tyrknay.moss.core.playback.PlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playback: PlaybackConnection,
    private val musicRepository: MusicRepository,
    private val downloadRepository: DownloadRepository,
    private val offlineStateRepository: OfflineStateRepository,
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = playback.state
    val positionMs: StateFlow<Long> = playback.positionMs

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState?>(null)
    val downloadState: StateFlow<DownloadState?> = _downloadState.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _offlineState = MutableStateFlow(OfflineState.NOT_AVAILABLE)
    val offlineState: StateFlow<OfflineState> = _offlineState.asStateFlow()

    init {
        viewModelScope.launch {
            playback.state.map { it.current?.id }.distinctUntilChanged().collectLatest { id ->
                if (id == null) {
                    _currentSong.value = null
                    _downloadState.value = null
                    return@collectLatest
                }
                _currentSong.value = musicRepository.cachedSong(id)
                    ?: runCatching { musicRepository.song(id) }.getOrNull()
                _offlineState.value = offlineStateRepository.stateFor(id)
                downloadRepository.observeState(id)
                    .map { it?.state }
                    .distinctUntilChanged()
                    .collect { _downloadState.value = it }
            }
        }
    }

    fun togglePlayPause() = playback.togglePlayPause()

    fun stopPlayback() = playback.stopPlayback()

    fun seekTo(positionMs: Long) = playback.seekTo(positionMs)

    fun seekBy(deltaMs: Long) =
        playback.seekTo((playback.positionMs.value + deltaMs).coerceAtLeast(0))

    fun next() = playback.seekToNext()

    fun previous() = playback.seekToPrevious()

    fun toggleShuffle() = playback.setShuffle(!playback.state.value.shuffle)

    fun cycleRepeat() = playback.cycleRepeat()

    fun toggleLike() {
        val song = _currentSong.value ?: return
        viewModelScope.launch {
            runCatching { musicRepository.toggleStar(song) }
                .onSuccess { _currentSong.value = it }
        }
    }

    fun toggleDownload() {
        val song = _currentSong.value ?: return
        viewModelScope.launch {
            val state = _downloadState.value
            if (state == DownloadState.DOWNLOADED || state == DownloadState.QUEUED || state == DownloadState.DOWNLOADING) {
                downloadRepository.remove(song.id)
            } else {
                downloadRepository.enqueueSong(song, albumId = song.albumId)
            }
        }
    }

    fun setSleepTimer(minutes: Int) = playback.setSleepTimer(minutes)

    fun loadPlaylists() {
        viewModelScope.launch {
            _playlists.value = runCatching { musicRepository.playlists() }.getOrDefault(emptyList())
        }
    }

    fun addToPlaylist(playlistId: String) {
        val song = _currentSong.value ?: return
        viewModelScope.launch {
            runCatching { musicRepository.updatePlaylist(playlistId, addSongIds = listOf(song.id)) }
        }
    }

    fun createPlaylistWithCurrentSong(name: String) {
        val song = _currentSong.value ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching { musicRepository.createPlaylist(name.trim(), listOf(song.id)) }
                .onSuccess { loadPlaylists() }
        }
    }

    fun playQueueItem(index: Int) = playback.playQueueItem(index)

    fun moveQueueItem(from: Int, to: Int) = playback.moveQueueItem(from, to)

    fun removeQueueItem(index: Int) = playback.removeQueueItem(index)
}
