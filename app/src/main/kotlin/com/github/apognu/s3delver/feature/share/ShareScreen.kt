package com.github.apognu.s3delver.feature.share

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.Endpoint
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Connection
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.feature.browser.Breadcrumbs
import com.github.apognu.s3delver.feature.browser.FolderItem
import com.github.apognu.s3delver.feature.browser.Placeholder
import com.github.apognu.s3delver.ui.text
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

@Composable
fun ShareScreen(
  uris: List<Uri>,
  viewModel: ShareViewModel,
  onClose: () -> Unit,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  ShareContent(
    state = state,
    count = uris.size,
    onClose = onClose,
    onUp = viewModel::up,
    onSelectBucket = viewModel::selectBucket,
    onOpenFolder = viewModel::openFolder,
    onRetry = viewModel::retry,
    onUpload = { viewModel.upload(uris) },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShareContent(
  state: ShareState,
  count: Int,
  onClose: () -> Unit,
  onUp: () -> Unit,
  onSelectBucket: (Bucket) -> Unit,
  onOpenFolder: (String) -> Unit,
  onRetry: () -> Unit,
  onUpload: () -> Unit,
) {
  val bucket = state.bucket

  BackHandler(enabled = bucket != null, onBack = onUp)

  Scaffold(
    topBar = {
      Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        TopAppBar(
          title = { Text(pluralStringResource(R.plurals.share_title, count, count)) },
          subtitle = {
            Text(
              text = bucket?.title ?: stringResource(R.string.share_choose_bucket),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          navigationIcon = {
            if (bucket == null) {
              IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
              }
            } else {
              IconButton(onClick = onUp) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
              }
            }
          },
        )

        if (bucket != null) {
          Breadcrumbs(bucketTitle = bucket.title, path = state.path, onOpenFolder = onOpenFolder)
        }
      }
    },
    bottomBar = {
      if (bucket != null) {
        UploadBar(preparing = state.preparing, enabled = !state.loading && state.error == null, onUpload = onUpload)
      }
    },
  ) { padding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(top = padding.calculateTopPadding()),
    ) {
      val buckets = state.buckets
      val error = state.error
      val bottomPadding = padding.calculateBottomPadding()

      when {
        buckets == null || state.loading -> LoadingIndicator(Modifier.align(Alignment.Center))

        bucket == null && buckets.isEmpty() -> Placeholder(
          icon = Icons.Rounded.Inventory2,
          title = stringResource(R.string.share_no_buckets_title),
          body = stringResource(R.string.share_no_buckets_body),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          bottomPadding = bottomPadding,
        )

        bucket == null -> BucketList(buckets = buckets, bottomPadding = bottomPadding, onSelect = onSelectBucket)

        error != null -> Placeholder(
          icon = Icons.Rounded.CloudOff,
          title = stringResource(R.string.browser_error_title),
          body = error.text(),
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          bottomPadding = bottomPadding,
        ) {
          Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
          }
        }

        state.folders.isEmpty() -> Placeholder(
          icon = Icons.Rounded.FolderOpen,
          title = stringResource(R.string.share_no_folders),
          body = stringResource(R.string.share_upload_here_body, ObjectPath.name(state.path).ifEmpty { bucket.title }),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          bottomPadding = bottomPadding,
        )

        else -> FolderList(folders = state.folders, bottomPadding = bottomPadding, onOpen = onOpenFolder)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BucketList(buckets: List<Bucket>, bottomPadding: Dp, onSelect: (Bucket) -> Unit) {
  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    modifier = Modifier.fillMaxSize(),
  ) {
    itemsIndexed(buckets, key = { _, bucket -> bucket.id }) { index, bucket ->
      ListItem(
        onClick = { onSelect(bucket) },
        shapes = ListItemDefaults.segmentedShapes(index, buckets.size),
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        leadingContent = {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(MaterialShapes.Cookie6Sided.toShape())
              .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
          }
        },
        supportingContent = {
          Text(
            text = "${bucket.name} · ${Endpoint.host(bucket.connection.endpoint)}",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
      ) {
        Text(bucket.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderList(folders: List<S3Folder>, bottomPadding: Dp, onOpen: (String) -> Unit) {
  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    modifier = Modifier.fillMaxSize(),
  ) {
    itemsIndexed(folders, key = { _, folder -> folder.path }) { index, folder ->
      FolderItem(
        folder = folder,
        shapes = ListItemDefaults.segmentedShapes(index, folders.size),
        onClick = { onOpen(folder.path) },
      )
    }
  }
}

@Composable
private fun UploadBar(preparing: Boolean, enabled: Boolean, onUpload: () -> Unit) {
  Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
    Column {
      HorizontalDivider()

      Button(
        onClick = onUpload,
        enabled = enabled && !preparing,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(16.dp),
      ) {
        if (preparing) {
          CircularProgressIndicator(Modifier.size(ButtonDefaults.IconSize), strokeWidth = 2.dp)
        } else {
          Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        }

        Text(stringResource(R.string.share_upload_here), modifier = Modifier.padding(start = ButtonDefaults.IconSpacing))
      }
    }
  }
}

private val previewBucket = Bucket(
  id = 1,
  displayName = "Lake",
  connection = S3Connection("http://s3.dev.lan:7070", "us-east-1", "key", "secret", pathStyle = true),
  name = "ducklake",
  rootPrefix = "",
)

@Preview(showBackground = true)
@Composable
private fun ShareBucketsPreview() {
  S3DelverTheme(dynamicColor = false) {
    ShareContent(
      state = ShareState(buckets = listOf(previewBucket, previewBucket.copy(id = 2, displayName = "Backups", name = "backups"))),
      count = 3,
      onClose = {},
      onUp = {},
      onSelectBucket = {},
      onOpenFolder = {},
      onRetry = {},
      onUpload = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun ShareFoldersPreview() {
  S3DelverTheme(dynamicColor = false) {
    ShareContent(
      state = ShareState(
        buckets = listOf(previewBucket),
        bucket = previewBucket,
        path = "warehouse/",
        folders = listOf(S3Folder("warehouse/events/"), S3Folder("warehouse/snapshots/")),
      ),
      count = 1,
      onClose = {},
      onUp = {},
      onSelectBucket = {},
      onOpenFolder = {},
      onRetry = {},
      onUpload = {},
    )
  }
}
