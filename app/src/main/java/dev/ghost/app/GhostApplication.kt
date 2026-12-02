package dev.ghost.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import dev.ghost.app.InstanceEventNotifier
import javax.inject.Inject

@HiltAndroidApp
class GhostApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var instanceEventNotifier: InstanceEventNotifier

    override fun onCreate() {
        super.onCreate()
        instanceEventNotifier.start()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()
}
