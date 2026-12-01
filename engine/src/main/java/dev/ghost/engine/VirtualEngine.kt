package dev.ghost.engine

import dev.ghost.core.model.AppInfo
import dev.ghost.core.model.Instance
import kotlinx.coroutines.flow.Flow

/**
 * Keupayaan enjin virtualisasi yang disokong.
 */
data class EngineCapabilities(
    val supportsCloning: Boolean,
    val supportsMultiUser: Boolean,
    val supportsGms: Boolean,
    val supportsVirtualDisplay: Boolean,
    val supportsInputInjection: Boolean,
    val maxInstances: Int,
    val supportedAbis: List<String>
)

/**
 * Event yang dipancarkan oleh enjin.
 */
sealed interface EngineEvent {
    data class Started(val instanceId: Long) : EngineEvent
    data class Stopped(val instanceId: Long, val reason: String?) : EngineEvent
    data class Crashed(val instanceId: Long, val reason: String, val exitCode: Int?) : EngineEvent
}

/**
 * Kontrak enjin virtualisasi.
 *
 * Implementasi sebenar (adapter BlackBox) disuntik ke dalam modul ini;
 * lapisan atas (EngineManager, LiveView) tidak bergantung pada enjin tertentu.
 */
interface VirtualEngine {
    val name: String
    val capabilities: EngineCapabilities

    /** Aliran event enjin (start / stop / crash). */
    val events: Flow<EngineEvent>

    suspend fun install(app: AppInfo): Result<Unit>

    suspend fun clone(instance: Instance, app: AppInfo): Result<Instance>

    suspend fun start(instance: Instance): Result<Unit>

    suspend fun stop(instance: Instance, force: Boolean): Result<Unit>

    suspend fun isRunning(instanceId: Long): Boolean

    suspend fun clearCache(instance: Instance): Result<Unit>
}
