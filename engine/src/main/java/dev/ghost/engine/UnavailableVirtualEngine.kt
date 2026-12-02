package dev.ghost.engine

import android.os.Build
import dev.ghost.core.model.AppInfo
import dev.ghost.core.model.Instance
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Engine binding used when no virtualization engine has been vendored into the
 * build.
 *
 * Every operation fails with [EngineUnavailableException] so callers and the UI
 * report a precise, actionable error instead of pretending to work. Capabilities
 * are reported truthfully (no cloning, no virtual display, zero instances) so
 * feature gating in the UI is accurate.
 */
@Singleton
class UnavailableVirtualEngine @Inject constructor() : VirtualEngine {

    override val name: String = "none"

    override val capabilities: EngineCapabilities = EngineCapabilities(
        supportsCloning = false,
        supportsMultiUser = false,
        supportsGms = false,
        supportsVirtualDisplay = false,
        supportsInputInjection = false,
        maxInstances = 0,
        supportedAbis = Build.SUPPORTED_ABIS.toList()
    )

    override val events: Flow<EngineEvent> = emptyFlow()

    private fun unavailable(operation: String): Result<Nothing> = Result.failure(
        EngineUnavailableException(
            "Cannot $operation: no virtualization engine is included in this build. " +
                "See docs/06-engine-evaluation.md for the integration requirements."
        )
    )

    override suspend fun install(app: AppInfo): Result<Unit> = unavailable("install an app")

    override suspend fun clone(instance: Instance, app: AppInfo): Result<Instance> =
        unavailable("clone an app")

    override suspend fun start(instance: Instance): Result<Unit> = unavailable("start an instance")

    override suspend fun stop(instance: Instance, force: Boolean): Result<Unit> =
        unavailable("stop an instance")

    override suspend fun isRunning(instanceId: Long): Boolean = false

    override suspend fun clearCache(instance: Instance): Result<Unit> =
        unavailable("clear instance data")
}

class EngineUnavailableException(message: String) : IllegalStateException(message)
