package com.github.apognu.s3delver.feature.transfers

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.transfers.DEFAULT_CONTENT_TYPE
import com.github.apognu.s3delver.data.transfers.Transfer
import com.github.apognu.s3delver.data.transfers.TransferStatus
import com.github.apognu.s3delver.feature.browser.EntryIcon
import com.github.apognu.s3delver.feature.browser.Placeholder
import com.github.apognu.s3delver.feature.browser.formatSize
import com.github.apognu.s3delver.feature.browser.icon
import com.github.apognu.s3delver.ui.text
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import java.util.UUID

@Composable
fun TransfersScreen(
  onBack: () -> Unit,
  onOpenFolder: (Long, String) -> Unit,
  viewModel: TransfersViewModel = hiltViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val context = LocalContext.current

  TransfersContent(
    state = state,
    onBack = onBack,
    onOpen = { transfer ->
      when (transfer.direction) {
        TransferDirection.Upload, TransferDirection.Copy -> onOpenFolder(transfer.bucketId, ObjectPath.parent(transfer.path))
        TransferDirection.Download -> context.view(transfer.uri, transfer.contentType)
      }
    },
    onCancel = viewModel::cancel,
    onRetry = viewModel::retry,
    onReplace = viewModel::replace,
    onClearFinished = viewModel::clearFinished,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TransfersContent(
  state: TransfersState,
  onBack: () -> Unit,
  onOpen: (Transfer) -> Unit,
  onCancel: (UUID) -> Unit,
  onRetry: (UUID) -> Unit,
  onReplace: (UUID) -> Unit,
  onClearFinished: () -> Unit,
) {
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  Scaffold(
    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      LargeFlexibleTopAppBar(
        title = { Text(stringResource(R.string.transfers_title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
          }
        },
        actions = {
          if (state.finished.isNotEmpty()) {
            IconButton(onClick = onClearFinished) {
              Icon(Icons.Rounded.ClearAll, contentDescription = stringResource(R.string.transfers_clear))
            }
          }
        },
        scrollBehavior = scrollBehavior,
      )
    },
  ) { padding ->
    when {
      state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        LoadingIndicator()
      }

      state.active.isEmpty() && state.finished.isEmpty() -> Box(Modifier.padding(top = padding.calculateTopPadding())) {
        Placeholder(
          icon = Icons.Rounded.SwapVert,
          title = stringResource(R.string.transfers_empty_title),
          body = stringResource(R.string.transfers_empty_body),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          bottomPadding = padding.calculateBottomPadding(),
        )
      }

      else -> LazyColumn(
        contentPadding = PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = padding.calculateTopPadding(),
          bottom = padding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = Modifier.fillMaxSize(),
      ) {
        section(R.string.transfers_active, state.active, state, onOpen, onCancel, onRetry, onReplace)
        section(R.string.transfers_finished, state.finished, state, onOpen, onCancel, onRetry, onReplace)
      }
    }
  }
}

private fun LazyListScope.section(
  title: Int,
  transfers: List<Transfer>,
  state: TransfersState,
  onOpen: (Transfer) -> Unit,
  onCancel: (UUID) -> Unit,
  onRetry: (UUID) -> Unit,
  onReplace: (UUID) -> Unit,
) {
  if (transfers.isEmpty()) return

  item(key = "header-$title") {
    Text(
      text = stringResource(title),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier
        .animateItem()
        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
  }

  itemsIndexed(transfers, key = { _, transfer -> transfer.id }) { index, transfer ->
    TransferItem(
      transfer = transfer,
      bucketTitle = state.bucketTitles[transfer.bucketId].orEmpty(),
      index = index,
      count = transfers.size,
      onOpen = { onOpen(transfer) },
      onCancel = { onCancel(transfer.id) },
      onRetry = { onRetry(transfer.id) },
      onReplace = { onReplace(transfer.id) },
      modifier = Modifier.animateItem(),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TransferItem(
  transfer: Transfer,
  bucketTitle: String,
  index: Int,
  count: Int,
  onOpen: () -> Unit,
  onCancel: () -> Unit,
  onRetry: () -> Unit,
  onReplace: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val failed = transfer.status == TransferStatus.Failed
  val fraction = transfer.fraction

  ListItem(
    onClick = onOpen,
    enabled = transfer.status == TransferStatus.Succeeded,
    shapes = ListItemDefaults.segmentedShapes(index, count),
    colors = ListItemDefaults.segmentedColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
      disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
      disabledContentColor = MaterialTheme.colorScheme.onSurface,
      disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      disabledLeadingContentColor = MaterialTheme.colorScheme.onSurface,
      disabledTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    modifier = modifier,
    leadingContent = {
      EntryIcon(
        icon = transfer.direction.icon,
        containerColor = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
      )
    },
    supportingContent = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(transfer.status(bucketTitle), maxLines = 2, overflow = TextOverflow.Ellipsis)

        when {
          transfer.status == TransferStatus.Running && fraction != null ->
            LinearWavyProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())

          transfer.status.active -> LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
      }
    },
    trailingContent = {
      when {
        transfer.status.active -> IconButton(onClick = onCancel) {
          Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.transfers_cancel))
        }

        transfer.failure is S3Failure.AlreadyExists -> TextButton(onClick = onReplace) {
          Text(stringResource(R.string.conflict_replace))
        }

        failed -> IconButton(onClick = onRetry) {
          Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.transfers_retry))
        }
      }
    },
  ) {
    Text(transfer.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
  }
}

