package dev.tyrknay.moss.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.Artist
import dev.tyrknay.moss.core.model.Genre
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.SongActions
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExploreUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val genres: List<Genre> = emptyList(),
    val albums: List<Album> = emptyList(),
    val randomAlbums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val songs: List<Song> = emptyList(),
    val selectedGenre: String? = null,
)

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val songActions: SongActions,
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = runCatching {
                coroutineScope {
                    val genres = async { musicRepository.genres() }
                    val albums = async { musicRepository.newestAlbums() }
                    val songs = async { musicRepository.randomSongs(size = 50) }
                    val randomAlbums = async { musicRepository.randomAlbums() }
                    val artists = async { musicRepository.artists().shuffled().take(12) }
                    ExploreResult(genres.await(), albums.await(), songs.await(), randomAlbums.await(), artists.await())
                }
            }
            result.fold(
                onSuccess = { data ->
                    _state.update {
                        it.copy(
                            loading = false,
                            genres = data.genres,
                            albums = data.albums,
                            songs = data.songs,
                            randomAlbums = data.randomAlbums,
                            artists = data.artists,
                            error = null,
                        )
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(loading = false, error = error.message) }
                },
            )
        }
    }

    fun selectGenre(genre: String?) {
        _state.update { it.copy(selectedGenre = genre) }
        viewModelScope.launch {
            val songs = runCatching { musicRepository.randomSongs(size = 50, genre = genre) }
                .getOrDefault(emptyList())
            _state.update { it.copy(songs = songs) }
        }
    }

    fun play(index: Int) {
        val songs = _state.value.songs
        viewModelScope.launch { songActions.play(songs, index) }
    }

    fun surprise() {
        val songs = _state.value.songs
        if (songs.isEmpty()) return
        viewModelScope.launch { songActions.play(songs.shuffled(), 0) }
    }

    fun coverUrl(coverArtId: String?, size: Int = 512): String? =
        musicRepository.coverArtUrl(coverArtId, size)

    private data class ExploreResult(
        val genres: List<Genre>,
        val albums: List<Album>,
        val songs: List<Song>,
        val randomAlbums: List<Album>,
        val artists: List<Artist>,
    )
}
