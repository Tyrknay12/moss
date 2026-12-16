package dev.tyrknay.moss.core.playback.di

import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tyrknay.moss.core.playback.SubsonicBitmapLoader
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PlaybackModule {

    @OptIn(UnstableApi::class)
    @Provides
    @Singleton
    fun provideBitmapLoader(client: OkHttpClient): BitmapLoader =
        SubsonicBitmapLoader(
            client.newBuilder().readTimeout(90, TimeUnit.SECONDS).build(),
        )
}
