package dev.tyrknay.moss.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.repository.HomeFeed
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.SongActions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Content(val feed: HomeFeed) : HomeUiState
    data class Error(val message: String?) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val songActions: SongActions,
) : ViewModel() {

    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = HomeUiState.Loading
            _state.value = runCatching { musicRepository.homeFeed() }.fold(
                onSuccess = { HomeUiState.Content(it) },
                onFailure = { HomeUiState.Error(it.message) },
            )
        }
    }

    fun play(songs: List<Song>, index: Int) {
        viewModelScope.launch { songActions.play(songs, index) }
    }

    fun shuffle(songs: List<Song>) {
        if (songs.isEmpty()) return
        viewModelScope.launch { songActions.play(songs.shuffled(), 0) }
    }

    fun playGenre(genre: String) {
        viewModelScope.launch {
            val songs = runCatching { musicRepository.randomSongs(size = 50, genre = genre) }.getOrDefault(emptyList())
            songActions.play(songs, 0)
        }
    }

    fun coverUrl(coverArtId: String?, size: Int = 512): String? =
        musicRepository.coverArtUrl(coverArtId, size)

    fun onAlbumShown(album: Album) = Unit
}
