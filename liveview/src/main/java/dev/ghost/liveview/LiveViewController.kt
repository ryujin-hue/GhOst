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
 * Manages the VirtualDisplay used by Live View.
 *
 * IMPORTANT (Android 14+):
 *  - VIRTUAL_DISPLAY_FLAG_PUBLIC requires the CAPTURE_VIDEO_OUTPUT permission
 *    and cannot be used by a regular app.
 *  - The VIRTUAL_DISPLAY_FLAG_TRUSTED flag is not part of the public SDK.
 *  - Therefore the virtual content must come from the engine (a surface owned
 *    by the engine), not from the physical device screen.
 * See docs/04-liveview-input-injection.md.
 */
@Singleton
class LiveViewController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eventBus: LiveViewEventBus
) {

    companion object {
        const val TAG = "GhostLiveView"
    }

    private val handlerThread = HandlerThread("ghost-liveview").apply { start() }
    private val handler = Handler(handlerThread.looper)

    private var virtualDisplay: VirtualDisplay? = null
    private var currentInstanceId: Long? = null

    /**
     * Creates a VirtualDisplay bound to [surface] for [instanceId].
     */
    fun createDisplay(
        instanceId: Long,
        name: String,
        surface: Surface,
        width: Int,
        height: Int,
        densityDpi: Int,
        fps: Int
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
                ?: error("Failed to create VirtualDisplay")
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

        Log.i(TAG, "VirtualDisplay '$name' created: ${width}x$height @${densityDpi}dpi")
        virtualDisplay = display
        currentInstanceId = instanceId
        eventBus.emit(LiveViewEvent.Started(instanceId, width, height, fps))
        return display
    }

    /**
     * API 29-32: the legacy signature (flags before surface) is invoked through
     * reflection because the SDK 36 stub no longer exposes that ordering.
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
     * Resizes the display in place (used when the user changes the preset).
     */
    fun resize(display: VirtualDisplay, width: Int, height: Int, densityDpi: Int) {
        runCatching { display.resize(width, height, densityDpi) }
            .onFailure { Log.w(TAG, "resize failed: ${it.message}") }
    }

    /**
     * Swaps the target surface (for example when Compose re-lays out).
     */
    fun setSurface(display: VirtualDisplay, surface: Surface) {
        runCatching { display.setSurface(surface) }
            .onFailure { Log.w(TAG, "setSurface failed: ${it.message}") }
    }

    fun release() {
        virtualDisplay?.runCatching { release() }
        virtualDisplay = null
        currentInstanceId?.let { eventBus.emit(LiveViewEvent.Stopped(it)) }
        currentInstanceId = null
    }

    /** Display id of the current virtual display (-1 when none). */
    val displayId: Int
        get() = virtualDisplay?.display?.displayId ?: -1
}
