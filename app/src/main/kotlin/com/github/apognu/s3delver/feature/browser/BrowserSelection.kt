package com.github.apognu.s3delver.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.EntryName
import com.github.apognu.s3delver.data.s3.NameError
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Entry
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.ui.text

enum class BrowserDialog { Delete, Rename, Move, Copy, NewFolder, UploadLink }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
  count: Int,
  canRename: Boolean,
  canCopy: Boolean,
  readOnly: Boolean,
  onClear: () -> Unit,
  onSelectAll: () -> Unit,
  onRename: () -> Unit,
  onDetails: (() -> Unit)?,
  onDownload: () -> Unit,
  onCopy: () -> Unit,
  onMove: () -> Unit,
  onDelete: () -> Unit,
) {
  TopAppBar(
    title = { Text(pluralStringResource(R.plurals.browser_selected, count, count)) },
    navigationIcon = {
      IconButton(onClick = onClear) {
        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.browser_clear_selection))
      }
    },
    actions = {
      IconButton(onClick = onDownload) {
        Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.browser_download))
      }

      if (canCopy) {
        IconButton(onClick = onCopy) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.browser_copy))
        }
      }

      if (!readOnly) {
        IconButton(onClick = onMove) {
          Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = stringResource(R.string.browser_move))
        }

        IconButton(onClick = onDelete) {
          Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
        }
      }

      SelectionMenu(onSelectAll = onSelectAll, onDetails = onDetails, onRename = onRename.takeIf { canRename && !readOnly })
    },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  )
}

@Composable
private fun SelectionMenu(onSelectAll: () -> Unit, onDetails: (() -> Unit)?, onRename: (() -> Unit)?) {
  var open by remember { mutableStateOf(false) }

  Box {
    IconButton(onClick = { open = true }) {
      Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more))
    }

    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      DropdownMenuItem(
        text = { Text(stringResource(R.string.browser_select_all)) },
        leadingIcon = { Icon(Icons.Rounded.SelectAll, contentDescription = null) },
        onClick = {
          open = false
          onSelectAll()
        },
      )

      if (onDetails != null) {
        DropdownMenuItem(
          text = { Text(stringResource(R.string.browser_details)) },
          leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
          onClick = {
            open = false
            onDetails()
          },
        )
      }

      if (onRename != null) {
        DropdownMenuItem(
          text = { Text(stringResource(R.string.browser_rename)) },
          leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
          onClick = {
            open = false
            onRename()
          },
        )
      }
    }
  }
}

@Composable
fun DeleteDialog(entries: List<S3Entry>, onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val single = entries.singleOrNull()

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
    title = {
      Text(
        if (single != null) {
          stringResource(R.string.browser_delete_single, single.name)
        } else {
          pluralStringResource(R.plurals.browser_delete_title, entries.size, entries.size)
        },
      )
    },
    text = { Text(stringResource(R.string.browser_delete_body)) },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun NameDialog(
  title: String,
  label: String,
  confirmLabel: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
  entry: S3Entry? = null,
) {
  val initial = entry?.name.orEmpty()
  val extension = if (entry is S3File) ObjectPath.extension(initial) else ""
  val baseLength = if (extension.isEmpty()) initial.length else initial.length - extension.length - 1
  val name = rememberTextFieldState(initial, TextRange(0, baseLength))
  val value = name.text.toString().trim()
  val error = EntryName.validate(value)
  val valid = error == null && value != initial

  val confirm = {
    if (valid) {
      onConfirm(value)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      DialogTextField(
        state = name,
        label = label,
        error = error?.takeIf { it != NameError.Required }?.let { stringResource(it.message) },
        capitalization = KeyboardCapitalization.None,
        onDone = confirm,
      )
    },
    confirmButton = {
      TextButton(onClick = confirm, enabled = valid) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun DialogTextField(
  state: TextFieldState,
  label: String,
  onDone: () -> Unit,
  error: String? = null,
  capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
) {
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    focusRequester.requestFocus()
  }

  OutlinedTextField(
    state = state,
    label = { Text(label) },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    lineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions = KeyboardOptions(
      capitalization = capitalization,
      autoCorrectEnabled = false,
      imeAction = ImeAction.Done,
    ),
    onKeyboardAction = { onDone() },
    modifier = Modifier
      .fillMaxWidth()
      .focusRequester(focusRequester),
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OperationDialog(operation: OperationState, onCancel: () -> Unit) {
  val total = operation.progress.total

  AlertDialog(
    onDismissRequest = {},
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    title = { Text(stringResource(operation.kind.label)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (total == null || total == 0) {
          LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        } else {
          LinearWavyProgressIndicator(
            progress = { operation.progress.done.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Text(
          text = if (total == null) {
            stringResource(if (operation.kind == OperationKind.Upload) R.string.browser_operation_preparing_upload else R.string.browser_operation_preparing)
          } else {
            pluralStringResource(R.plurals.browser_operation_progress, total, operation.progress.done, total)
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onCancel) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun OpeningDialog(opening: OpeningState, onCancel: () -> Unit) {
  val context = LocalContext.current
  val size = opening.file.size

  AlertDialog(
    onDismissRequest = {},
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    title = { Text(stringResource(R.string.browser_opening, opening.file.name)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (size <= 0) {
          LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        } else {
          LinearWavyProgressIndicator(
            progress = { (opening.transferred.toFloat() / size).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Text(
          text = stringResource(R.string.upload_progress, formatSize(context, opening.transferred), formatSize(context, size)),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onCancel) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun BrowserMessage.text(): String = when (this) {
  is BrowserMessage.RefreshFailed -> failure.text()
  is BrowserMessage.OperationFailed -> failure.text()
  is BrowserMessage.Deleted -> pluralStringResource(R.plurals.browser_deleted, count, count)
  is BrowserMessage.Moved -> pluralStringResource(R.plurals.browser_moved, count, count)
  is BrowserMessage.Copied -> stringResource(R.string.browser_copied, destination)
  is BrowserMessage.CopiesQueued -> pluralStringResource(R.plurals.browser_copies_queued, count, count, destination)
  is BrowserMessage.Renamed -> stringResource(R.string.browser_renamed, name)
  is BrowserMessage.FolderCreated -> stringResource(R.string.browser_folder_created, name)
  BrowserMessage.NothingToUpload -> stringResource(R.string.browser_upload_folder_empty)
  is BrowserMessage.UploadsQueued -> pluralStringResource(R.plurals.browser_uploads_queued, count, count)
  is BrowserMessage.UploadFailed -> stringResource(R.string.notification_upload_failed, name)
  is BrowserMessage.CopyFailed -> stringResource(R.string.notification_copy_failed, name)
  is BrowserMessage.DownloadsQueued -> pluralStringResource(R.plurals.browser_downloads_queued, count, count)
}

private val OperationKind.label: Int
  get() = when (this) {
    OperationKind.Delete -> R.string.browser_operation_delete
    OperationKind.Move -> R.string.browser_operation_move
    OperationKind.Copy -> R.string.browser_operation_copy
    OperationKind.Rename -> R.string.browser_operation_rename
    OperationKind.Upload -> R.string.browser_operation_upload
    OperationKind.Download -> R.string.browser_operation_download
  }

private val NameError.message: Int
  get() = when (this) {
    NameError.Required -> R.string.error_required
    NameError.Slash -> R.string.error_name_slash
    NameError.Reserved -> R.string.error_name_reserved
  }
