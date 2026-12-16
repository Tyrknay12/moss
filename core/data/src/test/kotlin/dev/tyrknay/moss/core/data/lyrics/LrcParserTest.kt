package dev.tyrknay.moss.core.data.lyrics

import com.google.common.truth.Truth.assertThat
import dev.tyrknay.moss.core.model.LyricsSource
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses simple timestamps`() {
        val lyrics = LrcParser.parse(
            """
            [00:12.00]First line
            [00:15.50]Second line
            """.trimIndent(),
        )!!
        assertThat(lyrics.synced).isTrue()
        assertThat(lyrics.lines.map { it.startMs }).containsExactly(12_000L, 15_500L).inOrder()
        assertThat(lyrics.lines.map { it.text }).containsExactly("First line", "Second line").inOrder()
    }

    @Test
    fun `expands several timestamps on one line`() {
        val lyrics = LrcParser.parse("[00:10.00][01:20.00]Chorus")!!
        assertThat(lyrics.lines).hasSize(2)
        assertThat(lyrics.lines.map { it.startMs }).containsExactly(10_000L, 80_000L).inOrder()
        assertThat(lyrics.lines.map { it.text }).containsExactly("Chorus", "Chorus")
    }

    @Test
    fun `applies offset tag`() {
        val lyrics = LrcParser.parse("[offset:+500]\n[00:10.00]Shifted")!!
        assertThat(lyrics.offsetMs).isEqualTo(500L)
        assertThat(lyrics.lines.single().startMs).isEqualTo(10_500L)
    }

    @Test
    fun `merges translation with the same timestamp`() {
        val lyrics = LrcParser.parse(
            """
            [00:05.00]Hello
            [00:05.00]Привет
            """.trimIndent(),
        )!!
        assertThat(lyrics.lines).hasSize(1)
        assertThat(lyrics.lines.single().text).isEqualTo("Hello")
        assertThat(lyrics.lines.single().translation).isEqualTo("Привет")
    }

    @Test
    fun `text without timestamps becomes plain lyrics`() {
        val lyrics = LrcParser.parse("[ar:Someone]\nJust a line\nAnother line")!!
        assertThat(lyrics.synced).isFalse()
        assertThat(lyrics.plainText).isEqualTo("Just a line\nAnother line")
        assertThat(lyrics.lines).isEmpty()
    }

    @Test
    fun `malformed timestamps do not crash`() {
        val lyrics = LrcParser.parse("[99:xx.00]Broken\n[00:01.00]Fine\n[]bad")!!
        assertThat(lyrics.synced).isTrue()
        assertThat(lyrics.lines.map { it.text }).contains("Fine")
    }

    @Test
    fun `empty input returns null`() {
        assertThat(LrcParser.parse("   ")).isNull()
    }

    @Test
    fun `keeps source`() {
        val lyrics = LrcParser.parse("[00:01.00]A", LyricsSource.EMBEDDED)!!
        assertThat(lyrics.source).isEqualTo(LyricsSource.EMBEDDED)
    }

    @Test
    fun `strips enhanced word timestamps`() {
        val lyrics = LrcParser.parse("[00:01.00]<00:01.20>Hello <00:01.80>world")!!
        assertThat(lyrics.lines.single().text).isEqualTo("Hello world")
    }
}
