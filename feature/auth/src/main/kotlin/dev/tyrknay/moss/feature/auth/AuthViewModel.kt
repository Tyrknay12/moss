package dev.tyrknay.moss.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.repository.AuthRepository
import dev.tyrknay.moss.core.model.AuthMode
import dev.tyrknay.moss.core.network.SubsonicError
import dev.tyrknay.moss.core.network.SubsonicException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthError {
    INVALID_URL,
    CLEARTEXT,
    WRONG_CREDENTIALS,
    INVALID_API_KEY,
    AUTH_UNSUPPORTED,
    UNREACHABLE,
    SERVER,
    UNKNOWN,
}

data class AuthUiState(
    val serverUrl: String = "",
    val username: String = "",
    val secret: String = "",
    val authMode: AuthMode = AuthMode.TOKEN,
    val secretVisible: Boolean = false,
    val loading: Boolean = false,
    val error: AuthError? = null,
) {
    val canSubmit: Boolean
        get() = serverUrl.isNotBlank() && secret.isNotBlank() && !loading &&
            (authMode == AuthMode.API_KEY || username.isNotBlank())
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun onServerUrlChange(value: String) = _state.update { it.copy(serverUrl = value, error = null) }

    fun onUsernameChange(value: String) = _state.update { it.copy(username = value, error = null) }

    fun onSecretChange(value: String) = _state.update { it.copy(secret = value, error = null) }

    fun onAuthModeChange(mode: AuthMode) = _state.update { it.copy(authMode = mode, error = null) }

    fun toggleSecretVisible() = _state.update { it.copy(secretVisible = !it.secretVisible) }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) {
            if (current.serverUrl.isBlank()) _state.update { it.copy(error = AuthError.INVALID_URL) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = authRepository.login(
                rawServerUrl = current.serverUrl,
                username = if (current.authMode == AuthMode.API_KEY) "" else current.username,
                secret = current.secret,
                authMode = current.authMode,
            )
            _state.update {
                it.copy(loading = false, error = result.exceptionOrNull()?.toAuthError())
            }
        }
    }
}

internal fun Throwable.toAuthError(): AuthError = when (this) {
    is SubsonicException -> when (code) {
        SubsonicError.WRONG_CREDENTIALS -> AuthError.WRONG_CREDENTIALS
        SubsonicError.TOKEN_AUTH_UNSUPPORTED,
        SubsonicError.AUTH_MECHANISM_UNSUPPORTED,
        SubsonicError.CONFLICTING_AUTH -> AuthError.AUTH_UNSUPPORTED
        44 -> AuthError.INVALID_API_KEY
        SubsonicError.NOT_AUTHORIZED -> AuthError.SERVER
        SubsonicError.NETWORK -> AuthError.UNREACHABLE
        SubsonicError.INVALID_RESPONSE, SubsonicError.HTTP -> AuthError.SERVER
        0 -> if (message?.contains("Cleartext", ignoreCase = true) == true) AuthError.CLEARTEXT else AuthError.INVALID_URL
        else -> AuthError.UNKNOWN
    }
    else -> AuthError.UNKNOWN
}
