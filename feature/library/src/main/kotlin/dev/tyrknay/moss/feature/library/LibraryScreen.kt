package dev.tyrknay.moss.feature.library

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.ui.component.AlbumCard
import dev.tyrknay.moss.core.ui.component.CoverArt
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.component.ErrorState
import dev.tyrknay.moss.core.ui.component.genericErrorMessage
import dev.tyrknay.moss.core.ui.component.SongRow

@Composable
fun LibraryScreen(
    onPlaylistClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onSettings: () -> Unit,
    onManageDownloads: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedSong by remember { mutableStateOf<Song?>(null) }
    val tabs = listOf(
        R.string.library_tab_playlists,
        R.string.library_tab_songs,
        R.string.library_tab_albums,
        R.string.library_tab_artists,
        R.string.library_tab_downloaded,
    )
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose {}
    }
    val coverUrl = remember(viewModel) { viewModel::coverUrl }
    val play = remember(viewModel) { viewModel::play }
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { tabs.size })
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.library_settings))
            }
        }
        ScrollableTabRow(
            selectedTabIndex = pagerState.currentPage,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = {},
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = index == pagerState.currentPage,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = { Text(stringResource(title)) },
                )
            }
        }
        val error = state.error
        if (error != null && !state.loading) {
            ErrorState(
                message = genericErrorMessage(),
                onRetry = { viewModel.load(force = true) },
                retryLabel = stringResource(R.string.action_retry),
                modifier = Modifier.weight(1f),
            )
        } else {
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
            ) { page ->
                when (page) {
                    0 -> PlaylistsTab(
                        playlists = state.playlists,
                        likedCount = state.starred.songs.size,
                        onLikedClick = { play(state.starred.songs, 0) },
                        onPlaylistClick = onPlaylistClick,
                        coverUrl = coverUrl,
                    )
                    1 -> SongsTab(viewModel = viewModel, onLongClick = { selectedSong = it })
                    2 -> AlbumsTab(viewModel = viewModel, onAlbumClick = onAlbumClick)
                    3 -> ArtistsTab(state = state, onArtistClick = onArtistClick, coverUrl = viewModel::coverUrl)
                    else -> DownloadedTab(
                        songs = state.downloaded,
                        coverUrl = coverUrl,
                        onPlay = { index -> play(state.downloaded, index) },
                        onRemove = viewModel::removeDownload,
                        onLongClick = { selectedSong = it },
                        onManage = onManageDownloads,
                    )
                }
            }
        }
    }

    val song = selectedSong
    if (song != null) {
        // Only this sheet follows download progress, not the whole library screen.
        val downloadState by remember(song.id) {
            viewModel.downloadStates
                .map { it[song.id]?.state }
                .distinctUntilChanged()
        }.collectAsStateWithLifecycle(initialValue = null)
        SongActionsSheet(
            song = song,
            coverUrl = viewModel.coverUrl(song.coverArtId, 256),
            isDownloaded = downloadState == dev.tyrknay.moss.core.model.DownloadState.DOWNLOADED,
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
}

@Composable
private fun PlaylistsTab(
    playlists: List<Playlist>,
    likedCount: Int,
    onLikedClick: () -> Unit,
    onPlaylistClick: (String) -> Unit,
    coverUrl: (String?, Int) -> String?,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onLikedClick)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.library_liked), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$likedCount",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
            }
        }
        if (playlists.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = stringResource(R.string.library_playlists_empty),
                    message = stringResource(R.string.home_empty_message),
                )
            }
        }
        items(playlists, key = { it.id }) { playlist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlaylistClick(playlist.id) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    url = coverUrl(playlist.coverArtId, 128),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = playlist.songCount.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
            }
        }
    }
}

@Composable
private fun SongsTab(
    viewModel: LibraryViewModel,
    onLongClick: (Song) -> Unit,
) {
    val songs = viewModel.songsPager.collectAsLazyPagingItems()
    when {
        songs.loadState.refresh is LoadState.Loading && songs.itemCount == 0 ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        songs.loadState.refresh is LoadState.Error ->
            EmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = stringResource(R.string.home_error),
                message = (songs.loadState.refresh as LoadState.Error).error.message.orEmpty(),
            )
        songs.itemCount == 0 ->
            EmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = stringResource(R.string.library_songs_empty),
                message = stringResource(R.string.library_songs_empty_message),
            )
        else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            items(count = songs.itemCount, key = { index -> songs.peek(index)?.id ?: index }) { index ->
                val song = songs[index] ?: return@items
                SongRow(
                    song = song,
                    coverUrl = viewModel.coverUrl(song.coverArtId, 128),
                    onClick = { viewModel.play(listOf(song)) },
                    onLongClick = { onLongClick(song) },
                )
            }
        }
    }
}

@Composable
private fun AlbumsTab(
    viewModel: LibraryViewModel,
    onAlbumClick: (String) -> Unit,
) {
    val albums = viewModel.albumsPager.collectAsLazyPagingItems()
    when {
        albums.loadState.refresh is LoadState.Loading && albums.itemCount == 0 ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        albums.itemCount == 0 -> EmptyState(
            icon = Icons.Rounded.LibraryMusic,
            title = stringResource(R.string.home_empty),
            message = stringResource(R.string.home_empty_message),
        )
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(count = albums.itemCount, key = { index -> albums.peek(index)?.id ?: index }) { index ->
                val album = albums[index] ?: return@items
                AlbumCard(
                    album = album,
                    coverUrl = viewModel.coverUrl(album.coverArtId, 320),
                    onClick = { onAlbumClick(album.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ArtistsTab(
    state: LibraryUiState,
    onArtistClick: (String) -> Unit,
    coverUrl: (String?, Int) -> String?,
) {
    if (state.artists.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.Person,
            title = stringResource(R.string.library_artists_empty),
            message = stringResource(R.string.home_empty_message),
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        items(state.artists, key = { it.id }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onArtistClick(artist.id) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    url = coverUrl(artist.coverArtId, 128),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(artist.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = pluralStringResource(R.plurals.library_album_count, artist.albumCount, artist.albumCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadedTab(
    songs: List<Song>,
    coverUrl: (String?, Int) -> String?,
    onPlay: (Int) -> Unit,
    onRemove: (String) -> Unit,
    onLongClick: (Song) -> Unit,
    onManage: () -> Unit,
) {
    if (songs.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.DownloadDone,
            title = stringResource(R.string.library_downloaded_empty),
            message = stringResource(R.string.library_downloaded_empty_message),
            action = {
                androidx.compose.material3.TextButton(onClick = onManage) {
                    Text(stringResource(R.string.downloads_manage))
                }
            },
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pluralStringResource(R.plurals.library_downloaded_count, songs.size, songs.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.TextButton(onClick = onManage) {
                    Text(stringResource(R.string.downloads_manage))
                }
            }
        }
        itemsIndexed(songs, key = { _, song -> song.id }, contentType = { _, _ -> "song" }) { index, song ->
            SongRow(
                song = song,
                coverUrl = coverUrl(song.coverArtId, 128),
                onClick = { onPlay(index) },
                onLongClick = { onLongClick(song) },
                trailing = {
                    IconButton(onClick = { onRemove(song.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.song_menu_remove_download))
                    }
                },
            )
        }
    }
}
