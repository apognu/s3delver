package com.github.apognu.s3delver.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.CreateNewFolder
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.feature.folders.FolderPickerActions
import com.github.apognu.s3delver.feature.folders.FolderPickerList
import com.github.apognu.s3delver.feature.folders.FolderPickerState
import com.github.apognu.s3delver.feature.folders.PreviewFolderPickerActions
import com.github.apognu.s3delver.ui.DenseButton
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveSheet(
  count: Int,
  bucketTitle: String,
  currentPath: String,
  excluded: Set<String>,
  picker: FolderPickerState,
  actions: FolderPickerActions,
  onMove: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    MoveSheetContent(
      count = count,
      bucketTitle = bucketTitle,
      currentPath = currentPath,
      excluded = excluded,
      picker = picker,
      actions = actions,
      onMove = onMove,
      onDismiss = onDismiss,
    )
  }
}

@Composable
private fun MoveSheetContent(
  count: Int,
  bucketTitle: String,
  currentPath: String,
  excluded: Set<String>,
  picker: FolderPickerState,
  actions: FolderPickerActions,
  onMove: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var naming by rememberSaveable { mutableStateOf(false) }
  val ready = !picker.loading && picker.error == null

  Column(Modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = 24.dp, end = 12.dp),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.DriveFileMove,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )

      Text(
        text = pluralStringResource(R.plurals.browser_move_title, count, count),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 16.dp),
      )

      IconButton(onClick = { naming = true }, enabled = ready) {
        Icon(Icons.Rounded.CreateNewFolder, contentDescription = stringResource(R.string.browser_new_folder))
      }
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
        emptyBody = stringResource(R.string.browser_move_here_body, ObjectPath.name(picker.path).ifEmpty { bucketTitle }),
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
        text = stringResource(R.string.browser_move_here),
        onClick = { onMove(picker.path) },
        icon = Icons.AutoMirrored.Rounded.DriveFileMove,
        enabled = ready && picker.path != currentPath,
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

@Preview(showBackground = true)
@Composable
private fun MoveSheetPreview() {
  S3DelverTheme(dynamicColor = false) {
    Surface {
      MoveSheetContent(
        count = 2,
        bucketTitle = "Lake",
        currentPath = "warehouse/",
        excluded = setOf("warehouse/events/"),
        picker = FolderPickerState(
          path = "warehouse/",
          folders = listOf(S3Folder("warehouse/events/"), S3Folder("warehouse/snapshots/")),
        ),
        actions = PreviewFolderPickerActions,
        onMove = {},
        onDismiss = {},
      )
    }
  }
}
