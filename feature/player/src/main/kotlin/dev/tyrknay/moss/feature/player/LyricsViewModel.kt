package dev.tyrknay.moss.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.repository.LyricsRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.Lyrics
import dev.tyrknay.moss.core.model.LyricsSync
import dev.tyrknay.moss.core.playback.PlaybackConnection
import dev.tyrknay.moss.core.playback.PlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LyricsUiState(
    val loading: Boolean = true,
    val lyrics: Lyrics? = null,
    val failed: Boolean = false,
)

@HiltViewModel
class LyricsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playback: PlaybackConnection,
    private val lyricsRepository: LyricsRepository,
    private val musicRepository: MusicRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val currentSongId = MutableStateFlow(savedStateHandle.get<String>("songId").orEmpty())
    val songId: String get() = currentSongId.value

    val positionMs: StateFlow<Long> = playback.positionMs

    val playbackState: StateFlow<PlaybackState> = playback.state

    val trackTitle: StateFlow<String> = playback.state
        .map { it.current?.title.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val trackArtist: StateFlow<String?> = playback.state
        .map { it.current?.artist }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val trackArtwork: StateFlow<String?> = playback.state
        .map { it.current?.artworkUri }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _uiState = MutableStateFlow(LyricsUiState())
    val uiState: StateFlow<LyricsUiState> = _uiState

    val userOffsetMs: StateFlow<Long> = settingsRepository.settings
        .map { it.lyricsOffsetMs }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val activeIndex: StateFlow<Int> = combine(positionMs, uiState, userOffsetMs) { position, state, offset ->
        val lyrics = state.lyrics ?: return@combine -1
        if (!lyrics.synced) return@combine -1
        LyricsSync.activeLineIndex(lyrics.lines, position, offset)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), -1)

    init {
        load()
        // Keep the lyrics in sync when the track changes (next, auto-advance, notification).
        viewModelScope.launch {
            playback.state
                .map { it.current?.id }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { id ->
                    if (id != currentSongId.value) {
                        currentSongId.value = id
                        load()
                    }
                }
        }
    }

    fun load(force: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = LyricsUiState(loading = true)
            val song = musicRepository.cachedSong(currentSongId.value)
            val current = playback.state.value.current
            val result = runCatching {
                lyricsRepository.lyricsFor(
                    songId = currentSongId.value,
                    artist = song?.artist ?: current?.artist,
                    title = song?.title ?: current?.title.orEmpty(),
                    forceRefresh = force,
                )
            }
            _uiState.value = LyricsUiState(
                loading = false,
                lyrics = result.getOrNull(),
                failed = result.isFailure,
            )
        }
    }

    fun togglePlayPause() = playback.togglePlayPause()

    fun seekToLine(index: Int) {
        val lines = _uiState.value.lyrics?.lines ?: return
        lines.getOrNull(index)?.let { playback.seekTo(it.startMs) }
    }

    fun resetOffset() {
        viewModelScope.launch { settingsRepository.setLyricsOffset(0L) }
    }
}
