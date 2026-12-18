package dev.tyrknay.moss.feature.library

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.ui.component.CoverArt
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.component.genericErrorMessage
import dev.tyrknay.moss.core.ui.component.displayTitle
import dev.tyrknay.moss.core.ui.component.SongRow
import dev.tyrknay.moss.core.ui.util.toDurationLabel

@Composable
fun AlbumDetailScreen(
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    viewModel: AlbumDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedSong by remember { mutableStateOf<Song?>(null) }

    when {
        state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        state.album == null -> Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
            }
            EmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = stringResource(R.string.home_error),
                message = genericErrorMessage(),
                action = { TextButton(onClick = viewModel::load) { Text(stringResource(R.string.action_retry)) } },
                modifier = Modifier.weight(1f),
            )
        }
        else -> {
            val album = state.album ?: return
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CoverArt(
                            url = viewModel.coverUrl(album.coverArtId, 640),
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
                        text = album.displayTitle(),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    )
                    Text(
                        text = album.artist.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = album.artistId != null) { album.artistId?.let(onArtistClick) }
                            .padding(top = 4.dp),
                    )
                    Text(
                        text = listOfNotNull(
                            album.year?.toString(),
                            pluralStringResource(R.plurals.count_songs, album.songCount, album.songCount),
                            album.durationMs.toDurationLabel(),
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
                    val downloading = state.songs.any {
                        val downloadState = state.downloadStates[it.id]?.state
                        downloadState == DownloadState.DOWNLOADING || downloadState == DownloadState.QUEUED
                    }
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
                            Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.album_play), modifier = Modifier.size(32.dp))
                        }
                        IconButton(onClick = viewModel::shuffle) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.album_shuffle))
                        }
                        Spacer(Modifier.weight(1f))
                        if (downloading) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(onClick = viewModel::downloadAlbum) {
                                Icon(
                                    imageVector = if (allDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.album_download),
                                )
                            }
                        }
                    }
                }
                itemsIndexed(state.songs, key = { _, song -> song.id }, contentType = { _, _ -> "song" }) { index, song ->
                    SongRow(
                        song = song,
                        coverUrl = viewModel.coverUrl(song.coverArtId, 128),
                        onClick = { viewModel.play(index) },
                        onLongClick = { selectedSong = song },
                        trailing = {
                            val downloadState = state.downloadStates[song.id]?.state
                            when (downloadState) {
                                DownloadState.DOWNLOADED -> Icon(
                                    Icons.Rounded.DownloadDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                DownloadState.DOWNLOADING, DownloadState.QUEUED -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                else -> Text(
                                    text = song.durationMs.toDurationLabel(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
        }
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
        onGoToArtist = onArtistClick,
    )
}
