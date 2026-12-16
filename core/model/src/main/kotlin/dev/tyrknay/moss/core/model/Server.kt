package dev.tyrknay.moss.core.model

/**
 * Capabilities reported by the server. Feature flags are derived from
 * [extensions] (OpenSubsonic extension names) and are never assumed.
 */
data class ServerInfo(
    val apiVersion: String,
    val serverVersion: String?,
    val serverType: String?,
    val openSubsonic: Boolean,
    val extensions: Set<String>,
) {
    val supportsSongLyrics: Boolean get() = OpenSubsonicExtension.SONG_LYRICS in extensions
    val supportsApiKeyAuth: Boolean get() = OpenSubsonicExtension.API_KEY_AUTH in extensions
    val supportsFormPost: Boolean get() = OpenSubsonicExtension.FORM_POST in extensions
    val supportsPlaybackReport: Boolean get() = OpenSubsonicExtension.PLAYBACK_REPORT in extensions
}

object OpenSubsonicExtension {
    const val API_KEY_AUTH = "apiKeyAuthentication"
    const val FORM_POST = "formPost"
    const val SONG_LYRICS = "songLyrics"
    const val PLAYBACK_REPORT = "playbackReport"
    const val INDEX_BASED_QUEUE = "indexBasedQueue"
    const val TRANSCODING = "transcoding"
}

data class ScanStatus(
    val scanning: Boolean,
    val count: Long,
)

data class UserInfo(
    val username: String,
    val adminRole: Boolean,
    val scrobblingEnabled: Boolean,
)

data class PlayQueue(
    val songs: List<Song>,
    val currentId: String?,
    val positionMs: Long,
    val changedAt: String?,
)

enum class AuthMode { TOKEN, API_KEY }

data class ConnectionProfile(
    val serverUrl: String,
    val username: String,
    val authMode: AuthMode,
)
