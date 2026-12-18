package dev.tyrknay.moss.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.SongActions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlbumDetailUiState(
    val loading: Boolean = true,
    val album: Album? = null,
    val songs: List<Song> = emptyList(),
    val error: String? = null,
    val downloadStates: Map<String, DownloadState> = emptyMap(),
)

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val musicRepository: MusicRepository,
    private val downloadRepository: DownloadRepository,
    private val songActions: SongActions,
) : ViewModel() {

    val albumId: String = savedStateHandle.get<String>("albumId").orEmpty()

    private val _state = MutableStateFlow(AlbumDetailUiState())
    val state: StateFlow<AlbumDetailUiState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            downloadRepository.observeIndicators().collect { states ->
                _state.update { it.copy(downloadStates = states) }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { musicRepository.album(albumId) }.fold(
                onSuccess = { result ->
                    _state.update {
                        it.copy(loading = false, album = result?.album, songs = result?.songs.orEmpty())
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(loading = false, error = error.message) }
                },
            )
        }
    }

    fun play(index: Int) {
        val songs = _state.value.songs
        if (songs.isEmpty()) return
        viewModelScope.launch { songActions.play(songs, index) }
    }

    fun playAll() = play(0)

    fun shuffle() {
        val songs = _state.value.songs
        if (songs.isEmpty()) return
        viewModelScope.launch { songActions.play(songs.shuffled(), 0) }
    }

    fun downloadAlbum() {
        viewModelScope.launch { downloadRepository.enqueueAlbum(albumId) }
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
        viewModelScope.launch {
            runCatching { songActions.toggleLike(song) }.onSuccess { updated ->
                _state.update { state ->
                    state.copy(songs = state.songs.map { if (it.id == updated.id) updated else it })
                }
            }
        }
    }

    fun download(song: Song) {
        viewModelScope.launch { songActions.download(song, albumId) }
    }

    fun removeDownload(songId: String) {
        viewModelScope.launch { downloadRepository.remove(songId) }
    }

    fun coverUrl(coverArtId: String?, size: Int = 512): String? =
        musicRepository.coverArtUrl(coverArtId, size)
}
