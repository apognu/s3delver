package com.github.apognu.s3delver.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.Endpoint
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Connection
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.feature.folders.FolderPickerActions
import com.github.apognu.s3delver.feature.folders.FolderPickerList
import com.github.apognu.s3delver.feature.folders.FolderPickerState
import com.github.apognu.s3delver.feature.folders.PreviewFolderPickerActions
import com.github.apognu.s3delver.ui.DenseButton
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

enum class DestinationMode(val icon: ImageVector, val title: Int, val confirm: Int, val body: Int) {
  Move(Icons.AutoMirrored.Rounded.DriveFileMove, R.plurals.browser_move_title, R.string.browser_move_here, R.string.browser_move_here_body),
  Copy(Icons.Rounded.ContentCopy, R.plurals.browser_copy_title, R.string.browser_copy_here, R.string.browser_copy_here_body),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DestinationSheet(
  mode: DestinationMode,
  count: Int,
  currentPath: String,
  excluded: Set<String>,
  picker: FolderPickerState,
  actions: FolderPickerActions,
  buckets: List<Bucket>,
  onSelectBucket: (Bucket) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    DestinationSheetContent(
      mode = mode,
      count = count,
      currentPath = currentPath,
      excluded = excluded,
      picker = picker,
      actions = actions,
      buckets = buckets,
      onSelectBucket = onSelectBucket,
      onConfirm = onConfirm,
      onDismiss = onDismiss,
    )
  }
}

@Composable
private fun DestinationSheetContent(
  mode: DestinationMode,
  count: Int,
  currentPath: String,
  excluded: Set<String>,
  picker: FolderPickerState,
  actions: FolderPickerActions,
  buckets: List<Bucket>,
  onSelectBucket: (Bucket) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  var naming by rememberSaveable { mutableStateOf(false) }
  val ready = picker.bucket != null && !picker.loading && picker.error == null
  val bucketTitle = picker.bucket?.title.orEmpty()

  Column(Modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = 24.dp, end = 12.dp),
    ) {
      Icon(
        imageVector = mode.icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )

      Text(
        text = pluralStringResource(mode.title, count, count),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 16.dp),
      )

      IconButton(onClick = { naming = true }, enabled = ready) {
        Icon(Icons.Rounded.CreateNewFolder, contentDescription = stringResource(R.string.browser_new_folder))
      }
    }

    if (mode == DestinationMode.Copy && buckets.size > 1) {
      BucketSelector(selected = picker.bucket, buckets = buckets, onSelect = onSelectBucket)
    }

    Breadcrumbs(bucketTitle = bucketTitle, path = picker.path, onOpenFolder = actions::openFolder)

    // A fixed height keeps the sheet still while navigating between folders of different sizes.
    Box(
      Modifier
        .fillMaxWidth()
        .height(360.dp),
    ) {
      FolderPickerList(
        state = picker,
        emptyTitle = stringResource(R.string.share_no_folders),
        emptyBody = stringResource(mode.body, ObjectPath.name(picker.path).ifEmpty { bucketTitle }),
        actions = actions,
        excluded = excluded,
        itemColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      )
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }

      DenseButton(
        text = stringResource(mode.confirm),
        onClick = onConfirm,
        icon = mode.icon,
        enabled = ready && (mode == DestinationMode.Copy || picker.path != currentPath),
      )
    }
  }

  if (naming) {
    NameDialog(
      title = stringResource(R.string.browser_new_folder),
      label = stringResource(R.string.browser_folder_name),
      confirmLabel = stringResource(R.string.browser_create),
      onConfirm = { name ->
        naming = false
        actions.createFolder(name)
      },
      onDismiss = { naming = false },
    )
  }
}

@Composable
private fun BucketSelector(selected: Bucket?, buckets: List<Bucket>, onSelect: (Bucket) -> Unit) {
  var open by remember { mutableStateOf(false) }

  Box(Modifier.padding(horizontal = 24.dp)) {
    AssistChip(
      onClick = { open = true },
      label = { Text(selected?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
      leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
      trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = stringResource(R.string.browser_copy_bucket)) },
    )

    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      buckets.forEach { bucket ->
        DropdownMenuItem(
          text = {
            Column {
              Text(bucket.title, maxLines = 1, overflow = TextOverflow.Ellipsis)

              Text(
                text = listOfNotNull(
                  Endpoint.host(bucket.connection.endpoint),
                  stringResource(R.string.bucket_read_only).takeIf { bucket.readOnly },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
          trailingIcon = {
            if (bucket.id == selected?.id) {
              Icon(Icons.Rounded.Check, contentDescription = null)
            }
          },
          enabled = !bucket.readOnly,
          onClick = {
            open = false
            onSelect(bucket)
          },
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun DestinationSheetPreview() {
  val bucket = Bucket(
    id = 1,
    displayName = "",
    connection = S3Connection("http://s3.dev.lan:7070", "us-east-1", "key", "secret", pathStyle = true),
    name = "ducklake",
    rootPrefix = "",
  )

  S3DelverTheme(dynamicColor = false) {
    Surface {
      DestinationSheetContent(
        mode = DestinationMode.Copy,
        count = 2,
        currentPath = "warehouse/",
        excluded = setOf("warehouse/events/"),
        picker = FolderPickerState(
          bucket = bucket,
          path = "warehouse/",
          folders = listOf(S3Folder("warehouse/events/"), S3Folder("warehouse/snapshots/")),
        ),
        actions = PreviewFolderPickerActions,
        buckets = listOf(bucket, bucket.copy(id = 2, name = "backups", readOnly = true)),
        onSelectBucket = {},
        onConfirm = {},
        onDismiss = {},
      )
    }
  }
}
