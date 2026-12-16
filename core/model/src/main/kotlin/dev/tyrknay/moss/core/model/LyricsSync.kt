package dev.tyrknay.moss.core.model

/**
 * Pure sync logic shared by the lyrics screen and unit tests.
 * [userOffsetMs] is added to the playback position (positive = show lyrics later).
 */
object LyricsSync {

    /** Index of the last line that starts at or before the current position, or -1. */
    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long, userOffsetMs: Long = 0L): Int {
        if (lines.isEmpty()) return -1
        val target = positionMs + userOffsetMs
        var low = 0
        var high = lines.size - 1
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= target) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
