package dev.tyrknay.moss.core.data.repository

import dev.tyrknay.moss.core.data.security.CredentialStore
import dev.tyrknay.moss.core.data.security.StoredCredentials
import dev.tyrknay.moss.core.model.AuthMode
import dev.tyrknay.moss.core.model.ConnectionProfile
import dev.tyrknay.moss.core.model.ServerInfo
import dev.tyrknay.moss.core.network.PrivateAddressGuard
import dev.tyrknay.moss.core.network.SubsonicApi
import dev.tyrknay.moss.core.network.SubsonicError
import dev.tyrknay.moss.core.network.SubsonicException
import dev.tyrknay.moss.core.network.SubsonicSession
import dev.tyrknay.moss.core.network.SubsonicSessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AuthState {
    data object Restoring : AuthState
    data object LoggedOut : AuthState
    data class LoggedIn(
        val profile: ConnectionProfile,
        val serverInfo: ServerInfo?,
        val offline: Boolean,
    ) : AuthState
}

@Singleton
class AuthRepository @Inject constructor(
    private val api: SubsonicApi,
    private val sessionStore: SubsonicSessionStore,
    private val credentialStore: CredentialStore,
) {

    private val _state = MutableStateFlow<AuthState>(AuthState.Restoring)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    suspend fun restore() {
        val stored = credentialStore.load()
        if (stored == null) {
            _state.value = AuthState.LoggedOut
            return
        }
        val url = stored.serverUrl.toHttpUrlOrNull()
        if (url == null || PrivateAddressGuard.validate(url) != null) {
            credentialStore.clear()
            _state.value = AuthState.LoggedOut
            return
        }
        val cachedInfo = stored.toServerInfo()
        sessionStore.session = SubsonicSession(
            serverUrl = url,
            username = stored.username,
            secret = stored.secret,
            authMode = stored.authMode,
            serverInfo = cachedInfo,
        )
        val freshInfo = cachedInfo != null &&
            System.currentTimeMillis() - stored.serverInfoFetchedAt < SERVER_INFO_TTL_MS
        if (freshInfo) {
            _state.value = AuthState.LoggedIn(
                profile = ConnectionProfile(stored.serverUrl, stored.username, stored.authMode),
                serverInfo = cachedInfo,
                offline = false,
            )
            return
        }
        _state.value = AuthState.LoggedIn(
            profile = ConnectionProfile(stored.serverUrl, stored.username, stored.authMode),
            serverInfo = cachedInfo,
            offline = true,
        )
        // Refresh capabilities in the background; failure keeps the cached session usable offline.
        try {
            val info = fetchServerInfo()
            sessionStore.session = sessionStore.requireSession().copy(serverInfo = info)
            credentialStore.save(stored.withServerInfo(info))
            _state.value = AuthState.LoggedIn(
                profile = ConnectionProfile(stored.serverUrl, stored.username, stored.authMode),
                serverInfo = info,
                offline = false,
            )
        } catch (e: SubsonicException) {
            Timber.i("Server unavailable during restore: %s", e.code)
            if (e.code == SubsonicError.WRONG_CREDENTIALS) {
                credentialStore.clear()
                sessionStore.clear()
                _state.value = AuthState.LoggedOut
            }
        }
    }

    suspend fun login(
        rawServerUrl: String,
        username: String,
        secret: String,
        authMode: AuthMode,
    ): Result<ServerInfo> {
        val url = normalizeServerUrl(rawServerUrl)
            ?: return Result.failure(SubsonicException(0, "Invalid server URL"))
        PrivateAddressGuard.validate(url)?.let { message ->
            return Result.failure(SubsonicException(0, message))
        }
        val normalizedSecret = if (authMode == AuthMode.API_KEY) secret.trim() else secret
        val session = SubsonicSession(url, username.trim(), normalizedSecret, authMode)
        sessionStore.session = session
        return try {
            val info = fetchServerInfo()
            sessionStore.session = session.copy(serverInfo = info)
            val stored = StoredCredentials(
                serverUrl = url.toString().trimEnd('/'),
                username = username.trim(),
                secret = normalizedSecret,
                authMode = authMode,
                apiVersion = info.apiVersion,
                serverVersion = info.serverVersion,
                serverType = info.serverType,
                openSubsonic = info.openSubsonic,
                extensions = info.extensions.toList(),
                serverInfoFetchedAt = System.currentTimeMillis(),
            )
            credentialStore.save(stored)
            _state.value = AuthState.LoggedIn(
                profile = ConnectionProfile(stored.serverUrl, stored.username, authMode),
                serverInfo = info,
                offline = false,
            )
            Result.success(info)
        } catch (e: SubsonicException) {
            sessionStore.clear()
            Result.failure(e)
        } catch (e: Exception) {
            sessionStore.clear()
            Result.failure(SubsonicException(-2, e.message ?: "Login failed", e))
        }
    }

    suspend fun logout() {
        credentialStore.clear()
        sessionStore.clear()
        _state.value = AuthState.LoggedOut
    }

    suspend fun refreshServerInfo(): ServerInfo? = try {
        val info = fetchServerInfo()
        sessionStore.session?.let { session ->
            sessionStore.session = session.copy(serverInfo = info)
            credentialStore.load()?.let { stored ->
                credentialStore.save(stored.withServerInfo(info))
            }
        }
        info
    } catch (e: SubsonicException) {
        Timber.i("Server info refresh failed: %s", e.code)
        null
    }

    private suspend fun fetchServerInfo(): ServerInfo {
        val ping = api.ping()
        val extensions = try {
            api.getOpenSubsonicExtensions()
        } catch (e: SubsonicException) {
            // Older servers do not implement the extension endpoint; that is fine.
            emptySet()
        }
        return ping.copy(extensions = extensions)
    }

    companion object {
        private const val SERVER_INFO_TTL_MS = 6L * 60 * 60 * 1000

        fun normalizeServerUrl(raw: String): okhttp3.HttpUrl? {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val withScheme = if (trimmed.contains("://")) {
                trimmed
            } else {
                val hostPort = trimmed.substringBefore('/')
                val host = if (hostPort.startsWith("[")) {
                    hostPort.substringAfter('[').substringBefore(']')
                } else {
                    hostPort.substringBefore(':')
                }
                val scheme = if (PrivateAddressGuard.isPrivateHost(host)) "http" else "https"
                "$scheme://$trimmed"
            }
            return withScheme.toHttpUrlOrNull()
        }
    }
}

private fun StoredCredentials.withServerInfo(info: ServerInfo): StoredCredentials = copy(
    apiVersion = info.apiVersion,
    serverVersion = info.serverVersion,
    serverType = info.serverType,
    openSubsonic = info.openSubsonic,
    extensions = info.extensions.toList(),
    serverInfoFetchedAt = System.currentTimeMillis(),
)

private fun StoredCredentials.toServerInfo(): ServerInfo? {
    val version = apiVersion ?: return null
    return ServerInfo(
        apiVersion = version,
        serverVersion = serverVersion,
        serverType = serverType,
        openSubsonic = openSubsonic,
        extensions = extensions.toSet(),
    )
}
