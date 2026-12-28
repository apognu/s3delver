package com.github.apognu.s3delver.feature.viewer

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.feature.browser.OpenRequestEffect
import com.github.apognu.s3delver.feature.browser.OpeningDialog
import com.github.apognu.s3delver.feature.browser.Placeholder
import com.github.apognu.s3delver.navigation.Viewer
import com.github.apognu.s3delver.ui.text

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ViewerScreen(
  route: Viewer,
  onBack: () -> Unit,
  viewModel: ViewerViewModel = hiltViewModel<ViewerViewModel, ViewerViewModel.Factory>(
    creationCallback = { it.create(route) },
  ),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val content = state.content

  val snackbarHostState = remember { SnackbarHostState() }
  val openFailure = state.openFailure?.text()

  var shown by remember { mutableStateOf(state.file) }
  var position by remember { mutableStateOf<Int?>(null) }
  var barVisible by rememberSaveable { mutableStateOf(true) }
  var wrap by rememberSaveable { mutableStateOf(true) }

  val count = when (content) {
    is ViewerContent.Images -> content.files.size
    is ViewerContent.Pdf -> content.document.ratios.size
    else -> 0
  }

  LaunchedEffect(openFailure) {
    if (openFailure != null) {
      snackbarHostState.showSnackbar(openFailure)
      viewModel.dismissOpenFailure()
    }
  }

  OpenRequestEffect(state.openRequest, onConsumed = viewModel::consumeOpenRequest)

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      AnimatedVisibility(
        visible = barVisible,
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
      ) {
        TopAppBar(
          title = { Text(shown.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
          subtitle = {
            position?.takeIf { count > 1 }?.let { Text(stringResource(R.string.viewer_position, it + 1, count)) }
          },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
          },
          actions = {
            if (content is ViewerContent.Text) {
              IconToggleButton(checked = wrap, onCheckedChange = { wrap = it }) {
                Icon(Icons.AutoMirrored.Rounded.WrapText, contentDescription = stringResource(R.string.viewer_wrap))
              }
            }

            IconButton(onClick = { viewModel.openWith(shown) }) {
              Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = stringResource(R.string.browser_open_with))
            }
          },
        )
      }
    },
  ) { padding ->
    // Images are centered on the whole screen, so that they stay in place when the bar is hidden.
    val top = if (content is ViewerContent.Images) 0.dp else padding.calculateTopPadding()
    val bottom = padding.calculateBottomPadding()

    Box(Modifier.fillMaxSize().padding(top = top)) {
      when (content) {
        is ViewerContent.Loading -> Loading(transferred = content.transferred, size = state.file.size)

        is ViewerContent.Failed -> ViewerError(failure = content.failure, onRetry = viewModel::load)

        is ViewerContent.Images -> ImageViewer(
          bucket = content.bucket,
          files = content.files,
          initial = state.file,
          onShow = { file, page ->
            shown = file
            position = page
          },
          onTap = { barVisible = !barVisible },
        )

        is ViewerContent.Text -> TextViewer(lines = content.lines, truncated = content.truncated, wrap = wrap, bottomPadding = bottom)

        is ViewerContent.Pdf -> PdfViewer(document = content.document, bottomPadding = bottom, onShow = { position = it })
      }
    }
  }

  state.opening?.let { opening ->
    OpeningDialog(opening = opening, onCancel = viewModel::cancelOpening)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Loading(transferred: Long, size: Long) {
  val context = LocalContext.current

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    modifier = Modifier.fillMaxSize(),
  ) {
    LoadingIndicator()

    if (transferred > 0) {
      Text(
        text = stringResource(R.string.upload_progress, Formatter.formatShortFileSize(context, transferred), Formatter.formatShortFileSize(context, size)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun ViewerError(failure: S3Failure, onRetry: () -> Unit) {
  Placeholder(
    icon = Icons.Rounded.ErrorOutline,
    title = stringResource(R.string.viewer_error_title),
    body = failure.text(),
    containerColor = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer,
    bottomPadding = 0.dp,
  ) {
    if (failure != S3Failure.NotViewable && failure != S3Failure.PasswordProtected) {
      Button(onClick = onRetry) {
        Text(stringResource(R.string.action_retry))
      }
    }
  }
}
