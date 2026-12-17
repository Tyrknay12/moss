package dev.tyrknay.moss.feature.player

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.OfflineState
import dev.tyrknay.moss.core.ui.artwork.ArtworkColors
import dev.tyrknay.moss.core.ui.artwork.CoverColors
import dev.tyrknay.moss.core.ui.component.CoverArt
import dev.tyrknay.moss.core.ui.util.toDurationLabel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    onOpenLyrics: (String) -> Unit,
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.playbackState.collectAsStateWithLifecycle()
    val position by viewModel.positionMs.collectAsStateWithLifecycle()
    val song by viewModel.currentSong.collectAsStateWithLifecycle()
    val download by viewModel.downloadStatus.collectAsStateWithLifecycle()
    val offlineState by viewModel.offlineState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val current = state.current ?: return
    val context = LocalContext.current
    val coverColors by produceState<CoverColors?>(initialValue = null, current.artworkUri) {
        value = ArtworkColors.colorsFor(context, current.artworkUri)
    }
    val topColor by animateColorAsState(
        targetValue = coverColors?.primary ?: MaterialTheme.colorScheme.primaryContainer,
        animationSpec = tween(600),
        label = "playerBackground",
    )
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var dragY by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var menuOpen by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    var playlistSheet by remember { mutableStateOf(false) }
    var sliderPosition by remember(current.id) { mutableFloatStateOf(-1f) }

    val duration = state.durationMs.coerceAtLeast(1L)
    val displayPosition = if (sliderPosition >= 0f) sliderPosition.toLong() else position
    val shareText = stringResource(R.string.player_share_text, current.title, current.artist.orEmpty())
    val shareChooser = stringResource(R.string.player_share_chooser)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        topColor.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.background,
                    ),
                    endY = 1400f,
                ),
            )
            .pointerInput(Unit) {
                var totalX = 0f
                var totalY = 0f
                detectDragGestures(
                    onDragStart = {
                        totalX = 0f
                        totalY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalX += dragAmount.x
                        totalY += dragAmount.y
                        dragX = totalX
                        dragY = totalY.coerceAtLeast(0f)
                    },
                    onDragEnd = {
                        val threshold = with(density) { 96.dp.toPx() }
                        if (kotlin.math.abs(totalY) > kotlin.math.abs(totalX)) {
                            when {
                                totalY > threshold -> onBack()
                                totalY < -threshold -> queueOpen = true
                            }
                        } else {
                            when {
                                totalX < -threshold -> onOpenLyrics(current.id)
                                totalX > threshold -> queueOpen = true
                            }
                        }
                        dragX = 0f
                        scope.launch {
                            animate(dragY, 0f, animationSpec = spring()) { value, _ -> dragY = value }
                        }
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                    },
                )
            }

    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
                .padding(horizontal = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.player_collapse))
                }
                Text(
                    text = stringResource(R.string.player_now_playing).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                CastButton(Modifier.size(48.dp))
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, stringResource(R.string.player_more))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(downloadLabel(download?.state, download?.progress ?: 0f)) },
                            leadingIcon = {
                                Icon(
                                    if (download?.state == DownloadState.DOWNLOADED) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                viewModel.toggleDownload()
                                menuOpen = false
                            },
                        )
                        val artistId = song?.artistId
                        if (artistId != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_go_to_artist)) },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onArtistClick(artistId)
                                },
                            )
                        }
                        val albumId = song?.albumId
                        if (albumId != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_go_to_album)) },
                                leadingIcon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onAlbumClick(albumId)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_add_to_playlist)) },
                            leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                viewModel.loadPlaylists()
                                playlistSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_share)) },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, shareChooser))
                            },
                        )
                        HorizontalDivider()
                        Text(
                            text = stringResource(R.string.player_sleep_timer),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        listOf(0, 5, 15, 30, 45, 60).forEach { minutes ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (minutes == 0) stringResource(R.string.player_sleep_timer_off)
                                        else stringResource(R.string.player_sleep_timer_minutes, minutes),
                                    )
                                },
                                onClick = {
                                    viewModel.setSleepTimer(minutes)
                                    menuOpen = false
                                },
                            )
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 16.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                if (offset.x < size.width / 2f) {
                                    viewModel.seekBy(-10_000)
                                } else {
                                    viewModel.seekBy(10_000)
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(maxWidth, maxHeight)
                CoverArt(
                    url = current.artworkUri,
                    contentDescription = null,
                    modifier = Modifier
                        .size(side)
                        .shadow(16.dp, RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val artistId = song?.artistId
                        Text(
                            text = current.artist.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = artistId != null) {
                                artistId?.let(onArtistClick)
                            },
                        )
                        if (offlineState == OfflineState.DOWNLOADED || offlineState == OfflineState.CACHED) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = if (offlineState == OfflineState.DOWNLOADED) Icons.Rounded.DownloadDone else Icons.Rounded.CloudDone,
                                contentDescription = stringResource(
                                    if (offlineState == OfflineState.DOWNLOADED) R.string.player_downloaded else R.string.player_cached,
                                ),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                IconButton(onClick = { viewModel.toggleLike() }) {
                    Icon(
                        imageVector = if (song?.starred == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(
                            if (song?.starred == true) R.string.player_unlike else R.string.player_like,
                        ),
                        tint = if (song?.starred == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Slider(
                value = displayPosition.toFloat().coerceIn(0f, duration.toFloat()),
                onValueChange = { sliderPosition = it },
                onValueChangeFinished = {
                    if (sliderPosition >= 0f) viewModel.seekTo(sliderPosition.toLong())
                    sliderPosition = -1f
                },
                valueRange = 0f..duration.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
            Row {
                Text(
                    text = displayPosition.toDurationLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = duration.toDurationLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { viewModel.toggleShuffle() }) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        stringResource(R.string.player_shuffle),
                        tint = if (state.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { viewModel.previous() }) {
                    Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.player_previous), modifier = Modifier.size(36.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(68.dp)
                        .clickable { viewModel.togglePlayPause() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                }
                IconButton(onClick = { viewModel.next() }) {
                    Icon(Icons.Rounded.SkipNext, stringResource(R.string.player_next), modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { viewModel.cycleRepeat() }) {
                    Icon(
                        imageVector = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.player_repeat),
                        tint = if (state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                PlayerAction(
                    icon = Icons.Rounded.QueueMusic,
                    label = stringResource(R.string.player_queue),
                    onClick = { queueOpen = true },
                )
                PlayerAction(
                    icon = Icons.Rounded.Subtitles,
                    label = stringResource(R.string.player_lyrics),
                    onClick = { onOpenLyrics(current.id) },
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        if (playlistSheet) {
            AddToPlaylistSheet(
                playlists = playlists,
                onDismiss = { playlistSheet = false },
                onSelect = { playlistId ->
                    viewModel.addToPlaylist(playlistId)
                    playlistSheet = false
                    Toast.makeText(context, R.string.player_added_to_playlist, Toast.LENGTH_SHORT).show()
                },
                onCreate = { name ->
                    viewModel.createPlaylistWithCurrentSong(name)
                    playlistSheet = false
                    Toast.makeText(context, R.string.player_playlist_created, Toast.LENGTH_SHORT).show()
                },
            )
        }

        if (queueOpen) {
            QueueSheet(
                state = state,
                onDismiss = { queueOpen = false },
                onPlay = { index ->
                    viewModel.playQueueItem(index)
                    queueOpen = false
                },
                onMove = viewModel::moveQueueItem,
                onRemove = viewModel::removeQueueItem,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToPlaylistSheet(
    playlists: List<dev.tyrknay.moss.core.model.Playlist>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onCreate: (String) -> Unit,
) {
    var createDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = stringResource(R.string.player_add_to_playlist),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { createDialog = true }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.player_new_playlist), style = MaterialTheme.typography.titleMedium)
            }
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(playlists, key = { it.id }) { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(playlist.id) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = playlist.songCount.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    if (createDialog) {
        AlertDialog(
            onDismissRequest = { createDialog = false },
            title = { Text(stringResource(R.string.player_new_playlist)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.player_playlist_name)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    createDialog = false
                    onCreate(name)
                    name = ""
                }) { Text(stringResource(R.string.player_create)) }
            },
            dismissButton = {
                TextButton(onClick = { createDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun downloadLabel(state: DownloadState?, progress: Float): String = when (state) {
    DownloadState.DOWNLOADED -> stringResource(R.string.player_downloaded)
    DownloadState.QUEUED -> stringResource(R.string.player_download_queued)
    DownloadState.DOWNLOADING -> stringResource(R.string.player_download_progress, (progress * 100).roundToInt())
    else -> stringResource(R.string.player_download)
}

@Composable
private fun PlayerAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
