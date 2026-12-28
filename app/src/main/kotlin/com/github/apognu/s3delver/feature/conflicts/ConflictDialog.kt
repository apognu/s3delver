package com.github.apognu.s3delver.feature.conflicts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.ConflictChoice
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

@Composable
fun ConflictDialog(resolver: ConflictResolver) {
  val prompt by resolver.prompt.collectAsStateWithLifecycle()

  prompt?.let { ConflictDialog(prompt = it, onChoose = resolver::choose, onCancel = resolver::cancel) }
}

@Composable
private fun ConflictDialog(prompt: ConflictPrompt, onChoose: (ConflictChoice, Boolean) -> Unit, onCancel: () -> Unit) {
  var all by rememberSaveable { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onCancel,
    properties = DialogProperties(dismissOnClickOutside = false),
    icon = { Icon(Icons.Rounded.FileCopy, contentDescription = null) },
    title = { Text(stringResource(R.string.conflict_title, prompt.name)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.conflict_body))

        if (prompt.others > 0) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .toggleable(value = all, role = Role.Checkbox, onValueChange = { all = it })
              .padding(vertical = 12.dp),
          ) {
            Checkbox(checked = all, onCheckedChange = null)

            Text(
              text = pluralStringResource(R.plurals.conflict_apply_to_all, prompt.others, prompt.others),
              modifier = Modifier.padding(start = 12.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onChoose(ConflictChoice.Skip, all) }) {
        Text(stringResource(R.string.conflict_skip))
      }

      TextButton(onClick = { onChoose(ConflictChoice.KeepBoth, all) }) {
        Text(stringResource(R.string.conflict_keep_both))
      }

      TextButton(onClick = { onChoose(ConflictChoice.Replace, all) }) {
        Text(stringResource(R.string.conflict_replace), color = MaterialTheme.colorScheme.error)
      }
    },
  )
}

@Preview
@Composable
private fun ConflictDialogPreview() {
  S3DelverTheme(dynamicColor = false) {
    ConflictDialog(prompt = ConflictPrompt("photos/beach.jpg", others = 3), onChoose = { _, _ -> }, onCancel = {})
  }
}
