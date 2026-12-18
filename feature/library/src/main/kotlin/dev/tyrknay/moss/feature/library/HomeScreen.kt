package dev.tyrknay.moss.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.Artist
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.ui.component.AlbumCard
import dev.tyrknay.moss.core.ui.component.ArtistCard
import dev.tyrknay.moss.core.ui.component.CoverArt
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.component.ErrorState
import dev.tyrknay.moss.core.ui.component.genericErrorMessage
import dev.tyrknay.moss.core.ui.component.MossMark
import dev.tyrknay.moss.core.ui.component.PlaylistCard
import dev.tyrknay.moss.core.ui.component.SectionHeader
import dev.tyrknay.moss.core.ui.component.SongRow
import java.time.LocalTime

@Composable
fun HomeScreen(
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        HomeUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is HomeUiState.Error -> ErrorState(
            message = genericErrorMessage(),
            onRetry = viewModel::refresh,
            retryLabel = stringResource(R.string.action_retry),
            modifier = Modifier.fillMaxSize(),
        )
        is HomeUiState.Content -> HomeContent(
            feed = current.feed,
            coverUrl = remember(viewModel) { viewModel::coverUrl },
            onPlay = remember(viewModel) { viewModel::play },
            onShuffle = remember(viewModel) { viewModel::shuffle },
            onGenreClick = remember(viewModel) { viewModel::playGenre },
            onAlbumClick = onAlbumClick,
            onArtistClick = onArtistClick,
            onPlaylistClick = onPlaylistClick,
            onSearch = onSearch,
            onSettings = onSettings,
            onRefresh = remember(viewModel) { viewModel::refresh },
        )
    }
}

@Composable
fun HomeContent(
    feed: dev.tyrknay.moss.core.data.repository.HomeFeed,
    coverUrl: (String?, Int) -> String?,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onGenreClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onRefresh: () -> Unit,
) {
    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> R.string.home_greeting_morning
            hour < 18 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        }
    }
    val allSongs = remember(feed) {
        (feed.randomSongs + feed.starred.songs).distinctBy { it.id }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(greeting),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MossMark()
                        Spacer(Modifier.width(10.dp))
                        Text("Moss", style = MaterialTheme.typography.headlineMedium)
                    }
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.home_search))
                }
                IconButton(onClick = onSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.home_settings))
                }
            }
        }

        if (allSongs.isEmpty() && feed.recentlyPlayed.isEmpty() && feed.newest.isEmpty() && feed.playlists.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = stringResource(R.string.home_empty),
                    message = stringResource(R.string.home_empty_message),
                    action = {
                        androidx.compose.material3.TextButton(onClick = onRefresh) {
                            Text(stringResource(R.string.home_refresh))
                        }
                    },
                )
            }
            return@LazyColumn
        }

        if (allSongs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_quick_picks)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(allSongs.take(12), key = { _, song -> song.id }) { index, song ->
                        SongTile(song = song, coverUrl = coverUrl(song.coverArtId, 320)) {
                            onPlay(allSongs, index)
                        }
                    }
                }
            }
        }

        if (feed.recentSongs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_listen_again)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(feed.recentSongs, key = { _, song -> song.id }) { index, song ->
                        SongTile(song = song, coverUrl = coverUrl(song.coverArtId, 320)) {
                            onPlay(feed.recentSongs, index)
                        }
                    }
                }
            }
        }

        if (feed.recentlyPlayed.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_recent)) }
            item {
                AlbumCarousel(feed.recentlyPlayed, coverUrl, onAlbumClick)
            }
        }

        if (feed.frequentAlbums.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_frequent)) }
            item {
                AlbumCarousel(feed.frequentAlbums, coverUrl, onAlbumClick)
            }
        }

        if (feed.newest.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_new)) }
            item {
                AlbumCarousel(feed.newest, coverUrl, onAlbumClick)
            }
        }

        if (feed.playlists.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_playlists)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(feed.playlists, key = { it.id }) { playlist ->
                        PlaylistCard(
                            playlist = playlist,
                            coverUrl = coverUrl(playlist.coverArtId, 320),
                            onClick = { onPlaylistClick(playlist.id) },
                        )
                    }
                }
            }
        }

        if (feed.starred.artists.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_favorites)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(feed.starred.artists, key = { it.id }) { artist ->
                        ArtistCard(artist = artist, coverUrl = coverUrl(artist.coverArtId, 320), onClick = { onArtistClick(artist.id) })
                    }
                }
            }
        }

        if (feed.starred.songs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_favorites)) }
            items(feed.starred.songs.take(6), key = { it.id }) { song ->
                SongRow(
                    song = song,
                    coverUrl = coverUrl(song.coverArtId, 128),
                    onClick = { onPlay(feed.starred.songs, feed.starred.songs.indexOf(song)) },
                )
            }
        }

        if (feed.genres.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.explore_moods)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(feed.genres, key = { it.name }) { genre ->
                        FilterChip(
                            selected = false,
                            onClick = { onGenreClick(genre.name) },
                            label = { Text(genre.name) },
                        )
                    }
                }
            }
        }

        if (allSongs.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.FilledTonalButton(
                    onClick = { onShuffle(allSongs) },
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.home_shuffle_all))
                }
            }
        }
    }
}

@Composable
private fun AlbumCarousel(
    albums: List<Album>,
    coverUrl: (String?, Int) -> String?,
    onAlbumClick: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(albums, key = { it.id }) { album ->
            AlbumCard(album = album, coverUrl = coverUrl(album.coverArtId, 320), onClick = { onAlbumClick(album.id) })
        }
    }
}

@Composable
private fun SongTile(song: Song, coverUrl: String?, onClick: () -> Unit) {
    Column(Modifier.width(136.dp).clickable(onClick = onClick)) {
        CoverArt(url = coverUrl, contentDescription = null, modifier = Modifier.width(136.dp).height(136.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
