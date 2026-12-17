package dev.tyrknay.moss.core.model

enum class AppTheme { SYSTEM, DARK, LIGHT }

enum class AppLanguage(val tag: String) { SYSTEM(""), RU("ru"), EN("en") }

/** Stream quality requested from the server. ORIGINAL never transcode. */
enum class StreamQuality(val labelKey: String, val maxBitRate: Int?, val format: String?) {
    ORIGINAL("original", null, null),
    HIGH("high", 320, null),
    MEDIUM("medium", 192, null),
    LOW("low", 128, null),
}

enum class DownloadQuality(val labelKey: String, val maxBitRate: Int?, val format: String?) {
    ORIGINAL("original", null, null),
    OPUS_128("opus", 128, "opus"),
    AAC_128("aac", 128, "aac"),
}

data class AppSettings(
    val theme: AppTheme = AppTheme.DARK,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val streamQuality: StreamQuality = StreamQuality.ORIGINAL,
    val downloadQuality: DownloadQuality = DownloadQuality.ORIGINAL,
    val cacheLimitBytes: Long = 2L * 1024 * 1024 * 1024,
    val wifiOnlyDownloads: Boolean = true,
    val scrobbleEnabled: Boolean = true,
    val replayGainEnabled: Boolean = true,
    val lyricsOffsetMs: Long = 0,
    val downloadConcurrency: Int = 3,
    val updateFeedUrl: String = "",
    val precacheEnabled: Boolean = true,
    val crossfadeSeconds: Int = 0,
)
