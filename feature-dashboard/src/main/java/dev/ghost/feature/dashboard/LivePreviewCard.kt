package dev.ghost.feature.dashboard

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Live View preview card.
 *
 * The card creates a real VirtualDisplay through [LivePreviewViewModel] when a
 * virtualization engine is installed, and forwards tap / swipe / long-press
 * gestures mapped to the display resolution. Without an engine the card states
 * that clearly instead of pretending to render.
 */
@Composable
fun LivePreviewCard(
    instanceId: Long,
    modifier: Modifier = Modifier,
    viewModel: LivePreviewViewModel = hiltViewModel(key = "live-preview-$instanceId")
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val density = LocalDensity.current.density
    val densityDpi = (density * 160f).toInt()

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onAppBackgrounded() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAppForegrounded() }

    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    var dragAmount by remember { mutableStateOf(Offset.Zero) }

    val aspectRatio = with(settings.liveViewResolution) {
        width.toFloat() / height.toFloat()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .onSizeChanged { previewSize = it }
            .pointerInput(state.attached) {
                if (!state.attached) return@pointerInput
                detectTapGestures(
                    onTap = { offset ->
                        viewModel.tap(offset.x, offset.y, size.width, size.height)
                    },
                    onLongPress = { offset ->
                        viewModel.longPress(offset.x, offset.y, size.width, size.height)
                    }
                )
            }
            .pointerInput(state.attached) {
                if (!state.attached) return@pointerInput
                detectDragGestures(
                    onDragStart = { offset ->
                        dragStart = offset
                        dragAmount = Offset.Zero
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragAmount += amount
                    },
                    onDragEnd = {
                        viewModel.swipe(
                            startX = dragStart.x,
                            startY = dragStart.y,
                            endX = dragStart.x + dragAmount.x,
                            endY = dragStart.y + dragAmount.y,
                            previewWidth = previewSize.width,
                            previewHeight = previewSize.height,
                            durationMs = 300
                        )
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { context ->
                SurfaceView(context).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            viewModel.attach(instanceId, holder.surface, densityDpi)
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int
                        ) = Unit

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            viewModel.detach()
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        val message = when {
            !state.engineAvailable ->
                "Live View is unavailable: no virtualization engine is installed."

            state.error != null -> state.error
            !state.attached -> "Waiting for the virtual display…"
            state.lastInputError != null -> state.lastInputError
            else -> null
        }

        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
