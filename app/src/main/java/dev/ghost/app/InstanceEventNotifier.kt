package dev.ghost.app

import android.util.Log
import dev.ghost.core.database.dao.InstanceDao
import dev.ghost.core.database.mapper.toDomain
import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.Instance
import dev.ghost.discord.DiscordNotificationDispatcher
import dev.ghost.engine.EngineEvent
import dev.ghost.engine.EngineManager
import dev.ghost.liveview.LiveViewEvent
import dev.ghost.liveview.LiveViewEventBus
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Subscribes to engine and Live View lifecycle events and forwards them to the
 * Discord notification queue.
 *
 * Event delivery is fire-and-forget: a failing notification must never affect
 * instance lifecycle, so failures are logged instead of propagated.
 */
@Singleton
class InstanceEventNotifier @Inject constructor(
    private val engineManager: EngineManager,
    private val liveViewEventBus: LiveViewEventBus,
    private val dispatcher: DiscordNotificationDispatcher,
    private val instanceDao: InstanceDao
) {

    companion object {
        private const val TAG = "GhostNotifier"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start() {
        scope.launch {
            engineManager.events.collect { event ->
                when (event) {
                    is EngineEvent.Started -> notify(DiscordEventType.INSTANCE_STARTED, event.instanceId)
                    is EngineEvent.Stopped -> notify(DiscordEventType.INSTANCE_STOPPED, event.instanceId)
                    is EngineEvent.Crashed -> notify(DiscordEventType.INSTANCE_CRASHED, event.instanceId)
                }
            }
        }

        scope.launch {
            liveViewEventBus.events.collect { event ->
                when (event) {
                    is LiveViewEvent.Started -> notify(
                        DiscordEventType.LIVE_VIEW_STARTED,
                        event.instanceId,
                        extraFields = mapOf(
                            "Resolution" to "${event.width}×${event.height}",
                            "Frame rate" to "${event.fps} fps"
                        )
                    )

                    is LiveViewEvent.Stopped ->
                        notify(DiscordEventType.LIVE_VIEW_STOPPED, event.instanceId)
                }
            }
        }
    }

    private suspend fun notify(
        type: DiscordEventType,
        instanceId: Long,
        extraFields: Map<String, String> = emptyMap()
    ) {
        val instance: Instance = instanceDao.getById(instanceId)?.toDomain() ?: return
        runCatching {
            dispatcher.notify(
                type = type,
                instance = instance,
                appLabel = instance.displayName,
                extraFields = extraFields
            )
        }.onFailure { error ->
            Log.w(TAG, "Discord notification failed for ${type.eventName}", error)
        }
    }
}
