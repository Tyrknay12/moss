package dev.tyrknay.moss.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.DownloadStatus
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.SongActions
import dev.tyrknay.moss.core.ui.component.CoverArt
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.component.genericErrorMessage
import dev.tyrknay.moss.core.ui.component.SongRow
import dev.tyrknay.moss.core.ui.util.toDurationLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaylistDetailUiState(
    val loading: Boolean = true,
    val playlist: Playlist? = null,
    val songs: List<Song> = emptyList(),
    val error: String? = null,
    val downloadStates: Map<String, DownloadStatus> = emptyMap(),
)

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val musicRepository: MusicRepository,
    private val downloadRepository: DownloadRepository,
    private val songActions: SongActions,
) : ViewModel() {

    private val playlistId: String = savedStateHandle.get<String>("playlistId").orEmpty()

    private val _state = MutableStateFlow(PlaylistDetailUiState())
    val state: StateFlow<PlaylistDetailUiState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            downloadRepository.observeStates().collect { states ->
                _state.update { it.copy(downloadStates = states) }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { musicRepository.playlist(playlistId) }.fold(
                onSuccess = { result ->
                    _state.update {
                        it.copy(loading = false, playlist = result?.playlist, songs = result?.songs.orEmpty())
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

    fun downloadPlaylist() {
        viewModelScope.launch { downloadRepository.enqueuePlaylist(playlistId) }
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
                _state.update { s -> s.copy(songs = s.songs.map { if (it.id == updated.id) updated else it }) }
            }
        }
    }

    fun download(song: Song) {
        viewModelScope.launch { songActions.download(song) }
    }

    fun removeDownload(songId: String) {
        viewModelScope.launch { downloadRepository.remove(songId) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            runCatching { musicRepository.deletePlaylist(playlistId) }
                .onSuccess { onDeleted() }
                .onFailure { error -> _state.update { it.copy(error = error.message) } }
        }
    }

    fun coverUrl(coverArtId: String?, size: Int = 512): String? =
        musicRepository.coverArtUrl(coverArtId, size)
}

@Composable
fun PlaylistDetailScreen(
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedSong by remember { mutableStateOf<Song?>(null) }
    var deleteDialog by remember { mutableStateOf(false) }

    when {
        state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        state.playlist == null -> EmptyState(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            title = stringResource(R.string.home_error),
            message = genericErrorMessage(),
            action = { TextButton(onClick = viewModel::load) { Text(stringResource(R.string.action_retry)) } },
            modifier = Modifier.fillMaxSize(),
        )
        else -> {
            val playlist = state.playlist ?: return
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { deleteDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.playlist_delete))
                        }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CoverArt(
                            url = viewModel.coverUrl(playlist.coverArtId, 640),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .aspectRatio(1f),
                            shape = RoundedCornerShape(20.dp),
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    )
                    Text(
                        text = listOfNotNull(
                            playlist.owner,
                            pluralStringResource(R.plurals.count_songs, playlist.songCount, playlist.songCount),
                            playlist.durationMs.toDurationLabel(),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
                item {
                    val allDownloaded = state.songs.isNotEmpty() &&
                        state.songs.all { state.downloadStates[it.id]?.state == DownloadState.DOWNLOADED }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledIconButton(
                            onClick = viewModel::playAll,
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.playlist_play), modifier = Modifier.size(32.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = viewModel::downloadPlaylist) {
                            Icon(
                                imageVector = if (allDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.playlist_download),
                            )
                        }
                    }
                }
                itemsIndexed(state.songs, contentType = { _, _ -> "song" }) { index, song ->
                    SongRow(
                        song = song,
                        coverUrl = viewModel.coverUrl(song.coverArtId, 128),
                        onClick = { viewModel.play(index) },
                        onLongClick = { selectedSong = song },
                    )
                }
            }
        }
    }

    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            title = { Text(stringResource(R.string.playlist_delete)) },
            text = { Text(stringResource(R.string.playlist_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteDialog = false
                        viewModel.delete(onDeleted = onBack)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    SongActionsSheet(
        song = selectedSong,
        coverUrl = selectedSong?.let { viewModel.coverUrl(it.coverArtId, 256) },
        isDownloaded = selectedSong?.let { state.downloadStates[it.id]?.state == DownloadState.DOWNLOADED } == true,
        onDismiss = { selectedSong = null },
        onPlayNext = viewModel::playNext,
        onAddToQueue = viewModel::addToQueue,
        onToggleLike = viewModel::toggleLike,
        onDownload = viewModel::download,
        onPlaySimilar = viewModel::playSimilar,
        onGoToAlbum = onAlbumClick,
        onGoToArtist = onArtistClick,
    )
}
