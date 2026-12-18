package dev.tyrknay.moss

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.connectivity.ConnectivityObserver
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.repository.AuthRepository
import dev.tyrknay.moss.core.data.repository.AuthState
import dev.tyrknay.moss.core.data.update.UpdateInfo
import dev.tyrknay.moss.core.data.update.UpdateRepository
import dev.tyrknay.moss.core.playback.precache.PrecacheScheduler
import dev.tyrknay.moss.core.data.update.UpdateState
import dev.tyrknay.moss.core.model.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    connectivityObserver: ConnectivityObserver,
    updateRepository: UpdateRepository,
    precacheScheduler: PrecacheScheduler,
) : ViewModel() {

    val authState: StateFlow<AuthState> = authRepository.state

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline
        .stateIn(viewModelScope, SharingStarted.Eagerly, connectivityObserver.isCurrentlyOnline())

    val updateState: StateFlow<UpdateState> = updateRepository.state

    private val postponedUpdate = MutableStateFlow(false)

    val availableUpdate: StateFlow<UpdateInfo?> = combine(updateRepository.state, postponedUpdate) { state, postponed ->
        if (postponed) {
            null
        } else {
            when (state) {
                is UpdateState.Available -> state.info
                is UpdateState.ReadyToInstall -> state.info
                else -> null
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val readyToInstall: StateFlow<UpdateState.ReadyToInstall?> = combine(
        updateRepository.state,
        postponedUpdate,
    ) { state, postponed ->
        (state as? UpdateState.ReadyToInstall)?.takeUnless { postponed }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun postponeUpdate() {
        postponedUpdate.value = true
    }

    fun shouldRequestNotificationPermission(): Boolean =
        !settingsRepository.wasNotificationPermissionAsked()

    fun onNotificationPermissionRequested() =
        settingsRepository.markNotificationPermissionAsked()

    init {
        viewModelScope.launch {
            settingsRepository.settings
                .map { it.precacheEnabled to it.wifiOnlyDownloads }
                .distinctUntilChanged()
                .collect { (enabled, wifiOnly) ->
                    if (enabled) precacheScheduler.schedule(wifiOnly) else precacheScheduler.cancel()
                }
        }
        viewModelScope.launch {
            authRepository.restore()
            val settings = settingsRepository.settings.first()
            val stale = System.currentTimeMillis() - settingsRepository.lastUpdateCheckAt() > UPDATE_CHECK_INTERVAL_MS
            if (settings.updateFeedUrl.isNotBlank() && stale) {
                val result = updateRepository.check()
                if (result is UpdateState.Available) {
                    updateRepository.download(result.info)
                }
            }
        }
    }

    private companion object {
        const val UPDATE_CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000
    }
}
