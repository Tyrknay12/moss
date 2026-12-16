package dev.tyrknay.moss.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.DownloadStatus
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.SongActions
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DownloadRow(val song: Song, val status: DownloadStatus)

data class DownloadsUiState(
    val active: List<DownloadRow> = emptyList(),
    val completed: List<DownloadRow> = emptyList(),
    val totalBytes: Long = 0L,
)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
    private val musicRepository: MusicRepository,
    private val songActions: SongActions,
) : ViewModel() {

    val state: StateFlow<DownloadsUiState> = combine(
        downloadRepository.observeStates(),
        downloadRepository.observeSongsWithDownloads(),
        downloadRepository.observeTotalBytes(),
    ) { states, songs, totalBytes ->
        val rows = songs.mapNotNull { song -> states[song.id]?.let { DownloadRow(song, it) } }
        DownloadsUiState(
            active = rows.filter {
                it.status.state == DownloadState.QUEUED ||
                    it.status.state == DownloadState.DOWNLOADING ||
                    it.status.state == DownloadState.FAILED
            },
            completed = rows.filter { it.status.state == DownloadState.DOWNLOADED },
            totalBytes = totalBytes,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun cancel(songId: String) {
        viewModelScope.launch { downloadRepository.cancel(songId) }
    }

    fun retry(row: DownloadRow) {
        viewModelScope.launch { songActions.download(row.song) }
    }

    fun remove(songId: String) {
        viewModelScope.launch { downloadRepository.remove(songId) }
    }

    fun removeAll() {
        viewModelScope.launch { downloadRepository.removeAll() }
    }

    fun play(songs: List<Song>, index: Int) {
        viewModelScope.launch { songActions.play(songs, index) }
    }

    fun coverUrl(coverArtId: String?, size: Int = 128): String? =
        musicRepository.coverArtUrl(coverArtId, size)
}
