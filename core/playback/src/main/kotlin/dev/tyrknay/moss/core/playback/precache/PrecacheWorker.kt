package dev.tyrknay.moss.core.playback.precache

import android.content.Context
import androidx.core.net.toUri
import androidx.annotation.OptIn
import androidx.hilt.work.HiltWorker
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.network.SubsonicApi
import dev.tyrknay.moss.core.playback.StreamCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import timber.log.Timber

/**
 * Warms the streaming cache with tracks the user actually listens to, so
 * frequent favourites start instantly and work offline.
 */
@OptIn(UnstableApi::class)
@HiltWorker
class PrecacheWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val db: MossDatabase,
    private val streamCache: StreamCache,
    private val api: SubsonicApi,
    private val settings: SettingsRepository,
    private val client: OkHttpClient,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val appSettings = settings.settings.first()
        if (!appSettings.precacheEnabled) return@withContext Result.success()
        val songs = db.songDao().mostPlayedOrStarred(LIMIT)
        if (songs.isEmpty()) return@withContext Result.success()

        val cache = streamCache.get()
        if (cache.cacheSpace > appSettings.cacheLimitBytes * 0.8f) {
            Timber.i("Precache skipped: cache is nearly full")
            return@withContext Result.success()
        }

        for (song in songs) {
            if (isStopped) return@withContext Result.retry()
            val url = api.streamUrl(
                song.id,
                appSettings.streamQuality.maxBitRate,
                appSettings.streamQuality.format,
            )
            if (cache.getCachedBytes(url, 0, Long.MAX_VALUE) > 0) continue
            val dataSource = CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(OkHttpDataSource.Factory(client))
                .createDataSource()
            runCatching {
                CacheWriter(dataSource, DataSpec(url.toUri()), null, null).cache()
            }.onFailure { Timber.i(it, "Precache failed for %s", song.id) }
            runCatching { dataSource.close() }
        }
        Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "moss-precache"
        const val ONCE_NAME = "moss-precache-once"
        const val LIMIT = 40
    }
}