@Composable
private fun Transfer.status(bucketTitle: String): String {
  val context = LocalContext.current

  return when (status) {
    TransferStatus.Queued -> stringResource(R.string.transfers_waiting, bucketTitle)

    TransferStatus.Running -> {
      val progress = total?.let { stringResource(R.string.upload_progress, formatSize(context, transferred), formatSize(context, it)) }
        ?: formatSize(context, transferred)

      stringResource(R.string.transfers_running, progress, bucketTitle)
    }

    TransferStatus.Succeeded -> stringResource(
      when (direction) {
        TransferDirection.Upload -> R.string.transfers_uploaded
        TransferDirection.Download -> R.string.transfers_downloaded
        TransferDirection.Copy -> R.string.transfers_copied
      },
      bucketTitle,
      formatSize(context, total ?: transferred),
    )

    TransferStatus.Failed -> stringResource(R.string.transfers_failed, failure?.text() ?: stringResource(R.string.s3_error_unknown))

    TransferStatus.Cancelled -> stringResource(R.string.transfers_cancelled)
  }
}

private fun Context.view(uri: Uri, contentType: String?) {
  val intent = Intent(Intent.ACTION_VIEW)
    .setDataAndType(uri, contentType ?: DEFAULT_CONTENT_TYPE)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

  try {
    startActivity(Intent.createChooser(intent, getString(R.string.browser_open_with)))
  } catch (_: ActivityNotFoundException) {
    Toast.makeText(this, R.string.browser_no_app, Toast.LENGTH_SHORT).show()
  }
}

private fun previewTransfer(name: String, direction: TransferDirection, status: TransferStatus, transferred: Long = 0) = Transfer(
  id = UUID.nameUUIDFromBytes(name.toByteArray()),
  direction = direction,
  bucketId = 1,
  path = "warehouse/$name",
  uri = Uri.EMPTY,
  contentType = null,
  status = status,
  transferred = transferred,
  total = 48_234_112,
  failure = if (status == TransferStatus.Failed) S3Failure.Timeout else null,
)

@Preview(showBackground = true)
@Composable
private fun TransfersPreview() {
  S3DelverTheme(dynamicColor = false) {
    TransfersContent(
      state = TransfersState(
        loading = false,
        active = listOf(
          previewTransfer("catalog.duckdb", TransferDirection.Download, TransferStatus.Running, 12_000_000),
          previewTransfer("cover.png", TransferDirection.Upload, TransferStatus.Queued),
        ),
        finished = listOf(
          previewTransfer("README.md", TransferDirection.Upload, TransferStatus.Succeeded),
          previewTransfer("export.parquet", TransferDirection.Download, TransferStatus.Failed),
          previewTransfer("notes.txt", TransferDirection.Download, TransferStatus.Cancelled),
        ),
        bucketTitles = mapOf(1L to "Lake"),
      ),
      onBack = {},
      onOpen = {},
      onCancel = {},
      onRetry = {},
      onReplace = {},
      onClearFinished = {},
    )
  }
}
