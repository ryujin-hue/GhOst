package dev.ghost.engine

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class EngineModule {

    /**
     * Titik sambungan enjin. Tukar pengikatan ini kepada adapter enjin sebenar
     * (contoh: BlackBoxVirtualEngine) apabila modul enjin/vendor.
     */
    @Binds
    @Singleton
    abstract fun bindVirtualEngine(engine: UnavailableVirtualEngine): VirtualEngine
}
