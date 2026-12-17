package dev.tyrknay.moss.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.ui.component.CoverArt
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.component.SectionHeader
import dev.tyrknay.moss.core.ui.util.toSizeLabel

@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DownloadsContent(
        state = state,
        coverUrl = viewModel::coverUrl,
        onBack = onBack,
        onCancel = viewModel::cancel,
        onRetry = viewModel::retry,
        onRemove = viewModel::remove,
        onRemoveAll = viewModel::removeAll,
        onPlay = viewModel::play,
    )
}

@Composable
fun DownloadsContent(
    state: DownloadsUiState,
    coverUrl: (String?, Int) -> String?,
    onBack: () -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (DownloadRow) -> Unit,
    onRemove: (String) -> Unit,
    onRemoveAll: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    val downloadedSongs = remember(state.completed) { state.completed.map { it.song } }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(
                text = stringResource(R.string.downloads_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            if (state.active.isNotEmpty() || state.completed.isNotEmpty()) {
                TextButton(onClick = { confirmClear = true }) {
                    Text(stringResource(R.string.downloads_clear_all))
                }
            }
        }

        if (state.active.isEmpty() && state.completed.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.DownloadDone,
                title = stringResource(R.string.downloads_empty),
                message = stringResource(R.string.downloads_empty_message),
            )
            return@Column
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text(
                        text = state.completed.size.toString(),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(R.string.downloads_completed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column {
                    Text(text = state.totalBytes.toSizeLabel(), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = stringResource(R.string.downloads_storage),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.active.isNotEmpty()) {
                    Column {
                        Text(text = state.active.size.toString(), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.downloads_active),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (state.active.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.downloads_active)) }
                itemsIndexed(state.active, key = { _, row -> row.song.id }) { _, row ->
                    DownloadRowItem(
                        row = row,
                        coverUrl = coverUrl(row.song.coverArtId, 128),
                        onClick = {},
                        trailing = {
                            when (row.status.state) {
                                DownloadState.FAILED -> IconButton(onClick = { onRetry(row) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.downloads_retry))
                                }
                                else -> IconButton(onClick = { onCancel(row.song.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.downloads_cancel))
                                }
                            }
                        },
                    )
                }
            }
            if (state.completed.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.downloads_completed)) }
                itemsIndexed(state.completed, key = { _, row -> row.song.id }) { index, row ->
                    DownloadRowItem(
                        row = row,
                        coverUrl = coverUrl(row.song.coverArtId, 128),
                        onClick = { onPlay(downloadedSongs, index) },
                        trailing = {
                            IconButton(onClick = { onRemove(row.song.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.downloads_delete))
                            }
                        },
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.downloads_clear_all)) },
            text = { Text(stringResource(R.string.downloads_clear_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onRemoveAll()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun DownloadRowItem(
    row: DownloadRow,
    coverUrl: String?,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(url = coverUrl, contentDescription = null, modifier = Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clickable(onClick = onClick)) {
            Text(
                text = row.song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row.song.displayArtist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            when (row.status.state) {
                DownloadState.DOWNLOADING -> {
                    LinearProgressIndicator(
                        progress = { row.status.progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                    Text(
                        text = "${(row.status.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DownloadState.FAILED -> Text(
                    text = row.status.error ?: stringResource(R.string.downloads_failed),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                else -> Text(
                    text = when (row.status.state) {
                        DownloadState.QUEUED -> stringResource(R.string.downloads_queued)
                        DownloadState.DOWNLOADED -> row.status.bytesDownloaded.toSizeLabel()
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}
