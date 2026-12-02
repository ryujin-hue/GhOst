package dev.ghost.engine

import dev.ghost.core.database.dao.InstanceDao
import dev.ghost.core.database.mapper.toDomain
import dev.ghost.core.model.Instance
import dev.ghost.core.model.InstanceStatus
import dev.ghost.core.util.TimeProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Menyelaras lifecycle instance: start, stop, pengesanan crash dan auto-restart
 * dengan perlindungan crash-loop.
 */
@Singleton
class EngineManager @Inject constructor(
    private val engine: VirtualEngine,
    private val instanceDao: InstanceDao,
    private val timeProvider: TimeProvider
) {

    companion object {
        /** Tempoh tetingkap untuk kiraan auto-restart. */
        const val CRASH_WINDOW_MS = 5 * 60 * 1000L

        /** Bilangan maksimum cuba auto-restart dalam tempoh tetingkap. */
        const val MAX_RESTARTS_IN_WINDOW = 3
    }

    private val scope = CoroutineScope(SupervisorJob())
    private val _events = MutableSharedFlow<EngineEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<EngineEvent> = _events.asSharedFlow()

    private val restartTimestamps = mutableMapOf<Long, MutableList<Long>>()

    init {
        scope.launch {
            engine.events.collect { event ->
                _events.emit(event)
                handleEngineEvent(event)
            }
        }
    }

    suspend fun start(instance: Instance): Result<Unit> {
        instanceDao.updateStatus(instance.id, InstanceStatus.STARTING, timeProvider.nowMillis())
        return engine.start(instance).onSuccess {
            instanceDao.updateStatus(instance.id, InstanceStatus.RUNNING, timeProvider.nowMillis())
        }.onFailure {
            instanceDao.updateStatus(instance.id, InstanceStatus.CRASHED, timeProvider.nowMillis())
        }
    }

    suspend fun stop(instance: Instance, force: Boolean = false): Result<Unit> {
        instanceDao.updateStatus(instance.id, InstanceStatus.STOPPING, timeProvider.nowMillis())
        return engine.stop(instance, force).onSuccess {
            instanceDao.updateStatus(instance.id, InstanceStatus.STOPPED, timeProvider.nowMillis())
        }.onFailure {
            instanceDao.updateStatus(instance.id, InstanceStatus.STOPPED, timeProvider.nowMillis())
        }
    }

    suspend fun stopAll(instances: List<Instance>, force: Boolean = true) {
        instances.forEach { stop(it, force) }
    }

    suspend fun isRunning(instanceId: Long): Boolean = engine.isRunning(instanceId)

    /**
     * Crash handling is guarded: an instance that crashes too often is no longer
     * auto-restarted, preventing a crash loop.
     */
    private suspend fun handleEngineEvent(event: EngineEvent) {
        when (event) {
            is EngineEvent.Started ->
                instanceDao.updateStatus(
                    event.instanceId,
                    InstanceStatus.RUNNING,
                    timeProvider.nowMillis()
                )

            is EngineEvent.Stopped ->
                instanceDao.updateStatus(
                    event.instanceId,
                    InstanceStatus.STOPPED,
                    timeProvider.nowMillis()
                )

            is EngineEvent.Crashed -> {
                instanceDao.registerCrash(event.instanceId, InstanceStatus.CRASHED)
                val instance = instanceDao.getById(event.instanceId)?.toDomain() ?: return
                if (instance.autoRestart && canAutoRestart(instance.id)) {
                    // Brief backoff so the failed process has fully exited.
                    delay(1_500)
                    start(instance)
                }
            }
        }
    }

    private fun canAutoRestart(instanceId: Long): Boolean {
        val now = timeProvider.nowMillis()
        val timestamps = restartTimestamps.getOrPut(instanceId) { mutableListOf() }
        timestamps.removeAll { now - it > CRASH_WINDOW_MS }
        if (timestamps.size >= MAX_RESTARTS_IN_WINDOW) return false
        timestamps += now
        return true
    }
}
