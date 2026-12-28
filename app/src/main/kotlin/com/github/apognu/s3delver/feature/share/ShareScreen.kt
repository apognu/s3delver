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
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.github.apognu.s3delver.feature.browser.NameDialog
import com.github.apognu.s3delver.feature.browser.Placeholder
import com.github.apognu.s3delver.feature.conflicts.ConflictDialog
import com.github.apognu.s3delver.feature.folders.FolderPickerActions
import com.github.apognu.s3delver.feature.folders.FolderPickerList
import com.github.apognu.s3delver.feature.folders.FolderPickerState
import com.github.apognu.s3delver.feature.folders.PreviewFolderPickerActions
import com.github.apognu.s3delver.ui.DenseButton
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
    pickerActions = viewModel.navigator,
    onUp = viewModel::up,
    onSelectBucket = viewModel::selectBucket,
    onUpload = { viewModel.upload(uris) },
    onDismissUploadError = viewModel::dismissUploadError,
  )

  ConflictDialog(viewModel.conflicts)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShareContent(
  state: ShareState,
  count: Int,
  pickerActions: FolderPickerActions,
  onClose: () -> Unit,
  onUp: () -> Unit,
  onSelectBucket: (Bucket) -> Unit,
  onUpload: () -> Unit,
  onDismissUploadError: () -> Unit,
) {
  val bucket = state.bucket
  val picker = state.picker
  val ready = !picker.loading && picker.error == null
  val snackbarHostState = remember { SnackbarHostState() }
  val uploadError = state.uploadError?.text()
  var naming by rememberSaveable { mutableStateOf(false) }

  BackHandler(enabled = bucket != null, onBack = onUp)

  LaunchedEffect(uploadError) {
    if (uploadError != null) {
      snackbarHostState.showSnackbar(uploadError)
      onDismissUploadError()
    }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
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
          actions = {
            if (bucket != null) {
              IconButton(onClick = { naming = true }, enabled = ready) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = stringResource(R.string.browser_new_folder))
              }
            }
          },
        )

        if (bucket != null) {
          Breadcrumbs(bucketTitle = bucket.title, path = picker.path, onOpenFolder = pickerActions::openFolder)
        }
      }
    },
    bottomBar = {
      if (bucket != null) {
        UploadBar(preparing = state.preparing, enabled = ready, onUpload = onUpload)
      }
    },
  ) { padding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(top = padding.calculateTopPadding()),
    ) {
      val buckets = state.buckets
      val bottomPadding = padding.calculateBottomPadding()

      when {
        buckets == null -> LoadingIndicator(Modifier.align(Alignment.Center))

        bucket == null && buckets.isEmpty() -> Placeholder(
          icon = Icons.Rounded.Inventory2,
          title = stringResource(R.string.share_no_buckets_title),
          body = stringResource(R.string.share_no_buckets_body),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          bottomPadding = bottomPadding,
        )

        bucket == null -> BucketList(buckets = buckets, bottomPadding = bottomPadding, onSelect = onSelectBucket)

        else -> FolderPickerList(
          state = picker,
          emptyTitle = stringResource(R.string.share_no_folders),
          emptyBody = stringResource(R.string.share_upload_here_body, ObjectPath.name(picker.path).ifEmpty { bucket.title }),
          actions = pickerActions,
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 16.dp),
        )
      }
    }
  }

  if (naming) {
    NameDialog(
      title = stringResource(R.string.browser_new_folder),
      label = stringResource(R.string.browser_folder_name),
      confirmLabel = stringResource(R.string.browser_create),
      onConfirm = { name ->
        naming = false
        pickerActions.createFolder(name)
      },
      onDismiss = { naming = false },
    )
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
        enabled = !bucket.readOnly,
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
            text = listOfNotNull(
              bucket.name,
              Endpoint.host(bucket.connection.endpoint),
              stringResource(R.string.bucket_read_only).takeIf { bucket.readOnly },
            ).joinToString(" · "),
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

@Composable
private fun UploadBar(preparing: Boolean, enabled: Boolean, onUpload: () -> Unit) {
  Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
    Column {
      HorizontalDivider()

      DenseButton(
        text = stringResource(R.string.share_upload_here),
        onClick = onUpload,
        icon = Icons.Rounded.Upload,
        enabled = enabled && !preparing,
        loading = preparing,
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(16.dp),
      )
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
      pickerActions = PreviewFolderPickerActions,
      onClose = {},
      onUp = {},
      onSelectBucket = {},
      onUpload = {},
      onDismissUploadError = {},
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
        picker = FolderPickerState(
          bucket = previewBucket,
          path = "warehouse/",
          folders = listOf(S3Folder("warehouse/events/"), S3Folder("warehouse/snapshots/")),
        ),
      ),
      count = 1,
      pickerActions = PreviewFolderPickerActions,
      onClose = {},
      onUp = {},
      onSelectBucket = {},
      onUpload = {},
      onDismissUploadError = {},
    )
  }
}
