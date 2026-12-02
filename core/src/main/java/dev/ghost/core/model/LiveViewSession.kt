package dev.ghost.core.model

/**
 * A Live View session: one VirtualDisplay rendering a running instance.
 */
data class LiveViewSession(
    val id: Long = 0,
    val instanceId: Long,
    val displayId: Int,
    val width: Int,
    val height: Int,
    val densityDpi: Int,
    val fps: Int,
    val startedAt: Long,
    val endedAt: Long? = null,
    val isPaused: Boolean = false,
    val inputEvents: Int = 0
) {
    val isActive: Boolean
        get() = endedAt == null
}

/**
 * Resolution presets exposed in Settings. Frames per second is configured
 * separately so the two controls stay independent.
 */
enum class LiveViewResolution(
    val label: String,
    val width: Int,
    val height: Int
) {
    SD_480("480p", 480, 854),
    HD_720("720p", 720, 1280);

    fun resolve(densityDpi: Int, fps: Int): ResolvedQuality =
        ResolvedQuality(width, height, densityDpi, fps)
}

/** Supported Live View frame-rate caps. */
val LIVE_VIEW_FPS_OPTIONS: List<Int> = listOf(15, 30, 60)

/** Fully resolved VirtualDisplay geometry for a session. */
data class ResolvedQuality(
    val width: Int,
    val height: Int,
    val densityDpi: Int,
    val fps: Int
)
