package dev.tyrknay.moss.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.layout.ContentScale
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.model.LyricLine
import dev.tyrknay.moss.core.ui.artwork.ArtworkColors
import dev.tyrknay.moss.core.ui.artwork.CoverColors
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.util.toDurationLabel
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsScreen(
    onBack: () -> Unit,
    viewModel: LyricsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeIndex by viewModel.activeIndex.collectAsStateWithLifecycle()
    val offset by viewModel.userOffsetMs.collectAsStateWithLifecycle()
    val position by viewModel.positionMs.collectAsStateWithLifecycle()
    val title by viewModel.trackTitle.collectAsStateWithLifecycle()
    val artist by viewModel.trackArtist.collectAsStateWithLifecycle()
    val artwork by viewModel.trackArtwork.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!artwork.isNullOrBlank()) {
            AsyncImage(
                // Only a tiny bitmap is needed behind the blur and the scrim.
                model = ImageRequest.Builder(context)
                    .data(artwork)
                    .size(96)
                    .allowHardware(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(72.dp),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.player_back),
                        )
                    }
                    Text(
                        text = stringResource(R.string.player_lyrics_title),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.size(48.dp))
                }
            },
            bottomBar = {
                LyricsControlBar(
                    title = title,
                    artist = artist,
                    positionMs = position,
                    durationMs = playbackState.durationMs,
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    onPlayPause = viewModel::togglePlayPause,
                )
            },
        ) { padding ->
            LyricsBody(
                uiState = uiState,
                activeIndex = activeIndex,
                positionMs = position,
                offsetMs = offset,
                onSeek = viewModel::seekToLine,
                onRetry = { viewModel.load(force = true) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        }
    }
}

/** Stateless lyrics body, reused by the screen and by screenshot tests. */
@Composable
fun LyricsBody(
    uiState: LyricsUiState,
    activeIndex: Int,
    positionMs: Long,
    offsetMs: Long,
    onSeek: (Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lyrics = uiState.lyrics
    val firstLineStart = lyrics?.lines?.firstOrNull()?.startMs
    val effectivePosition = positionMs + offsetMs
    Column(modifier) {
        AnimatedVisibility(
            visible = lyrics?.synced == true && firstLineStart != null && firstLineStart - effectivePosition > 0,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            if (firstLineStart != null) {
                LyricsCountdown(
                    remainingMs = (firstLineStart - effectivePosition).coerceAtLeast(0),
                    totalMs = firstLineStart.coerceAtLeast(1),
                )
            }
        }
        Box(Modifier.fillMaxSize()) {
            when {
                uiState.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                uiState.failed -> Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Subtitles,
                        title = stringResource(R.string.player_lyrics_title),
                        message = stringResource(R.string.player_lyrics_error),
                    )
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.player_lyrics_retry))
                    }
                }
                lyrics == null || lyrics.isEmpty -> EmptyState(
                    icon = Icons.Rounded.Subtitles,
                    title = stringResource(R.string.player_lyrics_empty_title),
                    message = stringResource(R.string.player_lyrics_empty_message),
                    modifier = Modifier.align(Alignment.Center),
                )
                lyrics.synced -> SyncedLyrics(
                    lines = lyrics.lines,
                    activeIndex = activeIndex,
                    onSeek = onSeek,
                )
                else -> StaticLyrics(text = lyrics.plainText.orEmpty())
            }
        }
    }
}

@Composable
private fun LyricsCountdown(remainingMs: Long, totalMs: Long) {
    val seconds = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)
    val progress = (1f - remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            AnimatedContent(targetState = seconds, label = "countdown") { value ->
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = stringResource(R.string.player_lyrics_starts_in, (seconds * 1000L).toDurationLabel()),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.player_lyrics_countdown_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SyncedLyrics(
    lines: List<LyricLine>,
    activeIndex: Int,
    onSeek: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    var autoScroll by remember { mutableStateOf(true) }
    var lastUserScroll by remember { mutableLongStateOf(0L) }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(isDragged) {
        if (isDragged) {
            autoScroll = false
            lastUserScroll = System.currentTimeMillis()
        }
    }
    LaunchedEffect(activeIndex, autoScroll) {
        if (autoScroll && activeIndex >= 0 && lines.isNotEmpty()) {
            val target = activeIndex.coerceIn(lines.indices)
            runCatching {
                suspend fun centre(info: androidx.compose.foundation.lazy.LazyListItemInfo) {
                    val viewportCenter = listState.layoutInfo.viewportSize.height / 2
                    val itemCenter = info.offset + info.size / 2
                    listState.animateScrollBy((itemCenter - viewportCenter).toFloat())
                }
                val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
                if (visible != null) {
                    centre(visible)
                } else {
                    if (abs(listState.firstVisibleItemIndex - target) > 6) {
                        listState.scrollToItem(target)
                    } else {
                        listState.animateScrollToItem(target)
                    }
                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
                    if (info != null) centre(info)
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            if (!autoScroll && System.currentTimeMillis() - lastUserScroll > 5_000) autoScroll = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 120.dp),
        ) {
            itemsIndexed(lines) { index, line ->
                val active = index == activeIndex
                val distance = if (activeIndex < 0) index else abs(index - activeIndex)
                val alpha by animateFloatAsState(
                    targetValue = when {
                        active -> 1f
                        index < activeIndex -> 0.3f
                        else -> (0.6f - distance * 0.09f).coerceAtLeast(0.16f)
                    },
                    animationSpec = tween(240),
                    label = "lyricAlpha",
                )
                val scale by animateFloatAsState(
                    targetValue = if (active) 1f else 0.96f,
                    animationSpec = tween(240),
                    label = "lyricScale",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                        .clickable { onSeek(index) }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LyricText(text = line.text, active = active, alpha = alpha)
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(80.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background.copy(alpha = 0f)),
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(80.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.background.copy(alpha = 0f), MaterialTheme.colorScheme.background),
                    ),
                ),
        )
    }
}

@Composable
private fun LyricText(text: String, active: Boolean, alpha: Float) {
    val fontSize by animateFloatAsState(
        targetValue = if (active) 26f else 18f,
        animationSpec = tween(240),
        label = "lyricSize",
    )
    Text(
        text = text,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.35f).sp,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        color = if (active) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha * 0.85f)
        },
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun StaticLyrics(text: String) {
    val lines = remember(text) { text.lines() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
    ) {
        itemsIndexed(lines) { _, line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun LyricsControlBar(
    title: String,
    artist: String?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onPlayPause: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.player_now_playing).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = title.ifBlank { stringResource(R.string.player_lyrics_title) },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!artist.isNullOrBlank()) {
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = "${positionMs.toDurationLabel()} / ${durationMs.toDurationLabel()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledIconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp)
                    .size(60.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }
    }
}
