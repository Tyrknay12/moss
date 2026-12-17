package dev.tyrknay.moss.core.network.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tyrknay.moss.core.network.SubsonicAuthInterceptor
import dev.tyrknay.moss.core.network.SubsonicSessionStore
import dev.tyrknay.moss.core.network.RetryOnTimeoutInterceptor
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.net.Proxy
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(sessionStore: SubsonicSessionStore): OkHttpClient =
        OkHttpClient.Builder()
            // A tethering/VPN app can install an HTTP proxy that rejects CONNECT.
            .proxy(Proxy.NO_PROXY)
            .addInterceptor(SubsonicAuthInterceptor(sessionStore))
            .addInterceptor(RetryOnTimeoutInterceptor())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
}
