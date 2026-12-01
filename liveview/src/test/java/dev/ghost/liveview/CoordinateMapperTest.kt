package dev.ghost.liveview

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Ujian pemetaan koordinat preview -> VirtualDisplay.
 */
class CoordinateMapperTest {

    @Test
    fun `koordinat kiri atas dipetakan ke kiri atas display`() {
        val result = CoordinateMapper.map(
            x = 0f, y = 0f,
            previewWidth = 360, previewHeight = 640,
            displayWidth = 720, displayHeight = 1280
        )
        assertEquals(0f, result.x, 0.01f)
        assertEquals(0f, result.y, 0.01f)
    }

    @Test
    fun `skala dua kali digunakan`() {
        val result = CoordinateMapper.map(
            x = 120f, y = 300f,
            previewWidth = 360, previewHeight = 640,
            displayWidth = 720, displayHeight = 1280
        )
        assertEquals(240f, result.x, 0.01f)
        assertEquals(600f, result.y, 0.01f)
    }

    @Test
    fun `koordinat dikepung dalam sempadan display`() {
        val result = CoordinateMapper.map(
            x = 9_999f, y = -50f,
            previewWidth = 360, previewHeight = 640,
            displayWidth = 720, displayHeight = 1280
        )
        assertEquals(719f, result.x, 0.01f)
        assertEquals(0f, result.y, 0.01f)
    }

    @Test
    fun `saiz sifar dikembalikan sebagai titik asal`() {
        val result = CoordinateMapper.map(10f, 10f, 0, 0, 720, 1280)
        assertEquals(0f, result.x, 0.01f)
        assertEquals(0f, result.y, 0.01f)
    }
}
