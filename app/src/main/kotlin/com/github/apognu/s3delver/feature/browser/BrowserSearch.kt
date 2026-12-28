package com.github.apognu.s3delver.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.ui.text
import java.text.NumberFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTopBar(
  query: TextFieldState,
  folderTitle: String,
  search: SearchState,
  onClose: () -> Unit,
  onRecursiveChange: (Boolean) -> Unit,
) {
  val focusRequester = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current

  LaunchedEffect(Unit) {
    focusRequester.requestFocus()
  }

  Column {
    TopAppBar(
      navigationIcon = {
        IconButton(onClick = onClose) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.browser_search_close))
        }
      },
      title = {
        TextField(
          state = query,
          placeholder = { Text(stringResource(R.string.browser_search_placeholder, folderTitle)) },
          lineLimits = TextFieldLineLimits.SingleLine,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          onKeyboardAction = { keyboard?.hide() },
          colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        )
      },
      actions = {
        if (query.text.isNotEmpty()) {
          IconButton(onClick = { query.clearText() }) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.browser_search_clear))
          }
        }
      },
    )

    Row(Modifier.padding(horizontal = 16.dp)) {
      FilterChip(
        selected = search.recursive,
        onClick = { onRecursiveChange(!search.recursive) },
        label = { Text(stringResource(R.string.browser_search_subfolders)) },
        leadingIcon = if (search.recursive) {
          { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
          null
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchResults(
  state: BrowserState,
  bottomPadding: Dp,
  onOpenFolder: (String) -> Unit,
  onOpenFile: (S3File) -> Unit,
  onLongPressFile: (S3File) -> Unit,
  onStop: () -> Unit,
) {
  val search = state.search
  val error = search.error
  val idle = !search.searching && search.scanned == 0

  Column(Modifier.fillMaxSize()) {
    if (search.recursive && search.query.isNotEmpty()) {
      SearchStatus(search = search, onStop = onStop)
    }

    when {
      error != null -> Placeholder(
        icon = Icons.Rounded.SearchOff,
        title = stringResource(R.string.browser_search_failed),
        body = error.text(),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        bottomPadding = bottomPadding,
      )

      search.results.isEmpty() && (!search.recursive || (!search.searching && !idle)) -> Placeholder(
        icon = Icons.Rounded.SearchOff,
        title = stringResource(R.string.browser_search_empty_title),
        body = stringResource(R.string.browser_search_empty_body, search.query),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        bottomPadding = bottomPadding,
      )

      else -> LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 16.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = Modifier.fillMaxSize(),
      ) {
        itemsIndexed(
          items = search.results,
          key = { _, entry -> entry.path },
          contentType = { _, entry -> entry::class },
        ) { index, entry ->
          val shapes = ListItemDefaults.segmentedShapes(index, search.results.size)
          val location = if (search.recursive) location(entry.path, state.path) else null

          when (entry) {
            is S3Folder -> FolderItem(
              folder = entry,
              shapes = shapes,
              location = location,
              onClick = { onOpenFolder(entry.path) },
            )

            is S3File -> FileItem(
              file = entry,
              shapes = shapes,
              location = location,
              onClick = { onOpenFile(entry) },
              thumbnail = state.thumbnail(entry),
              onLongClick = { onLongPressFile(entry) },
            )
          }
        }

        if (search.truncated) {
          item(key = "truncated") {
            Text(
              text = pluralStringResource(R.plurals.browser_search_truncated, search.results.size, search.results.size),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchStatus(search: SearchState, onStop: () -> Unit) {
  Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = pluralStringResource(
          R.plurals.browser_search_progress,
          search.results.size,
          search.results.size,
          NumberFormat.getIntegerInstance().format(search.scanned),
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )

      Spacer(Modifier.size(8.dp))

      TextButton(onClick = onStop, enabled = search.searching) {
        Text(stringResource(R.string.browser_search_stop))
      }
    }

    LinearWavyProgressIndicator(
      Modifier
        .fillMaxWidth()
        .alpha(if (search.searching) 1f else 0f),
    )
  }
}

private fun location(path: String, base: String): String =
  ObjectPath.parent(path).removePrefix(base).removeSuffix("/").ifEmpty { "." }
