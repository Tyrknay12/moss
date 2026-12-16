package dev.tyrknay.moss.core.network

import dev.tyrknay.moss.core.model.AuthMode
import dev.tyrknay.moss.core.model.ServerInfo
import okhttp3.HttpUrl
import javax.inject.Inject
import javax.inject.Singleton

data class SubsonicSession(
    val serverUrl: HttpUrl,
    val username: String,
    /** Password for token auth, API key for api-key auth. Never logged. */
    val secret: String,
    val authMode: AuthMode,
    val serverInfo: ServerInfo? = null,
)

/** Holds the active session for the process; replaced atomically on login/logout. */
@Singleton
class SubsonicSessionStore @Inject constructor() {
    @Volatile
    var session: SubsonicSession? = null

    fun requireSession(): SubsonicSession =
        session ?: throw SubsonicException(SubsonicError.NOT_CONFIGURED, "No server configured")

    fun clear() {
        session = null
    }
}
