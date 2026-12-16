package dev.tyrknay.moss.core.model

/**
 * Lyrics are always sourced from the configured Navidrome server.
 * [lines] are sorted by [LyricLine.startMs]; unsynced lyrics have no timestamps.
 */
data class Lyrics(
    val synced: Boolean,
    val lines: List<LyricLine>,
    val plainText: String?,
    val offsetMs: Long,
    val source: LyricsSource,
    val language: String? = null,
) {
    val isEmpty: Boolean get() = lines.isEmpty() && plainText.isNullOrBlank()
}

data class LyricLine(
    val startMs: Long,
    val text: String,
    val endMs: Long? = null,
    /** Optional translation shown under the original line. */
    val translation: String? = null,
)

enum class LyricsSource { OPEN_SUBSONIC, SUBSONIC, EMBEDDED }
