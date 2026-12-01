package dev.ghost.liveview

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.reflect.Method
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Penghantar input ke display maya.
 *
 * Strategi dua laluan:
 *  1. [SystemInputTransport] - menggunakan InputManager tersembunyi
 *     (InputEvent.setDisplayId + IInputManager.injectInputEvent).
 *  2. [EngineInputTransport] - menyerahkan event kepada enjin virtual
 *     (saluran input dalam proses maya), yang lebih stabil pada Android 15/16
 *     kerana tidak bergantung pada hidden API.
 */
interface InputTransport {
    fun injectTap(displayId: Int, x: Int, y: Int): Boolean
    fun injectSwipe(
        displayId: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        durationMs: Int
    ): Boolean

    fun injectLongPress(displayId: Int, x: Int, y: Int, durationMs: Int): Boolean
}

/**
 * Peloriginally suntikan melalui hidden API InputManager.
 */
class SystemInputTransport(context: Context) : InputTransport {

    companion object {
        const val TAG = "GhostInput"
        private const val INJECT_MODE_ASYNC = 0
    }

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE)
        as? android.hardware.input.InputManager

    private val injectMethod: Method? by lazy {
        runCatching {
            val iInputManager = inputManager?.javaClass
                ?.getMethod("getIInputManager")
                ?.invoke(inputManager)
            iInputManager?.javaClass?.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
        }.getOrNull()
    }

    private val setDisplayIdMethod: Method? by lazy {
        runCatching {
            InputEvent::class.java.getDeclaredMethod("setDisplayId", Int::class.javaPrimitiveType)
        }.getOrNull()
    }

    override fun injectTap(displayId: Int, x: Int, y: Int): Boolean {
        val down = dispatch(displayId, MotionEvent.ACTION_DOWN, x, y)
        val up = dispatch(displayId, MotionEvent.ACTION_UP, x, y)
        return down && up
    }

    override fun injectSwipe(
        displayId: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        durationMs: Int
    ): Boolean {
        val downTime = SystemClock.uptimeMillis()
        val start = dispatchAt(downTime, downTime, displayId, MotionEvent.ACTION_DOWN, x1, y1)
        val end = dispatchAt(
            downTime,
            downTime + durationMs.coerceAtLeast(50),
            displayId,
            MotionEvent.ACTION_MOVE,
            x2,
            y2
        )
        val up = dispatchAt(
            downTime,
            downTime + durationMs.coerceAtLeast(50),
            displayId,
            MotionEvent.ACTION_UP,
            x2,
            y2
        )
        return start && end && up
    }

    override fun injectLongPress(displayId: Int, x: Int, y: Int, durationMs: Int): Boolean {
        val downTime = SystemClock.uptimeMillis()
        val down = dispatchAt(downTime, downTime, displayId, MotionEvent.ACTION_DOWN, x, y)
        val up = dispatchAt(
            downTime,
            downTime + durationMs.coerceAtLeast(400),
            displayId,
            MotionEvent.ACTION_UP,
            x,
            y
        )
        return down && up
    }

    private fun dispatch(displayId: Int, action: Int, x: Int, y: Int): Boolean =
        dispatchAt(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), displayId, action, x, y)

    private fun dispatchAt(
        downTime: Long,
        eventTime: Long,
        displayId: Int,
        action: Int,
        x: Int,
        y: Int
    ): Boolean {
        val event = MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            x.toFloat(),
            y.toFloat(),
            0
        )
        return try {
            applyDisplayId(event, displayId)
            val method = injectMethod
            if (method == null) {
                Log.w(TAG, "injectInputEvent tidak tersedia (hidden API disekat)")
                false
            } else {
                method.invoke(inputManager, event, INJECT_MODE_ASYNC) != null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Suntikan input gagal: ${e.message}")
            false
        } finally {
            event.recycle()
        }
    }

    private fun applyDisplayId(event: MotionEvent, displayId: Int) {
        runCatching {
            val method = setDisplayIdMethod ?: return
            method.isAccessible = true
            method.invoke(event, displayId)
        }
    }
}

/**
 * Saluran input yang€” serahkan kepada enjin virtual.
 *
 * Implementasi sebenar dipasang bersama modul enjin; tanpa enjin,
 * suntikan input akan melaporkan kegagalan dengan jelas.
 */
class EngineInputTransport : InputTransport {
    override fun injectTap(displayId: Int, x: Int, y: Int): Boolean = false
    override fun injectSwipe(
        displayId: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        durationMs: Int
    ): Boolean = false

    override fun injectLongPress(displayId: Int, x: Int, y: Int, durationMs: Int): Boolean = false
}

/**
 * Fasad input yang mencuba laluan sistem dahulu, kemudian enjin.
 */
@Singleton
class InputInjector @Inject constructor(
    @ApplicationContext context: Context
) {

    private val systemTransport = SystemInputTransport(context)
    private var engineTransport: InputTransport = EngineInputTransport()

    fun setEngineTransport(transport: InputTransport) {
        engineTransport = transport
    }

    fun tap(displayId: Int, x: Int, y: Int): Boolean =
        systemTransport.injectTap(displayId, x, y) ||
            engineTransport.injectTap(displayId, x, y)

    fun swipe(
        displayId: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        durationMs: Int = 300
    ): Boolean =
        systemTransport.injectSwipe(displayId, x1, y1, x2, y2, durationMs) ||
            engineTransport.injectSwipe(displayId, x1, y1, x2, y2, durationMs)

    fun longPress(displayId: Int, x: Int, y: Int, durationMs: Int = 600): Boolean =
        systemTransport.injectLongPress(displayId, x, y, durationMs) ||
            engineTransport.injectLongPress(displayId, x, y, durationMs)
}
