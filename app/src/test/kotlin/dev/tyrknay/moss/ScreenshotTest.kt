package dev.tyrknay.moss

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import android.graphics.Canvas
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import dev.tyrknay.moss.core.model.AppTheme
import dev.tyrknay.moss.core.playback.QueueItem
import dev.tyrknay.moss.core.ui.component.EmptyState
import dev.tyrknay.moss.core.ui.theme.MossTheme
import kotlinx.coroutines.asCoroutineDispatcher
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import dev.tyrknay.moss.feature.auth.AuthContent
import dev.tyrknay.moss.feature.auth.AuthUiState
import dev.tyrknay.moss.feature.library.DownloadRow
import dev.tyrknay.moss.feature.library.DownloadsContent
import dev.tyrknay.moss.feature.library.DownloadsUiState
import dev.tyrknay.moss.feature.library.HomeContent
import dev.tyrknay.moss.feature.player.LyricsBody
import dev.tyrknay.moss.feature.player.LyricsUiState
import dev.tyrknay.moss.feature.player.MiniPlayerContent
import dev.tyrknay.moss.core.model.LyricsSync
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * Golden-image regression tests. Missing goldens are recorded on first run
 * (and with -Dmoss.recordScreenshots=true); later runs compare pixel by pixel.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @org.junit.Before
    fun setUpImageLoader() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        // A direct executor makes Coil decode synchronously, which keeps the
        // screenshot capture deterministic under Robolectric.
        val direct = java.util.concurrent.Executor { it.run() }
        val loader = coil.ImageLoader.Builder(context)
            .crossfade(false)
            .dispatcher(direct.asCoroutineDispatcher())
            .build()
        coil.Coil.setImageLoader(loader)
    }

    @org.junit.Before
    fun skipOnCi() {
        // Goldens are host-dependent; run them locally or with -Dmoss.screenshots=true.
        org.junit.Assume.assumeTrue(
            System.getenv("CI") == null || System.getProperty("moss.screenshots") == "true",
        )
    }

    @Test
    fun authDark() = capture("auth_dark") {
        DarkTheme { AuthForm() }
    }

    @Test
    fun authLight() = capture("auth_light") {
        MossTheme(AppTheme.LIGHT) { AuthForm() }
    }

    @Test
    fun miniPlayer() = capture("mini_player") {
        DarkTheme {
            MiniPlayerContent(
                current = QueueItem(
                    id = "so-1",
                    title = "Fern",
                    artist = "Moss Ensemble",
                    album = "Quiet Hours",
                    artworkUri = null,
                    durationMs = 210_000,
                ),
                isPlaying = true,
                positionMs = { 72_000 },
                durationMs = 210_000,
                onOpen = {},
                onPlayPause = {},
                onNext = {},
                onPrevious = {},
            )
        }
    }

    @Test
    fun home() = capture("home") {
        DarkTheme {
            HomeContent(
                feed = dev.tyrknay.moss.core.data.repository.HomeFeed(
                    recentlyPlayed = listOf(sampleAlbum("al-1", "Quiet Hours"), sampleAlbum("al-2", "Low Tide")),
                    newest = listOf(sampleAlbum("al-3", "Fresh Moss")),
                    randomSongs = listOf(sampleSong("so-1", "Fern"), sampleSong("so-2", "Pebble")),
                    playlists = emptyList(),
                    genres = emptyList(),
                ),
                coverUrl = ::demoCoverUrl,
                onPlay = { _, _ -> },
                onShuffle = {},
                onGenreClick = {},
                onAlbumClick = {},
                onArtistClick = {},
                onPlaylistClick = {},
                onSearch = {},
                onSettings = {},
                onRefresh = {},
            )
        }
    }

    @Test
    fun lyricsSynced() = capture("lyrics_synced") {
        DarkTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                val lyrics = sampleLyrics(firstStart = 0)
                LyricsBody(
                    uiState = LyricsUiState(loading = false, lyrics = lyrics),
                    activeIndex = LyricsSync.activeLineIndex(lyrics.lines, 7_500),
                    positionMs = 7_500,
                    offsetMs = 0,
                    onSeek = {},
                    onRetry = {},
                )
            }
        }
    }

    @Test
    fun lyricsCountdown() = capture("lyrics_countdown") {
        DarkTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                LyricsBody(
                    uiState = LyricsUiState(loading = false, lyrics = sampleLyrics(firstStart = 6_000)),
                    activeIndex = -1,
                    positionMs = 1_500,
                    offsetMs = 0,
                    onSeek = {},
                    onRetry = {},
                )
            }
        }
    }

    @Test
    fun downloads() = capture("downloads") {
        DarkTheme {
            DownloadsContent(
                state = DownloadsUiState(
                    active = listOf(
                        DownloadRow(
                            sampleSong("so-2", "Pebble"),
                            dev.tyrknay.moss.core.model.DownloadStatus(
                                songId = "so-2",
                                state = dev.tyrknay.moss.core.model.DownloadState.DOWNLOADING,
                                bytesDownloaded = 4_000_000,
                                totalBytes = 8_000_000,
                            ),
                        ),
                        DownloadRow(
                            sampleSong("so-3", "Riverbed"),
                            dev.tyrknay.moss.core.model.DownloadStatus(
                                songId = "so-3",
                                state = dev.tyrknay.moss.core.model.DownloadState.FAILED,
                                error = "Network error",
                            ),
                        ),
                    ),
                    completed = listOf(
                        DownloadRow(
                            sampleSong("so-1", "Fern"),
                            dev.tyrknay.moss.core.model.DownloadStatus(
                                songId = "so-1",
                                state = dev.tyrknay.moss.core.model.DownloadState.DOWNLOADED,
                                bytesDownloaded = 6_000_000,
                                totalBytes = 6_000_000,
                            ),
                        ),
                    ),
                    totalBytes = 6_000_000,
                ),
                coverUrl = ::demoCoverUrl,
                onBack = {},
                onCancel = {},
                onRetry = {},
                onRemove = {},
                onRemoveAll = {},
                onPlay = { _, _ -> },
            )
        }
    }

    @Test
    fun emptyState() = capture("empty_state") {
        DarkTheme {
            EmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = "Nothing here yet",
                message = "Your server did not return any music.",
            )
        }
    }

    private fun capture(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent(content)
        compose.waitForIdle()
        Thread.sleep(700)
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("src/test/resources/screenshots/$name.png")
        if (!file.exists() || System.getProperty("moss.recordScreenshots") == "true") {
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return
        }
        val golden = BitmapFactory.decodeFile(file.absolutePath)
        assertEquals("$name size", golden.width to golden.height, bitmap.width to bitmap.height)
        val diff = diffRatio(golden, bitmap)
        assertTrue("$name differs from golden (diff=$diff)", diff < 0.02)
    }

    private fun diffRatio(a: Bitmap, b: Bitmap): Double {
        var different = 0
        val total = a.width * a.height
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                val pa = a.getPixel(x, y)
                val pb = b.getPixel(x, y)
                val dr = abs((pa shr 16 and 0xFF) - (pb shr 16 and 0xFF))
                val dg = abs((pa shr 8 and 0xFF) - (pb shr 8 and 0xFF))
                val db = abs((pa and 0xFF) - (pb and 0xFF))
                if (dr > 8 || dg > 8 || db > 8) different++
            }
        }
        return different.toDouble() / total
    }
}

