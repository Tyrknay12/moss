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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.SearchResults
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.SongActions
import dev.tyrknay.moss.core.ui.component.AlbumCard
import dev.tyrknay.moss.core.ui.component.ArtistCard
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.component.ErrorState
import dev.tyrknay.moss.core.ui.component.genericErrorMessage
import dev.tyrknay.moss.core.ui.component.SectionHeader
import dev.tyrknay.moss.core.ui.component.SongRow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    val results: SearchResults? = null,
    val error: String? = null,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val songActions: SongActions,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    val recentSearches: StateFlow<List<String>> = musicRepository.observeRecentSearches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var searchJob: Job? = null

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, error = null) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(results = null, loading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            _state.update { it.copy(loading = true) }
            runCatching { musicRepository.search(query) }.fold(
                onSuccess = { results -> _state.update { it.copy(loading = false, results = results) } },
                onFailure = { error -> _state.update { it.copy(loading = false, error = error.message) } },
            )
        }
    }

    fun clearQuery() = onQueryChange("")

    fun clearHistory() {
        viewModelScope.launch { musicRepository.clearSearchHistory() }
    }

    fun play(songs: List<Song>, index: Int) {
        viewModelScope.launch { songActions.play(songs, index) }
    }

    fun playNext(song: Song) {
        viewModelScope.launch { songActions.playNext(song) }
    }

    fun addToQueue(song: Song) {
        viewModelScope.launch { songActions.addToQueue(song) }
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch { runCatching { songActions.toggleLike(song) } }
    }

    fun download(song: Song) {
        viewModelScope.launch { songActions.download(song) }
    }

    fun coverUrl(coverArtId: String?, size: Int = 512): String? =
        musicRepository.coverArtUrl(coverArtId, size)

    private companion object {
        const val DEBOUNCE_MS = 350L
    }
}

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recentSearches.collectAsStateWithLifecycle()
    // The text field is local, so typing does not recompose the result list.
    var typed by rememberSaveable { mutableStateOf("") }
    val results by remember { derivedStateOf { state.results } }
    val loading by remember { derivedStateOf { state.loading } }
    val error by remember { derivedStateOf { state.error } }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            OutlinedTextField(
                value = typed,
                onValueChange = {
                    typed = it
                    viewModel.onQueryChange(it)
                },
                modifier = Modifier.weight(1f).padding(end = 12.dp).focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (typed.isNotEmpty()) {
                        IconButton(onClick = {
                            typed = ""
                            viewModel.clearQuery()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
            )
        }

        when {
            typed.isBlank() -> RecentSearches(
                searches = recent,
                onClick = { query ->
                    typed = query
                    viewModel.onQueryChange(query)
                },
                onClear = viewModel::clearHistory,
            )
            loading && results == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> ErrorState(
                message = genericErrorMessage(),
                onRetry = { viewModel.onQueryChange(typed) },
                retryLabel = stringResource(R.string.action_retry),
                modifier = Modifier.fillMaxSize(),
            )
            results != null && results?.isEmpty == true -> EmptyState(
                icon = Icons.Rounded.SearchOff,
                title = stringResource(R.string.search_no_results, typed),
                message = stringResource(R.string.search_empty_message),
                modifier = Modifier.fillMaxSize(),
            )
            results != null -> SearchResultsContent(
                results = results ?: return,
                coverUrl = viewModel::coverUrl,
                onAlbumClick = onAlbumClick,
                onArtistClick = onArtistClick,
                onPlay = viewModel::play,
            )
            else -> EmptyState(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.search_empty),
                message = stringResource(R.string.search_empty_message),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun RecentSearches(
    searches: List<String>,
    onClick: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (searches.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.Search,
            title = stringResource(R.string.search_empty),
            message = stringResource(R.string.search_empty_message),
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.search_recent),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClear) { Text(stringResource(R.string.search_clear)) }
        }
        searches.forEach { query ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick(query) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text(query, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun SearchResultsContent(
    results: SearchResults,
    coverUrl: (String?, Int) -> String?,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (results.artists.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.search_artists)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(results.artists, key = { it.id }) { artist ->
                        ArtistCard(
                            artist = artist,
                            coverUrl = coverUrl(artist.coverArtId, 320),
                            onClick = { onArtistClick(artist.id) },
                        )
                    }
                }
            }
        }
        if (results.albums.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.search_albums)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(results.albums, key = { it.id }) { album ->
                        AlbumCard(
                            album = album,
                            coverUrl = coverUrl(album.coverArtId, 320),
                            onClick = { onAlbumClick(album.id) },
                        )
                    }
                }
            }
        }
        if (results.songs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.search_songs)) }
            itemsIndexed(results.songs, key = { _, song -> song.id }, contentType = { _, _ -> "song" }) { index, song ->
                SongRow(
                    song = song,
                    coverUrl = coverUrl(song.coverArtId, 128),
                    onClick = { onPlay(results.songs, index) },
                )
            }
        }
    }
}
