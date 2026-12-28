package com.github.apognu.s3delver.feature.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize

private const val MAX_SCALE = 6f
private const val DOUBLE_TAP_SCALE = 2.5f

// Content that also scrolls takes vertical movement first, and gives back what it could not use.
@Stable
class ZoomState(private val scrollBy: (Float) -> Float = { 0f }) {
  var scale by mutableFloatStateOf(1f)
    private set

  var offset by mutableStateOf(Offset.Zero)
    private set

  internal var size by mutableStateOf(IntSize.Zero)

  // Tells whether anything moved, so that a parent can use a gesture reaching past the edge.
  internal fun transform(centroid: Offset, pan: Offset, zoom: Float): Boolean {
    val previous = offset
    val target = (scale * zoom).coerceIn(1f, MAX_SCALE)
    val factor = target / scale
    val zoomed = (offset - centroid) * factor + centroid
    val scrolled = if (target > 1f) scrollBy(-pan.y / target) * target else 0f

    scale = target
    offset = (zoomed + Offset(pan.x, pan.y + scrolled)).clamped()

    return factor != 1f || scrolled != 0f || offset != previous
  }

  internal fun toggle(position: Offset) {
    transform(position, Offset.Zero, if (scale > 1f) 1f / scale else DOUBLE_TAP_SCALE)
  }

  private fun Offset.clamped(): Offset {
    val room = size.toSize() * (scale - 1f)

    return Offset(x.coerceIn(-room.width, 0f), y.coerceIn(-room.height, 0f))
  }
}

fun Modifier.zoomGestures(state: ZoomState, onTap: () -> Unit = {}): Modifier = this
  .onSizeChanged { state.size = it }
  .pointerInput(state) {
    detectTapGestures(onDoubleTap = state::toggle, onTap = { onTap() })
  }
  .pointerInput(state) {
    awaitEachGesture {
      awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

      do {
        // Seen before the content, which would otherwise start scrolling under two fingers.
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val fingers = event.changes.count { it.pressed }

        if (fingers > 1 || (fingers == 1 && state.scale > 1f)) {
          val moved = state.transform(event.calculateCentroid(), event.calculatePan(), event.calculateZoom())

          if (moved || fingers > 1) {
            event.changes.forEach { if (it.positionChanged()) it.consume() }
          }
        }
      } while (event.changes.any { it.pressed })
    }
  }

fun Modifier.zoomed(state: ZoomState): Modifier = graphicsLayer {
  transformOrigin = TransformOrigin(0f, 0f)
  scaleX = state.scale
  scaleY = state.scale
  translationX = state.offset.x
  translationY = state.offset.y
}
