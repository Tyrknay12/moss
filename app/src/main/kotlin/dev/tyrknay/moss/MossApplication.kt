package dev.tyrknay.moss

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import dagger.hilt.android.HiltAndroidApp
import dev.tyrknay.moss.core.data.connectivity.ConnectivityObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.asCoroutineDispatcher
import okhttp3.OkHttpClient
import timber.log.Timber
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class MossApplication : Application(), Configuration.Provider, ImageLoaderFactory {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var connectivityObserver: ConnectivityObserver

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val imageExecutor = Executors.newFixedThreadPool(2)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(): ImageLoader {
        // Cover art can be slow to generate on a small server: allow more time and
        // never hammer it with more than two parallel image requests.
        val imageClient = okHttpClient.newBuilder()
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
        return ImageLoader.Builder(this)
            .okHttpClient(imageClient)
            .dispatcher(imageExecutor.asCoroutineDispatcher())
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // VPN bring-up and Wi-Fi/cellular switches leave dead sockets in the
        // OkHttp pool; dropping them makes the next request reconnect.
        scope.launch {
            connectivityObserver.networkChanges.collect {
                okHttpClient.connectionPool.evictAll()
                okHttpClient.dispatcher.cancelAll()
            }
        }
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }
}
