package dev.tyrknay.moss.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Transparent streaming cache for ExoPlayer. The size limit is read once at first
 * use; changing it in settings takes effect after the app is restarted, because
 * SimpleCache evictors cannot be resized while the cache is open.
 */
@OptIn(UnstableApi::class)
@Singleton
class StreamCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val lock = Any()

    @Volatile
    private var cache: SimpleCache? = null

    fun get(): SimpleCache = cache ?: synchronized(lock) {
        cache ?: create().also { cache = it }
    }

    private fun create(): SimpleCache {
        val dir = File(context.cacheDir, CACHE_DIR)
        val limit = settings.cacheLimitBytesSync()
        return try {
            SimpleCache(dir, LeastRecentlyUsedCacheEvictor(limit), StandaloneDatabaseProvider(context))
        } catch (e: Exception) {
            Timber.w(e, "Stream cache is corrupt, recreating")
            dir.deleteRecursively()
            SimpleCache(dir, LeastRecentlyUsedCacheEvictor(limit), StandaloneDatabaseProvider(context))
        }
    }

    /** Best effort: true when the cache holds at least part of the stream. */
    fun isCached(url: String): Boolean = runCatching {
        get().getCachedBytes(url, 0, Long.MAX_VALUE) > 0
    }.getOrDefault(false)

    fun sizeBytes(): Long = cache?.cacheSpace ?: 0L

    suspend fun clear() = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val current = get()
        current.keys.toList().forEach { key -> runCatching { current.removeResource(key) } }
    }

    private companion object {
        const val CACHE_DIR = "media_cache"
    }
}
