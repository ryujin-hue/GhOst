package dev.ghost.liveview

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.InputEvent
import android.view.MotionEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.reflect.Method
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Delivers input events to the virtual display.
 *
 * Two strategies:
 *  1. [SystemInputTransport] - uses the hidden InputManager API
 *     (InputEvent.setDisplayId + IInputManager.injectInputEvent).
 *  2. [InputTransport] supplied by the engine - hands events to the virtual
 *     engine's in-process input channel, which is more reliable on Android
 *     15/16 because it does not depend on hidden APIs.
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
 * Injection through the hidden InputManager API.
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
                Log.w(TAG, "injectInputEvent unavailable (hidden API blocked)")
                false
            } else {
                method.invoke(inputManager, event, INJECT_MODE_ASYNC) != null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Input injection failed: ${e.message}")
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
 * Facade that tries the system path first, then the engine transport.
 */
@Singleton
class InputInjector @Inject constructor(
    @ApplicationContext context: Context
) {

    private val systemTransport = SystemInputTransport(context)
    private var engineTransport: InputTransport? = null

    /**
     * Registers the engine-owned input channel. Called by the engine adapter
     * once the virtual process is running.
     */
    fun setEngineTransport(transport: InputTransport?) {
        engineTransport = transport
    }

    fun tap(displayId: Int, x: Int, y: Int): Boolean =
        systemTransport.injectTap(displayId, x, y) ||
            (engineTransport?.injectTap(displayId, x, y) ?: false)

    fun swipe(
        displayId: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        durationMs: Int = 300
    ): Boolean =
        systemTransport.injectSwipe(displayId, x1, y1, x2, y2, durationMs) ||
            (engineTransport?.injectSwipe(displayId, x1, y1, x2, y2, durationMs) ?: false)

    fun longPress(displayId: Int, x: Int, y: Int, durationMs: Int = 600): Boolean =
        systemTransport.injectLongPress(displayId, x, y, durationMs) ||
            (engineTransport?.injectLongPress(displayId, x, y, durationMs) ?: false)
}
