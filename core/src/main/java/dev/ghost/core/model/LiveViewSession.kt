package dev.ghost.core.model

/**
 * Sesi Live View: satu VirtualDisplay yang memaparkan instance yang sedang berjalan.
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
 * Preset kualiti Live View.
 */
enum class LiveViewQuality(
    val label: String,
    val width: Int,
    val height: Int,
    val fps: Int
) {
    LOW("Rendah (480p @ 10fps)", 480, 854, 10),
    MEDIUM("Sederhana (720p @ 15fps)", 720, 1280, 15),
    HIGH("Tinggi (1080p @ 24fps)", 1080, 1920, 24),
    NATIVE("Asal (ikut peranti)", 0, 0, 30);

    fun resolve(deviceWidth: Int, deviceHeight: Int, deviceDensity: Int): ResolvedQuality =
        if (this == NATIVE) {
            ResolvedQuality(deviceWidth, deviceHeight, deviceDensity, fps)
        } else {
            ResolvedQuality(width, height, deviceDensity / 2, fps)
        }
}

data class ResolvedQuality(
    val width: Int,
    val height: Int,
    val densityDpi: Int,
    val fps: Int
)
