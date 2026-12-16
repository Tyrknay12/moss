package dev.tyrknay.moss.core.data.lyrics

import dev.tyrknay.moss.core.model.LyricLine
import dev.tyrknay.moss.core.model.Lyrics
import dev.tyrknay.moss.core.model.LyricsSource

/**
 * Tolerant LRC parser.
 * - several timestamps per line are expanded into several lines
 * - `[offset:±ms]` shifts all timestamps (positive = later)
 * - two lines with the same timestamp are treated as original + translation
 * - malformed timestamps are ignored instead of crashing
 * - text without timestamps becomes unsynced plain lyrics
 */
object LrcParser {

    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val metaTag = Regex("""^\[(ar|ti|al|by|re|ve|length|lang|tool|kana|romaji):.*]$""", RegexOption.IGNORE_CASE)
    private val wordTag = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")

    fun parse(raw: String, source: LyricsSource = LyricsSource.SUBSONIC): Lyrics? {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        if (text.isBlank()) return null
        val offsetMs = offsetTag.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L

        val entries = mutableListOf<Pair<Long, String>>()
        var sawTimestamp = false

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.replace(wordTag, "")
            val stamps = timeTag.findAll(line).mapNotNull { match -> match.toMillis() }.toList()
            if (stamps.isEmpty()) return@forEach
            sawTimestamp = true
            val content = timeTag.replace(line, "").trim()
            stamps.forEach { stamp -> entries += (stamp + offsetMs) to content }
        }

        if (!sawTimestamp) {
            return Lyrics(
                synced = false,
                lines = emptyList(),
                plainText = text.lines().filterNot { metaTag.matches(it.trim()) }.joinToString("\n").trim(),
                offsetMs = offsetMs,
                source = source,
            )
        }

        val grouped = entries
            .filter { (_, value) -> value.isNotBlank() }
            .sortedBy { it.first }
            .groupBy({ it.first }, { it.second })

        val lines = grouped.map { (start, texts) ->
            val distinct = texts.distinct()
            LyricLine(
                startMs = start,
                text = distinct.first(),
                translation = distinct.getOrNull(1),
            )
        }
        return Lyrics(
            synced = true,
            lines = lines,
            plainText = null,
            offsetMs = offsetMs,
            source = source,
        )
    }

    private fun MatchResult.toMillis(): Long? {
        val minutes = groupValues[1].toLongOrNull() ?: return null
        val seconds = groupValues[2].toLongOrNull() ?: return null
        val fraction = groupValues[3]
        val fractionMs = when (fraction.length) {
            0 -> 0L
            1 -> fraction.toLong() * 100
            2 -> fraction.toLong() * 10
            else -> fraction.take(3).toLong()
        }
        return (minutes * 60 + seconds) * 1000 + fractionMs
    }
}
