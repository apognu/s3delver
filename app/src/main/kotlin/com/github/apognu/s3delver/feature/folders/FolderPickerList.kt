package com.github.apognu.s3delver.feature.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.feature.browser.FolderItem
import com.github.apognu.s3delver.feature.browser.Placeholder
import com.github.apognu.s3delver.ui.text

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderPickerList(
  state: FolderPickerState,
  emptyTitle: String,
  emptyBody: String,
  actions: FolderPickerActions,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  excluded: Set<String> = emptySet(),
  itemColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
  val error = state.error

  Box(modifier.fillMaxSize()) {
    when {
      state.loading -> LoadingIndicator(Modifier.align(Alignment.Center))

      error != null -> Placeholder(
        icon = Icons.Rounded.CloudOff,
        title = stringResource(R.string.browser_error_title),
        body = error.text(),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        bottomPadding = contentPadding.calculateBottomPadding(),
      ) {
        Button(onClick = actions::retry) {
          Text(stringResource(R.string.action_retry))
        }
      }

      state.folders.isEmpty() -> Placeholder(
        icon = Icons.Rounded.FolderOpen,
        title = emptyTitle,
        body = emptyBody,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        bottomPadding = contentPadding.calculateBottomPadding(),
      )

      else -> LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = Modifier.fillMaxSize(),
      ) {
        itemsIndexed(state.folders, key = { _, folder -> folder.path }) { index, folder ->
          FolderItem(
            folder = folder,
            shapes = ListItemDefaults.segmentedShapes(index, state.folders.size),
            enabled = folder.path !in excluded,
            containerColor = itemColor,
            onClick = { actions.openFolder(folder.path) },
          )
        }
      }
    }
  }
}
