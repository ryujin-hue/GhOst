package dev.ghost.liveview

/**
 * Titik dalam koordinat piksel device.
 */
data class DevicePoint(val x: Float, val y: Float)

/**
 * Pemetaan koordinat antara saiz preview dan saiz VirtualDisplay sebenar.
 *
 * Preview biasanya diskalakan (contohnya kad 180dp伙计 dalam grid), manakala
 * VirtualDisplay mempunyai resolusi penuh (contohnya 720x1280). Semua input
 * pengguna mesti dipetakan semula sebelum disuntik.
 */
object CoordinateMapper {

    /**
     * Petakan koordinat preview -> koordinat display.
     *
     * @param x koordinat X dalam ruang preview
     * @param y koordinat Y dalam ruang preview
     * @param previewWidth lebar preview dalam piksel
     * @param previewHeight tinggi preview dalam piksel
     * @param displayWidth lebar VirtualDisplay
     * @param displayHeight tinggi VirtualDisplay
     */
    fun map(
        x: Float,
        y: Float,
        previewWidth: Int,
        previewHeight: Int,
        displayWidth: Int,
        displayHeight: Int
    ): DevicePoint {
        if (previewWidth <= 0 || previewHeight <= 0 || displayWidth <= 0 || displayHeight <= 0) {
            return DevicePoint(0f, 0f)
        }

        val scaleX = displayWidth.toFloat() / previewWidth.toFloat()
        val scaleY = displayHeight.toFloat() / previewHeight.toFloat()

        val mappedX = (x * scaleX).coerceIn(0f, (displayWidth - 1).toFloat())
        val mappedY = (y * scaleY).coerceIn(0f, (displayHeight - 1).toFloat())

        return DevicePoint(mappedX, mappedY)
    }

    /**
     * Petakan koordinat display -> koordinat preview (untuk visualizer overlay).
     */
    fun mapBack(
        x: Float,
        y: Float,
        displayWidth: Int,
        displayHeight: Int,
        previewWidth: Int,
        previewHeight: Int
    ): DevicePoint {
        if (previewWidth <= 0 || previewHeight <= 0 || displayWidth <= 0 || displayHeight <= 0) {
            return DevicePoint(0f, 0f)
        }
        val scaleX = previewWidth.toFloat() / displayWidth.toFloat()
        val scaleY = previewHeight.toFloat() / displayHeight.toFloat()
        return DevicePoint(
            (x * scaleX).coerceIn(0f, (previewWidth - 1).toFloat()),
            (y * scaleY).coerceIn(0f, (previewHeight - 1).toFloat())
        )
    }
}
