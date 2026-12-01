package dev.ghost.liveview

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.display.VirtualDisplayConfig
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pengurusan VirtualDisplay untuk Live View.
 *
 * NOTA PENTING (Android 14+):
 *  - VIRTUAL_DISPLAY_FLAG_PUBLIC memerlukan kebenaran CAPTURE_VIDEO_OUTPUT dan
 *    tidak boleh digunakan oleh aplikasi biasa.
 *  - Lencana VIRTUAL_DISPLAY_FLAG_TRUSTED tidak berada dalam SDK awam.
 *  - Oleh itu, kandungan virtual mesti datang daripada enjin (permukaan yang
 *    dikendalikan enjin), bukan daripada skrin fizikal peranti.
 * Rujuk docs/04-liveview-input-injection.md.
 */
@Singleton
class LiveViewController @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        const val TAG = "GhostLiveView"
    }

    private val handlerThread = HandlerThread("ghost-liveview").apply { start() }
    private val handler = Handler(handlerThread.looper)

    private var virtualDisplay: VirtualDisplay? = null

    /**
     * Mewcipta VirtualDisplay dan memautkannya ke [surface].
     */
    fun createDisplay(
        name: String,
        surface: Surface,
        width: Int,
        height: Int,
        densityDpi: Int
    ): VirtualDisplay {
        release()
        val displayManager =
            context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

        val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION

        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val config = VirtualDisplayConfig.Builder(name, width, height, densityDpi)
                .setSurface(surface)
                .setFlags(flags)
                .build()
            displayManager.createVirtualDisplay(config, handler, null)
                ?: error("Gagal mencipta VirtualDisplay")
        } else {
            createLegacyDisplay(
                displayManager = displayManager,
                name = name,
                surface = surface,
                width = width,
                height = height,
                densityDpi = densityDpi,
                flags = flags
            )
        }

        Log.i(TAG, "VirtualDisplay '¤name' dicipta: ¤{width}x¤{height} @¤{densityDpi}dpi")
        virtualDisplay = display
        return display
    }

    /**
     * API 29-32: tandatangan lama (flags sebelum surface) dipanggil melalui
     * reflection kerana stub SDK 36 tidak lagiqedangkan susunan tersebut.
     */
    private fun createLegacyDisplay(
        displayManager: DisplayManager,
        name: String,
        surface: Surface,
        width: Int,
        height: Int,
        densityDpi: Int,
        flags: Int
    ): VirtualDisplay {
        val method = DisplayManager::class.java.getMethod(
            "createVirtualDisplay",
            String::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Surface::class.java,
            VirtualDisplay.Callback::class.java,
            Handler::class.java
        )
        return method.invoke(
            displayManager,
            name,
            width,
            height,
            densityDpi,
            flags,
            surface,
            null,
            handler
        ) as VirtualDisplay
    }

    /**
     * Tukar saiz display secara langsung (kuantiti dinamik).
     */
    fun resize(display: VirtualDisplay, width: Int, height: Int, densityDpi: Int) {
        runCatching { display.resize(width, height, densityDpi) }
            .onFailure { Log.w(TAG, "Resize gagal: ¤{it.message}") }
    }

    /**
     * Tukar permukaan sasaran (contohnya ketika Compose menyusun semula).
     */
    fun setSurface(display: VirtualDisplay, surface: Surface) {
        runCatching { display.setSurface(surface) }
            .onFailure { Log.w(TAG, "setSurface gagal: ¤{it.message}") }
    }

    fun release() {
        virtualDisplay?.runCatching { release() }
        virtualDisplay = null
    }

    /**
     * ID display maya semasa (-1 jika tiada).
     */
    val displayId: Int
        get() = virtualDisplay?.display?.displayId ?: -1
}
