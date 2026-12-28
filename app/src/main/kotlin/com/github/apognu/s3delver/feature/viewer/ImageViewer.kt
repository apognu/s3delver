package com.github.apognu.s3delver.feature.viewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.images.ObjectImage
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.toS3Failure

// Leaves detail to zoom into, without decoding photos at their full resolution.
private const val DECODED_SIZE = 3_072

@Composable
fun ImageViewer(bucket: Bucket, files: List<S3File>, initial: S3File, onShow: (S3File, Int) -> Unit, onTap: () -> Unit) {
  val pagerState = rememberPagerState(initialPage = files.indexOfFirst { it.path == initial.path }.coerceAtLeast(0)) { files.size }

  LaunchedEffect(files) {
    snapshotFlow { pagerState.currentPage }.collect { page -> files.getOrNull(page)?.let { onShow(it, page) } }
  }

  HorizontalPager(state = pagerState, key = { files[it].path }, modifier = Modifier.fillMaxSize()) { page ->
    ImagePage(image = ObjectImage(bucket, files[page]), onTap = onTap)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImagePage(image: ObjectImage, onTap: () -> Unit) {
  val context = LocalContext.current
  val zoom = remember { ZoomState() }
  var attempt by remember { mutableIntStateOf(0) }
  var state by remember { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }

  val request = remember(image, attempt) {
    ImageRequest.Builder(context).data(image).size(DECODED_SIZE).build()
  }

  Box(Modifier.fillMaxSize().zoomGestures(zoom, onTap)) {
    AsyncImage(
      model = request,
      contentDescription = image.file.name,
      contentScale = ContentScale.Fit,
      onState = { state = it },
      modifier = Modifier.fillMaxSize().zoomed(zoom),
    )

    when (val current = state) {
      is AsyncImagePainter.State.Loading -> LoadingIndicator(Modifier.align(Alignment.Center))

      is AsyncImagePainter.State.Error -> {
        // Failures of the decoder are about the file itself, and their messages are of no help.
        val failure = current.result.throwable.toS3Failure().takeUnless { it is S3Failure.Other } ?: S3Failure.NotViewable

        ViewerError(failure = failure, onRetry = { attempt++ })
      }

      else -> Unit
    }
  }
}
