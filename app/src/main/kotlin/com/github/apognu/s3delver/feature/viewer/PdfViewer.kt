package com.github.apognu.s3delver.feature.viewer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R
import kotlinx.coroutines.delay
import kotlin.math.ceil

private const val MAX_DETAIL = 3
private const val SHARPEN_DELAY = 200L

@Composable
fun PdfViewer(document: PdfDocument, bottomPadding: Dp, onShow: (Int) -> Unit) {
  val listState = rememberLazyListState()
  val zoom = remember(listState) { ZoomState(scrollBy = listState::dispatchRawDelta) }
  val detail by remember { derivedStateOf { ceil(zoom.scale).toInt().coerceAtMost(MAX_DETAIL) } }

  LaunchedEffect(document) {
    snapshotFlow { listState.centeredItem() }.collect { onShow(it) }
  }

  BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().zoomGestures(zoom)) {
    val width = constraints.maxWidth

    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(bottom = bottomPadding + 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxSize().zoomed(zoom),
    ) {
      itemsIndexed(document.ratios) { index, ratio ->
        PdfPage(document = document, index = index, ratio = ratio, width = width * detail)
      }
    }
  }
}

private fun LazyListState.centeredItem(): Int = with(layoutInfo) {
  val center = (viewportStartOffset + viewportEndOffset) / 2

  visibleItemsInfo.lastOrNull { it.offset <= center }?.index ?: 0
}

@Composable
private fun PdfPage(document: PdfDocument, index: Int, ratio: Float, width: Int) {
  var bitmap by remember(document, index) { mutableStateOf<Bitmap?>(null) }

  // The previous rendering stays in place, scaled, until a sharper one is ready.
  LaunchedEffect(document, index, width) {
    if (bitmap != null) {
      delay(SHARPEN_DELAY)
    }

    document.render(index, width)?.let { bitmap = it }
  }

  Box(Modifier.fillMaxWidth().aspectRatio(1f / ratio).background(Color.White)) {
    bitmap?.let {
      Image(
        bitmap = it.asImageBitmap(),
        contentDescription = stringResource(R.string.viewer_page, index + 1),
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