private fun sampleLyrics(firstStart: Long) = dev.tyrknay.moss.core.model.Lyrics(
    synced = true,
    lines = listOf(
        dev.tyrknay.moss.core.model.LyricLine(firstStart, "Soft light on the forest floor"),
        dev.tyrknay.moss.core.model.LyricLine(firstStart + 6_000, "A fern unfolds, slow and sure"),
        dev.tyrknay.moss.core.model.LyricLine(firstStart + 12_000, "Moss keeps the quiet hours"),
        dev.tyrknay.moss.core.model.LyricLine(firstStart + 18_000, "Roots remember the rain"),
        dev.tyrknay.moss.core.model.LyricLine(firstStart + 24_000, "Green shadows lean together"),
    ),
    plainText = null,
    offsetMs = 0,
    source = dev.tyrknay.moss.core.model.LyricsSource.OPEN_SUBSONIC,
)

private fun demoCoverUrl(coverArtId: String?, @Suppress("UNUSED_PARAMETER") size: Int): String? {
    val name = when (coverArtId) {
        "al-1" -> "quiet_hours.png"
        "al-2" -> "low_tide.png"
        "al-3" -> "fresh_moss.png"
        else -> return null
    }
    return "file://" + File("src/test/resources/covers/$name").absolutePath
}

private fun sampleAlbum(id: String, name: String) = dev.tyrknay.moss.core.model.Album(
    id = id,
    name = name,
    artist = "Moss Ensemble",
    artistId = "ar-1",
    coverArtId = id,
    songCount = 3,
    durationMs = 130_000,
    year = 2024,
    genre = "Ambient",
    starred = false,
    playCount = 0,
)

private fun sampleSong(id: String, title: String) = dev.tyrknay.moss.core.model.Song(
    id = id,
    title = title,
    artist = "Moss Ensemble",
    artistId = "ar-1",
    album = "Quiet Hours",
    albumId = "al-1",
    durationMs = 210_000,
    track = 1,
    discNumber = 1,
    year = 2024,
    genre = "Ambient",
    coverArtId = when (id) {
        "so-1" -> "al-1"
        "so-2" -> "al-2"
        else -> "al-3"
    },
    contentType = "audio/flac",
    suffix = "flac",
    sizeBytes = 1_000_000,
    bitRate = 900,
    path = null,
    starred = false,
    userRating = null,
    playCount = 0,
    replayGain = null,
)

@androidx.compose.runtime.Composable
private fun DarkTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    MossTheme(AppTheme.DARK) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            content()
        }
    }
}

@androidx.compose.runtime.Composable
private fun AuthForm() {
    AuthContent(
        state = AuthUiState(
            serverUrl = "http://10.0.2.2:4533",
            username = "demo",
            secret = "correct horse",
        ),
        onServerUrlChange = {},
        onUsernameChange = {},
        onSecretChange = {},
        onAuthModeChange = {},
        onToggleSecretVisible = {},
        onSubmit = {},
    )
}
