package dev.tyrknay.moss.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.AlbumListType
import dev.tyrknay.moss.core.model.Artist
import dev.tyrknay.moss.core.model.DownloadStatus
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.model.Starred
import dev.tyrknay.moss.core.playback.SongActions
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val playlists: List<Playlist> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val starred: Starred = Starred(emptyList(), emptyList(), emptyList()),
    val downloaded: List<Song> = emptyList(),
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val downloadRepository: DownloadRepository,
    private val songActions: SongActions,
) : ViewModel() {

    val albumsPager = musicRepository.albumPager(AlbumListType.Alphabetical)
    val songsPager = musicRepository.songsPager()

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadStatus>> = _downloadStates.asStateFlow()

    init {
        viewModelScope.launch {
            downloadRepository.observeDownloadedSongs().collect { songs ->
                _state.update { it.copy(downloaded = songs) }
            }
        }
        viewModelScope.launch {
            downloadRepository.observeStates().collect { states ->
                _downloadStates.value = states
            }
        }
        load()
    }

    private var lastLoadedAt = 0L

    fun load(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastLoadedAt < RELOAD_THROTTLE_MS) return
        lastLoadedAt = now
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                coroutineScope {
                    val playlists = async { musicRepository.playlists() }
                    val artists = async { musicRepository.artists() }
                    val starred = async { musicRepository.starred() }
                    Triple(playlists.await(), artists.await(), starred.await())
                }
            }.fold(
                onSuccess = { (playlists, artists, starred) ->
                    _state.update {
                        it.copy(loading = false, playlists = playlists, artists = artists, starred = starred)
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(loading = false, error = error.message) }
                },
            )
        }
    }

    fun play(songs: List<Song>, index: Int = 0) {
        if (songs.isEmpty()) return
        viewModelScope.launch { songActions.play(songs, index) }
    }

    fun playNext(song: Song) {
        viewModelScope.launch { songActions.playNext(song) }
    }

    fun playSimilar(song: Song) {
        viewModelScope.launch { songActions.playSimilar(song) }
    }

    fun addToQueue(song: Song) {
        viewModelScope.launch { songActions.addToQueue(song) }
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch { runCatching { songActions.toggleLike(song) } }
    }

    fun download(song: Song) {
        viewModelScope.launch { songActions.download(song) }
    }

    fun removeDownload(songId: String) {
        viewModelScope.launch { downloadRepository.remove(songId) }
    }

    fun coverUrl(coverArtId: String?, size: Int = 512): String? =
        musicRepository.coverArtUrl(coverArtId, size)

    private companion object {
        const val RELOAD_THROTTLE_MS = 30_000L
    }
}
