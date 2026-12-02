package dev.ghost.feature.dashboard

import android.util.Log
import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ghost.core.datastore.AppSettings
import dev.ghost.core.datastore.SettingsRepository
import dev.ghost.engine.VirtualEngine
import dev.ghost.liveview.CoordinateMapper
import dev.ghost.liveview.InputInjector
import dev.ghost.liveview.LiveViewController
import dev.ghost.liveview.LiveViewSessionManager
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LivePreviewUiState(
    val engineAvailable: Boolean = false,
    val attached: Boolean = false,
    val error: String? = null,
    val lastInputError: String? = null
)

/**
 * Owns the VirtualDisplay and input mapping for a single instance preview.
 *
 * Settings changes (resolution / frame rate) are applied to the live display
 * through [LiveViewController.resize]; the session row in Room records the
 * geometry that was actually used.
 */
@HiltViewModel
class LivePreviewViewModel @Inject constructor(
    private val liveViewController: LiveViewController,
    private val sessionManager: LiveViewSessionManager,
    private val inputInjector: InputInjector,
    private val settingsRepository: SettingsRepository,
    private val engine: VirtualEngine
) : ViewModel() {

    companion object {
        private const val TAG = "GhostPreview"
    }

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _uiState = kotlinx.coroutines.flow.MutableStateFlow(
        LivePreviewUiState(engineAvailable = engine.capabilities.supportsVirtualDisplay)
    )
    val uiState: StateFlow<LivePreviewUiState> = _uiState

    private var instanceId: Long = 0
    private var surface: Surface? = null
    private var sessionId: Long? = null
    private var densityDpi: Int = 320
    private var paused = false

    init {
        viewModelScope.launch {
            settingsRepository.settings
                .map { it.liveViewResolution to it.liveViewFps }
                .distinctUntilChanged()
                .collect { (resolution, _) ->
                    val display = currentDisplay() ?: return@collect
                    val current = resolution.resolve(densityDpi, settings.value.liveViewFps)
                    liveViewController.resize(
                        display,
                        current.width,
                        current.height,
                        current.densityDpi
                    )
                }
        }
    }

    private fun currentDisplay() =
        if (liveViewController.displayId >= 0) {
            // The controller is the single owner; resize through its current display.
            controllerDisplay
        } else {
            null
        }

    private var controllerDisplay: android.hardware.display.VirtualDisplay? = null

    /**
     * Attaches the SurfaceView surface and creates the VirtualDisplay using the
     * currently configured resolution and frame rate.
     */
    fun attach(instanceId: Long, surface: Surface, densityDpi: Int) {
        if (!engine.capabilities.supportsVirtualDisplay) {
            _uiState.value = _uiState.value.copy(
                engineAvailable = false,
                error = "Virtual display is unavailable: no virtualization engine is installed."
            )
            return
        }

        this.instanceId = instanceId
        this.surface = surface
        this.densityDpi = densityDpi
        val appSettings = settings.value
        val quality = appSettings.liveViewResolution.resolve(densityDpi, appSettings.liveViewFps)

        runCatching {
            liveViewController.createDisplay(
                instanceId = instanceId,
                name = "ghost-instance-$instanceId",
                surface = surface,
                width = quality.width,
                height = quality.height,
                densityDpi = quality.densityDpi,
                fps = quality.fps
            )
        }.onSuccess { display ->
            controllerDisplay = display
            _uiState.value = LivePreviewUiState(engineAvailable = true, attached = true)
            viewModelScope.launch {
                sessionId = sessionManager.open(instanceId, display.display.displayId, quality).id
            }
        }.onFailure { error ->
            Log.e(TAG, "Unable to create VirtualDisplay", error)
            _uiState.value = _uiState.value.copy(
                attached = false,
                error = error.message ?: "Unable to create the virtual display."
            )
        }
    }

    fun detach() {
        sessionId?.let { id -> viewModelScope.launch { sessionManager.close(id) } }
        sessionId = null
        controllerDisplay = null
        liveViewController.release()
        surface = null
        _uiState.value = _uiState.value.copy(attached = false)
    }

    /**
     * Marks the session paused when the app leaves the foreground, if the user
     * enabled "Pause rendering in background". Input is dropped while paused;
     * frame production itself is owned by the engine.
     */
    fun onAppBackgrounded() {
        if (!settings.value.pauseLiveViewInBackground) return
        paused = true
        sessionId?.let { id -> viewModelScope.launch { sessionManager.setPaused(id, true) } }
    }

    fun onAppForegrounded() {
        if (!paused) return
        paused = false
        sessionId?.let { id -> viewModelScope.launch { sessionManager.setPaused(id, false) } }
    }

    fun tap(x: Float, y: Float, previewWidth: Int, previewHeight: Int) {
        if (paused) return
        withMappedPoint(x, y, previewWidth, previewHeight) { px, py ->
            val ok = inputInjector.tap(liveViewController.displayId, px.toInt(), py.toInt())
            reportInput(ok)
        }
    }

    fun longPress(x: Float, y: Float, previewWidth: Int, previewHeight: Int) {
        if (paused) return
        withMappedPoint(x, y, previewWidth, previewHeight) { px, py ->
            val ok = inputInjector.longPress(liveViewController.displayId, px.toInt(), py.toInt())
            reportInput(ok)
        }
    }

    fun swipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        previewWidth: Int,
        previewHeight: Int,
        durationMs: Int
    ) {
        if (paused) return
        val start = mapPoint(startX, startY, previewWidth, previewHeight) ?: return
        val end = mapPoint(endX, endY, previewWidth, previewHeight) ?: return
        val ok = inputInjector.swipe(
            liveViewController.displayId,
            start.x.toInt(),
            start.y.toInt(),
            end.x.toInt(),
            end.y.toInt(),
            durationMs
        )
        sessionId?.let { id -> viewModelScope.launch { sessionManager.recordInput(id) } }
        reportInput(ok)
    }

    private fun withMappedPoint(
        x: Float,
        y: Float,
        previewWidth: Int,
        previewHeight: Int,
        action: (Float, Float) -> Unit
    ) {
        val point = mapPoint(x, y, previewWidth, previewHeight) ?: return
        action(point.x, point.y)
        sessionId?.let { id -> viewModelScope.launch { sessionManager.recordInput(id) } }
    }

    private fun mapPoint(x: Float, y: Float, previewWidth: Int, previewHeight: Int): dev.ghost.liveview.DevicePoint? {
        if (controllerDisplay == null) return null
        val appSettings = settings.value
        val geometry = appSettings.liveViewResolution.resolve(densityDpi, appSettings.liveViewFps)
        return CoordinateMapper.map(
            x,
            y,
            previewWidth,
            previewHeight,
            geometry.width,
            geometry.height
        )
    }

    private fun reportInput(success: Boolean) {
        _uiState.value = _uiState.value.copy(
            lastInputError = if (success) {
                null
            } else {
                "Input injection was rejected by the system (hidden API blocked)."
            }
        )
    }

    override fun onCleared() {
        detach()
        super.onCleared()
    }
}
