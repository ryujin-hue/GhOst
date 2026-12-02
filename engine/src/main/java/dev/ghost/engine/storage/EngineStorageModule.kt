package dev.ghost.engine.storage

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object EngineStorageModule {

    @Provides
    @Singleton
    fun provideInstanceStorage(@ApplicationContext context: Context): InstanceStorage =
        InstanceStorage(File(context.filesDir, "instances"))
}
