package dev.tyrknay.moss.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LyricsSyncTest {

    private val lines = listOf(
        LyricLine(0, "zero"),
        LyricLine(2_000, "two"),
        LyricLine(5_000, "five"),
        LyricLine(9_000, "nine"),
    )

    @Test
    fun `before first line returns minus one`() {
        assertThat(LyricsSync.activeLineIndex(lines, -1)).isEqualTo(-1)
    }

    @Test
    fun `exact timestamp selects that line`() {
        assertThat(LyricsSync.activeLineIndex(lines, 2_000)).isEqualTo(1)
        assertThat(LyricsSync.activeLineIndex(lines, 5_000)).isEqualTo(2)
    }

    @Test
    fun `between lines selects previous`() {
        assertThat(LyricsSync.activeLineIndex(lines, 4_999)).isEqualTo(1)
        assertThat(LyricsSync.activeLineIndex(lines, 8_999)).isEqualTo(2)
    }

    @Test
    fun `after last line selects last`() {
        assertThat(LyricsSync.activeLineIndex(lines, 100_000)).isEqualTo(3)
    }

    @Test
    fun `user offset shifts the active line`() {
        // +1s: at 1.5s we are still before "two" (2s), with +1s we have passed it.
        assertThat(LyricsSync.activeLineIndex(lines, 1_500, userOffsetMs = 0)).isEqualTo(0)
        assertThat(LyricsSync.activeLineIndex(lines, 1_500, userOffsetMs = 1_000)).isEqualTo(1)
        assertThat(LyricsSync.activeLineIndex(lines, 2_500, userOffsetMs = -1_000)).isEqualTo(0)
    }

    @Test
    fun `empty lines returns minus one`() {
        assertThat(LyricsSync.activeLineIndex(emptyList(), 42)).isEqualTo(-1)
    }
}
