package dev.ghost.discord

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.ghost.core.network.HttpClientFactory
import javax.inject.Singleton
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object DiscordModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(factory: HttpClientFactory): OkHttpClient = factory.create()

    @Provides
    @Singleton
    fun provideDiscordSender(client: OkHttpClient): DiscordSender = DiscordSender(client)

    @Provides
    @Singleton
    fun provideDiscordEventFactory(): DiscordEventFactory = DiscordEventFactory()
}
