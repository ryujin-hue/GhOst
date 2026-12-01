package dev.ghost.engine

import dev.ghost.core.model.AppInfo
import dev.ghost.core.model.Instance
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Adapter placebo sehingga modul enjin sebenar (BlackBox / VirtualApp)
 * telah/vendor ke dalam repo.
 *
 * Lihat docs/06-engine-evaluation.md untuk matriks keputusan dan senarai
 * titik integrasi yang mesti diimplementasikan.
 */
@Singleton
class UnavailableVirtualEngine @Inject constructor() : VirtualEngine {

    override val name: String = "unavailable"

    override val capabilities: EngineCapabilities = EngineCapabilities(
        supportsCloning = false,
        supportsMultiUser = false,
        supportsGms = false,
        supportsVirtualDisplay = false,
        supportsInputInjection = false,
        maxInstances = 0,
        supportedAbis = emptyList()
    )

    override val events: Flow<EngineEvent> = emptyFlow()

    private fun unavailable(): Result<Nothing> = Result.failure(
        EngineUnavailableException(
            "Modul enjin virtualisasi belum/vendor ke dalam repo. " +
                "Rujuk docs/06-engine-evaluation.md."
        )
    )

    override suspend fun install(app: AppInfo): Result<Unit> = unavailable()

    override suspend fun clone(instance: Instance, app: AppInfo): Result<Instance> = unavailable()

    override suspend fun start(instance: Instance): Result<Unit> = unavailable()

    override suspend fun stop(instance: Instance, force: Boolean): Result<Unit> = unavailable()

    override suspend fun isRunning(instanceId: Long): Boolean = false

    override suspend fun clearCache(instance: Instance): Result<Unit> = unavailable()
}

class EngineUnavailableException(message: String) : IllegalStateException(message)
