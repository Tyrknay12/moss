package dev.tyrknay.moss

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.playback.QueueItem
import dev.tyrknay.moss.core.ui.component.SongRow
import dev.tyrknay.moss.core.ui.theme.MossTheme
import dev.tyrknay.moss.feature.player.MiniPlayerContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ComponentsTest {

    @get:Rule
    val compose = createComposeRule()

    private val song = Song(
        id = "so-1",
        title = "Fern",
        artist = "Moss Ensemble",
        artistId = "ar-1",
        album = "Quiet Hours",
        albumId = "al-1",
        durationMs = 210_000,
        track = 1,
        discNumber = 1,
        year = 2024,
        genre = "Ambient",
        coverArtId = "al-1",
        contentType = "audio/flac",
        suffix = "flac",
        sizeBytes = 12_345_678,
        bitRate = 900,
        path = null,
        starred = true,
        userRating = 4,
        playCount = 7,
        replayGain = null,
    )

    @Test
    fun `song row shows metadata and handles clicks`() {
        var clicked = false
        compose.setContent {
            MossTheme {
                SongRow(song = song, coverUrl = null, onClick = { clicked = true })
            }
        }
        compose.onNodeWithText("Fern").assertExists()
        compose.onNodeWithText("Moss Ensemble · Quiet Hours").assertExists()
        compose.onNodeWithText("3:30").assertExists()
        compose.onNodeWithText("Fern").performClick()
        assertTrue(clicked)
    }

    @Test
    fun `mini player shows the track and reacts to controls`() {
        var toggled = false
        var next = false
        compose.setContent {
            MossTheme {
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
                    positionMs = { 60_000 },
                    durationMs = 210_000,
                    onOpen = {},
                    onPlayPause = { toggled = true },
                    onNext = { next = true },
                    onPrevious = {},
                )
            }
        }
        compose.onNodeWithText("Fern").assertExists()
        compose.onNodeWithContentDescription("Pause").performClick()
        assertTrue(toggled)
        compose.onNodeWithText("Fern").performTouchInput { swipeLeft() }
        assertTrue(next)
    }

    @Test
    fun `empty state renders title and message`() {
        compose.setContent {
            MossTheme {
                dev.tyrknay.moss.core.ui.component.EmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "Nothing here",
                    message = "Add something first.",
                )
            }
        }
        compose.onNodeWithText("Nothing here").assertExists()
        compose.onNodeWithText("Add something first.").assertExists()
    }
}
