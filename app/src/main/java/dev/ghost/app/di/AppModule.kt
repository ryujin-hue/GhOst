package dev.ghost.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.ghost.core.database.GhostDatabase
import dev.ghost.core.database.dao.AppInfoDao
import dev.ghost.core.database.dao.InstanceDao
import dev.ghost.core.database.dao.LiveViewSessionDao
import dev.ghost.core.database.dao.NotificationEventDao
import dev.ghost.core.database.dao.WebhookConfigDao
import dev.ghost.core.network.HttpClientFactory
import dev.ghost.core.util.AppDispatchers
import dev.ghost.core.util.DefaultAppDispatchers
import dev.ghost.core.util.SystemTimeProvider
import dev.ghost.core.util.TimeProvider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GhostDatabase =
        Room.databaseBuilder(context, GhostDatabase::class.java, GhostDatabase.NAME)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideInstanceDao(database: GhostDatabase): InstanceDao = database.instanceDao()

    @Provides
    fun provideAppInfoDao(database: GhostDatabase): AppInfoDao = database.appInfoDao()

    @Provides
    fun provideNotificationEventDao(database: GhostDatabase): NotificationEventDao =
        database.notificationEventDao()

    @Provides
    fun provideWebhookConfigDao(database: GhostDatabase): WebhookConfigDao =
        database.webhookConfigDao()

    @Provides
    fun provideLiveViewSessionDao(database: GhostDatabase): LiveViewSessionDao =
        database.liveViewSessionDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile("ghost_settings")
        }

    @Provides
    @Singleton
    fun provideHttpClientFactory(): HttpClientFactory = HttpClientFactory()

    @Provides
    @Singleton
    fun provideTimeProvider(): TimeProvider = SystemTimeProvider

    @Provides
    @Singleton
    fun provideAppDispatchers(): AppDispatchers = DefaultAppDispatchers()
}
