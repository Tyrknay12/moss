package dev.tyrknay.moss.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.tyrknay.moss.core.model.AppLanguage
import dev.tyrknay.moss.core.model.AppSettings
import dev.tyrknay.moss.core.model.AppTheme
import dev.tyrknay.moss.core.model.DownloadQuality
import dev.tyrknay.moss.core.model.StreamQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore("moss_settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {

    private val dataStore = context.settingsDataStore
    private val fastPrefs = context.getSharedPreferences("moss_fast", Context.MODE_PRIVATE)

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val language = stringPreferencesKey("language")
        val streamQuality = stringPreferencesKey("stream_quality")
        val downloadQuality = stringPreferencesKey("download_quality")
        val cacheLimit = longPreferencesKey("cache_limit")
        val wifiOnly = booleanPreferencesKey("wifi_only_downloads")
        val scrobble = booleanPreferencesKey("scrobble")
        val replayGain = booleanPreferencesKey("replay_gain")
        val lyricsOffset = longPreferencesKey("lyrics_offset")
        val downloadConcurrency = intPreferencesKey("download_concurrency")
        val updateFeedUrl = stringPreferencesKey("update_feed_url")
        val precache = booleanPreferencesKey("precache_enabled")
        val crossfade = intPreferencesKey("crossfade_seconds")
    }

    val settings: Flow<AppSettings> = dataStore.data
        .catch { error -> if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error }
        .map { prefs ->
            AppSettings(
                theme = prefs[Keys.theme].enumOr(AppTheme.DARK),
                dynamicColor = prefs[Keys.dynamicColor] ?: false,
                language = prefs[Keys.language].enumOr(AppLanguage.SYSTEM),
                streamQuality = prefs[Keys.streamQuality].enumOr(StreamQuality.ORIGINAL),
                downloadQuality = prefs[Keys.downloadQuality].enumOr(DownloadQuality.ORIGINAL),
                cacheLimitBytes = prefs[Keys.cacheLimit] ?: (2L * 1024 * 1024 * 1024),
                wifiOnlyDownloads = prefs[Keys.wifiOnly] ?: true,
                scrobbleEnabled = prefs[Keys.scrobble] ?: true,
                replayGainEnabled = prefs[Keys.replayGain] ?: true,
                lyricsOffsetMs = prefs[Keys.lyricsOffset] ?: 0L,
                downloadConcurrency = prefs[Keys.downloadConcurrency] ?: 3,
                updateFeedUrl = prefs[Keys.updateFeedUrl].orEmpty(),
                precacheEnabled = prefs[Keys.precache] ?: true,
                crossfadeSeconds = prefs[Keys.crossfade] ?: 0,
            )
        }

    suspend fun setTheme(theme: AppTheme) = put { it[Keys.theme] = theme.name }

    suspend fun setDynamicColor(enabled: Boolean) = put { it[Keys.dynamicColor] = enabled }

    suspend fun setLanguage(language: AppLanguage) = put { it[Keys.language] = language.name }

    suspend fun setStreamQuality(quality: StreamQuality) = put { it[Keys.streamQuality] = quality.name }

    suspend fun setDownloadQuality(quality: DownloadQuality) = put { it[Keys.downloadQuality] = quality.name }

    suspend fun setCacheLimit(bytes: Long) {
        // Mirror for the playback cache, which needs the limit synchronously.
        fastPrefs.edit().putLong(KEY_CACHE_LIMIT, bytes).apply()
        put { it[Keys.cacheLimit] = bytes }
    }

    fun cacheLimitBytesSync(): Long = fastPrefs.getLong(KEY_CACHE_LIMIT, DEFAULT_CACHE_LIMIT)

    fun lastUpdateCheckAt(): Long = fastPrefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun wasNotificationPermissionAsked(): Boolean = fastPrefs.getBoolean(KEY_NOTIFICATION_ASKED, false)

    fun markNotificationPermissionAsked() {
        fastPrefs.edit().putBoolean(KEY_NOTIFICATION_ASKED, true).apply()
    }

    fun markUpdateChecked(now: Long = System.currentTimeMillis()) {
        fastPrefs.edit().putLong(KEY_LAST_UPDATE_CHECK, now).apply()
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) = put { it[Keys.wifiOnly] = enabled }

    suspend fun setScrobbleEnabled(enabled: Boolean) = put { it[Keys.scrobble] = enabled }

    suspend fun setReplayGainEnabled(enabled: Boolean) = put { it[Keys.replayGain] = enabled }

    suspend fun setLyricsOffset(offsetMs: Long) = put { it[Keys.lyricsOffset] = offsetMs }

    suspend fun setPrecacheEnabled(enabled: Boolean) = put { it[Keys.precache] = enabled }

    suspend fun setCrossfadeSeconds(seconds: Int) = put { it[Keys.crossfade] = seconds }

    suspend fun setUpdateFeedUrl(url: String) = put { it[Keys.updateFeedUrl] = url.trim() }

    private suspend fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit { prefs -> block(prefs) }
    }
}

private const val KEY_CACHE_LIMIT = "cache_limit_bytes"
private const val KEY_LAST_UPDATE_CHECK = "last_update_check_at"
private const val KEY_NOTIFICATION_ASKED = "notification_permission_asked"
private const val DEFAULT_CACHE_LIMIT = 2L * 1024 * 1024 * 1024

private inline fun <reified T : Enum<T>> String?.enumOr(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
