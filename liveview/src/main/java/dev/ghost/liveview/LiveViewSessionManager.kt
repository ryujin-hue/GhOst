package dev.ghost.liveview

import dev.ghost.core.database.dao.LiveViewSessionDao
import dev.ghost.core.database.entity.LiveViewSessionEntity
import dev.ghost.core.model.LiveViewSession
import dev.ghost.core.model.ResolvedQuality
import dev.ghost.core.util.TimeProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Menguruskan sesi Live View (terbuka / ditutup / direndam).
 */
@Singleton
class LiveViewSessionManager @Inject constructor(
    private val liveViewDao: LiveViewSessionDao,
    private val timeProvider: TimeProvider
) {

    fun observeActive(): Flow<List<LiveViewSession>> =
        liveViewDao.observeActive().map { list -> list.map { it.toDomain() } }

    suspend fun open(
        instanceId: Long,
        displayId: Int,
        quality: ResolvedQuality
    ): LiveViewSession {
        val entity = LiveViewSessionEntity(
            instanceId = instanceId,
            displayId = displayId,
            width = quality.width,
            height = quality.height,
            densityDpi = quality.densityDpi,
            fps = quality.fps,
            startedAt = timeProvider.nowMillis(),
            endedAt = null,
            isPaused = false,
            inputEvents = 0
        )
        val id = liveViewDao.insert(entity)
        return entity.copy(id = id).toDomain()
    }

    suspend fun close(sessionId: Long) {
        liveViewDao.close(sessionId, timeProvider.nowMillis())
    }

    suspend fun setPaused(sessionId: Long, paused: Boolean) {
        liveViewDao.setPaused(sessionId, paused)
    }

    suspend fun recordInput(sessionId: Long) {
        liveViewDao.incrementInputEvents(sessionId)
    }
}

private fun LiveViewSessionEntity.toDomain(): LiveViewSession = LiveViewSession(
    id = id,
    instanceId = instanceId,
    displayId = displayId,
    width = width,
    height = height,
    densityDpi = densityDpi,
    fps = fps,
    startedAt = startedAt,
    endedAt = endedAt,
    isPaused = isPaused,
    inputEvents = inputEvents
)
