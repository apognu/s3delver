package com.github.apognu.s3delver.feature.viewer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R

private val PADDING = 16.dp

@Composable
fun TextViewer(lines: List<String>, truncated: Boolean, wrap: Boolean, bottomPadding: Dp) {
  val style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)

  Column(Modifier.fillMaxSize()) {
    if (truncated) {
      Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
          text = stringResource(R.string.viewer_text_truncated),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.fillMaxWidth().padding(horizontal = PADDING, vertical = 8.dp),
        )
      }
    }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    // Lines are only laid out once visible, so the width to scroll through has to be known from the longest one.
    val width = remember(lines, style, density) {
      val longest = lines.maxByOrNull { it.length }.orEmpty()

      with(density) { measurer.measure(longest, style, softWrap = false).size.width.toDp() } + PADDING * 2
    }

    val layout = if (wrap) Modifier.fillMaxSize() else Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).width(width)

    LazyColumn(contentPadding = PaddingValues(start = PADDING, end = PADDING, top = 8.dp, bottom = bottomPadding + 16.dp), modifier = layout) {
      items(lines) { line ->
        Text(line, style = style, softWrap = wrap, maxLines = if (wrap) Int.MAX_VALUE else 1)
      }
    }
  }
}
