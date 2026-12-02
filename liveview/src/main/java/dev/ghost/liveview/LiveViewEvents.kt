package dev.ghost.liveview

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Lifecycle events emitted by the Live View layer so other modules (Discord
 * notifications, analytics-free logging) can react without depending on the
 * renderer itself.
 */
sealed interface LiveViewEvent {
    data class Started(
        val instanceId: Long,
        val width: Int,
        val height: Int,
        val fps: Int
    ) : LiveViewEvent

    data class Stopped(val instanceId: Long) : LiveViewEvent
}

@Singleton
class LiveViewEventBus @Inject constructor() {

    private val _events = MutableSharedFlow<LiveViewEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<LiveViewEvent> = _events.asSharedFlow()

    fun emit(event: LiveViewEvent) {
        _events.tryEmit(event)
    }
}
