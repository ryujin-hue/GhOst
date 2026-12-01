package dev.ghost.feature.dashboard

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Kad preview Live View.
 *
 * Preview datang daripada VirtualDisplay yang dikendalikan enjin; kad ini
 * hanya menyediakan permukaan (SurfaceView) dan mengekalkan nisbah aspect.
 */
@Composable
fun LivePreviewCard(
    instanceId: Long,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth().aspectRatio(9f / 16f),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { context ->
                SurfaceView(context).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) = Unit
                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int
                        ) = Unit

                        override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
                    })
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Preview tidak tersedia (enjin belum/vendor)",
            style = MaterialTheme.typography.labelSmall
        )
    }
}
