package dev.tyrknay.moss.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.ui.component.CoverArt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionsSheet(
    song: Song?,
    coverUrl: String?,
    isDownloaded: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onDownload: (Song) -> Unit,
    onPlaySimilar: ((Song) -> Unit)? = null,
    onGoToAlbum: ((String) -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
) {
    if (song == null) return
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(url = coverUrl, contentDescription = null, modifier = Modifier.size(52.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.displayArtist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider()
            SheetAction(Icons.Rounded.QueuePlayNext, stringResource(R.string.song_menu_play_next)) {
                onPlayNext(song); onDismiss()
            }
            SheetAction(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.song_menu_add_queue)) {
                onAddToQueue(song); onDismiss()
            }
            if (onPlaySimilar != null) {
                SheetAction(Icons.Rounded.AutoAwesome, stringResource(R.string.song_menu_play_similar)) {
                    onPlaySimilar(song); onDismiss()
                }
            }
            SheetAction(
                icon = if (song.starred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = stringResource(if (song.starred) R.string.song_menu_unlike else R.string.song_menu_like),
            ) {
                onToggleLike(song); onDismiss()
            }
            SheetAction(
                icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                label = stringResource(if (isDownloaded) R.string.song_menu_remove_download else R.string.song_menu_download),
            ) {
                onDownload(song); onDismiss()
            }
            val albumId = song.albumId
            if (onGoToAlbum != null && albumId != null) {
                SheetAction(Icons.Rounded.Album, stringResource(R.string.song_menu_go_album)) {
                    onGoToAlbum(albumId); onDismiss()
                }
            }
            val artistId = song.artistId
            if (onGoToArtist != null && artistId != null) {
                SheetAction(Icons.Rounded.Person, stringResource(R.string.song_menu_go_artist)) {
                    onGoToArtist(artistId); onDismiss()
                }
            }
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}
