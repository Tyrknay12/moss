package dev.tyrknay.moss.feature.library

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.ui.component.AlbumCard
import dev.tyrknay.moss.core.ui.component.ArtistCard
import dev.tyrknay.moss.core.ui.component.ErrorState
import dev.tyrknay.moss.core.ui.component.genericErrorMessage
import dev.tyrknay.moss.core.ui.component.SectionHeader
import dev.tyrknay.moss.core.ui.component.SongRow

@Composable
fun ExploreScreen(
    onAlbumClick: (String) -> Unit,
    onSearch: () -> Unit,
    onArtistClick: (String) -> Unit = {},
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (state.error != null) {
        ErrorState(
            message = genericErrorMessage(),
            onRetry = viewModel::load,
            retryLabel = stringResource(R.string.action_retry),
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.explore_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.home_search))
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(120.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ),
                        RoundedCornerShape(20.dp),
                    )
                    .clickable { viewModel.surprise() },
            ) {
                Column(Modifier.align(Alignment.CenterStart).padding(20.dp)) {
                    Text(
                        text = stringResource(R.string.explore_surprise),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_shuffle_all),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(20.dp).size(40.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = state.selectedGenre == null,
                        onClick = { viewModel.selectGenre(null) },
                        label = { Text(stringResource(R.string.explore_all)) },
                    )
                }
                items(state.genres, key = { it.name }) { genre ->
                    FilterChip(
                        selected = state.selectedGenre == genre.name,
                        onClick = { viewModel.selectGenre(genre.name) },
                        label = { Text(genre.name) },
                    )
                }
            }
        }
        if (state.albums.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.explore_new)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.albums, key = { it.id }) { album ->
                        AlbumCard(
                            album = album,
                            coverUrl = viewModel.coverUrl(album.coverArtId, 320),
                            onClick = { onAlbumClick(album.id) },
                        )
                    }
                }
            }
        }
        if (state.randomAlbums.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.explore_random_albums)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.randomAlbums, key = { it.id }) { album ->
                        AlbumCard(
                            album = album,
                            coverUrl = viewModel.coverUrl(album.coverArtId, 320),
                            onClick = { onAlbumClick(album.id) },
                        )
                    }
                }
            }
        }
        if (state.artists.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.explore_artists)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.artists, key = { it.id }) { artist ->
                        ArtistCard(
                            artist = artist,
                            coverUrl = viewModel.coverUrl(artist.coverArtId, 320),
                            onClick = { onArtistClick(artist.id) },
                        )
                    }
                }
            }
        }
        if (state.songs.isNotEmpty()) {
            item {
                SectionHeader(
                    title = state.selectedGenre ?: stringResource(R.string.home_quick_picks),
                )
            }
            itemsIndexed(state.songs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    coverUrl = viewModel.coverUrl(song.coverArtId, 128),
                    onClick = { viewModel.play(index) },
                )
            }
        }
    }
}
