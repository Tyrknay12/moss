package dev.tyrknay.moss.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.data.repository.AuthRepository
import dev.tyrknay.moss.core.data.repository.AuthState
import dev.tyrknay.moss.core.data.update.UpdateRepository
import dev.tyrknay.moss.core.data.update.UpdateState
import dev.tyrknay.moss.core.model.AppLanguage
import dev.tyrknay.moss.core.model.AppSettings
import dev.tyrknay.moss.core.model.AppTheme
import dev.tyrknay.moss.core.model.DownloadQuality
import dev.tyrknay.moss.core.model.StreamQuality
import dev.tyrknay.moss.core.playback.StreamCache
import dev.tyrknay.moss.core.playback.precache.PrecacheScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val downloadRepository: DownloadRepository,
    private val streamCache: StreamCache,
    private val updateRepository: UpdateRepository,
    private val precacheScheduler: PrecacheScheduler,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val authState: StateFlow<AuthState> = authRepository.state

    val downloadedCount: StateFlow<Int> = downloadRepository.observeDownloadedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val downloadedBytes: StateFlow<Long> = downloadRepository.observeTotalBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val updateState: StateFlow<UpdateState> = updateRepository.state
    val currentVersionName: String = updateRepository.currentVersionName()

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    init {
        refreshCacheSize()
    }

    fun refreshCacheSize() {
        viewModelScope.launch { _cacheBytes.value = streamCache.sizeBytes() }
    }

    fun setTheme(theme: AppTheme) = viewModelScope.launch { settingsRepository.setTheme(theme) }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }

    fun setLanguage(language: AppLanguage) = viewModelScope.launch { settingsRepository.setLanguage(language) }

    fun setStreamQuality(quality: StreamQuality) = viewModelScope.launch { settingsRepository.setStreamQuality(quality) }

    fun setDownloadQuality(quality: DownloadQuality) = viewModelScope.launch { settingsRepository.setDownloadQuality(quality) }

    fun setCacheLimit(bytes: Long) = viewModelScope.launch { settingsRepository.setCacheLimit(bytes) }

    fun setWifiOnly(enabled: Boolean) = viewModelScope.launch { settingsRepository.setWifiOnlyDownloads(enabled) }

    fun setScrobble(enabled: Boolean) = viewModelScope.launch { settingsRepository.setScrobbleEnabled(enabled) }

    fun setCrossfadeSeconds(seconds: Int) = viewModelScope.launch { settingsRepository.setCrossfadeSeconds(seconds) }

    fun setPrecacheEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setPrecacheEnabled(enabled) }

    fun precacheNow() = precacheScheduler.runNow(settings.value.wifiOnlyDownloads)

    fun setReplayGain(enabled: Boolean) = viewModelScope.launch { settingsRepository.setReplayGainEnabled(enabled) }

    fun clearCache() {
        viewModelScope.launch {
            streamCache.clear()
            _cacheBytes.value = streamCache.sizeBytes()
        }
    }

    fun removeAllDownloads() = viewModelScope.launch { downloadRepository.removeAll() }

    fun logout() = viewModelScope.launch { authRepository.logout() }

    fun checkForUpdates() = viewModelScope.launch { updateRepository.check() }

    fun downloadUpdate() {
        val available = updateState.value as? UpdateState.Available ?: return
        updateRepository.download(available.info)
    }

    fun cancelUpdate() = updateRepository.cancelDownload()

    fun resetUpdate() = updateRepository.reset()

    fun setUpdateFeedUrl(url: String) = viewModelScope.launch { settingsRepository.setUpdateFeedUrl(url) }

    fun exportSettings(): String = SettingsCodec.encode(settings.value)

    fun importSettings(text: String): Boolean {
        val imported = SettingsCodec.decode(text) ?: return false
        viewModelScope.launch {
            settingsRepository.setTheme(imported.theme)
            settingsRepository.setDynamicColor(imported.dynamicColor)
            settingsRepository.setLanguage(imported.language)
            settingsRepository.setStreamQuality(imported.streamQuality)
            settingsRepository.setDownloadQuality(imported.downloadQuality)
            settingsRepository.setCacheLimit(imported.cacheLimitBytes)
            settingsRepository.setWifiOnlyDownloads(imported.wifiOnlyDownloads)
            settingsRepository.setScrobbleEnabled(imported.scrobbleEnabled)
            settingsRepository.setReplayGainEnabled(imported.replayGainEnabled)
            settingsRepository.setLyricsOffset(imported.lyricsOffsetMs)
            settingsRepository.setPrecacheEnabled(imported.precacheEnabled)
            settingsRepository.setCrossfadeSeconds(imported.crossfadeSeconds)
        }
        return true
    }
}
