package dev.tyrknay.moss.core.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.security.CredentialStore
import dev.tyrknay.moss.core.data.security.EncryptedCredentialStore
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MossDatabase =
        Room.databaseBuilder(context, MossDatabase::class.java, "moss.db")
            .build()

    @Provides
    @Singleton
    fun provideCredentialStore(store: EncryptedCredentialStore): CredentialStore = store
}
