package com.github.apognu.s3delver.feature.browser

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.ObjectDetails
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.ui.DenseButton
import com.github.apognu.s3delver.ui.DenseButtonStyle
import com.github.apognu.s3delver.ui.fileIcon
import com.github.apognu.s3delver.ui.text
import kotlinx.coroutines.launch
import java.text.NumberFormat

private data class Property(val label: String, val value: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObjectDetailsSheet(
  state: DetailsState,
  bucketTitle: String,
  currentPath: String,
  onRetry: () -> Unit,
  onView: (() -> Unit)?,
  onOpenWith: () -> Unit,
  onDownload: () -> Unit,
  onShareLink: () -> Unit,
  onShowInFolder: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
  ) {
    ObjectDetailsContent(
      state = state,
      bucketTitle = bucketTitle,
      currentPath = currentPath,
      onRetry = onRetry,
      onView = onView,
      onOpenWith = onOpenWith,
      onDownload = onDownload,
      onShareLink = onShareLink,
      onShowInFolder = onShowInFolder,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ObjectDetailsContent(
  state: DetailsState,
  bucketTitle: String,
  currentPath: String,
  onRetry: () -> Unit,
  onView: (() -> Unit)?,
  onOpenWith: () -> Unit,
  onDownload: () -> Unit,
  onShareLink: () -> Unit,
  onShowInFolder: (String) -> Unit,
) {
  val parent = ObjectPath.parent(state.file.path)
  val properties = state.details?.properties() ?: (emptyList<Property>() to emptyList())
  val error = state.error

  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    modifier = Modifier.fillMaxWidth(),
  ) {
    item(key = "header") {
      Header(
        name = state.file.name,
        path = state.file.path,
        location = listOf(bucketTitle, parent.removeSuffix("/")).filter { it.isNotEmpty() }.joinToString(" / "),
        onView = onView,
        onOpenWith = onOpenWith,
        onDownload = onDownload,
        onShareLink = onShareLink,
        showInFolder = if (parent != currentPath) ({ onShowInFolder(parent) }) else null,
      )
    }

    when {
      state.loading -> item(key = "loading") {
        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
          LoadingIndicator()
        }
      }

      error != null -> item(key = "error") {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(stringResource(R.string.details_error_title), style = MaterialTheme.typography.titleMedium)

          Spacer(Modifier.height(4.dp))

          Text(
            text = error.text(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Spacer(Modifier.height(16.dp))

          Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
          }
        }
      }

      else -> {
        propertyItems("system", properties.first)

        if (properties.second.isNotEmpty()) {
          item(key = "metadata-header") {
            Text(
              text = stringResource(R.string.details_metadata),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 8.dp),
            )
          }

          propertyItems("metadata", properties.second)
        }
      }
    }

    item(key = "bottom") {
      Spacer(Modifier.height(24.dp))
    }
  }
}

@Composable
private fun Header(
  name: String,
  path: String,
  location: String,
  onView: (() -> Unit)?,
  onOpenWith: () -> Unit,
  onDownload: () -> Unit,
  onShareLink: () -> Unit,
  showInFolder: (() -> Unit)?,
) {
  Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      EntryIcon(
        icon = fileIcon(path),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        size = 56.dp,
      )

      Spacer(Modifier.width(16.dp))

      Column(Modifier.weight(1f)) {
        Text(
          text = name,
          style = MaterialTheme.typography.titleLarge,
          maxLines = 3,
          overflow = TextOverflow.MiddleEllipsis,
        )

        Text(
          text = location,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.MiddleEllipsis,
        )
      }
    }

    Spacer(Modifier.height(16.dp))

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (onView != null) {
        DenseButton(
          text = stringResource(R.string.browser_view),
          onClick = onView,
          icon = Icons.Rounded.Visibility,
          style = DenseButtonStyle.Filled,
        )
      }

      DenseButton(
        text = stringResource(R.string.details_open_with),
        onClick = onOpenWith,
        icon = Icons.AutoMirrored.Rounded.OpenInNew,
        style = if (onView == null) DenseButtonStyle.Filled else DenseButtonStyle.Tonal,
      )

      DenseButton(
        text = stringResource(R.string.details_download),
        onClick = onDownload,
        icon = Icons.Rounded.Download,
        style = DenseButtonStyle.Tonal,
      )

      DenseButton(
        text = stringResource(R.string.details_share_link),
        onClick = onShareLink,
        icon = Icons.Rounded.Link,
        style = DenseButtonStyle.Tonal,
      )

      if (showInFolder != null) {
        DenseButton(
          text = stringResource(R.string.details_show_in_folder),
          onClick = showInFolder,
          icon = Icons.Rounded.FolderOpen,
          style = DenseButtonStyle.Tonal,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LazyListScope.propertyItems(group: String, properties: List<Property>) {
  itemsIndexed(properties, key = { _, property -> "$group-${property.label}" }) { index, property ->
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    ListItem(
      onClick = {
        scope.launch {
          clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(property.label, property.value)))
        }
      },
      shapes = ListItemDefaults.segmentedShapes(index, properties.size),
      colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
      overlineContent = { Text(property.label) },
      modifier = Modifier.padding(horizontal = 16.dp),
    ) {
      Text(property.value, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun ObjectDetails.properties(): Pair<List<Property>, List<Property>> {
  val context = LocalContext.current

  val system = listOfNotNull(
    Property(
      stringResource(R.string.details_size),
      stringResource(R.string.details_size_value, formatSize(context, size), NumberFormat.getIntegerInstance().format(size)),
    ),
    lastModified?.let { Property(stringResource(R.string.details_modified), formatDate(context, it)) },
    contentType?.let { Property(stringResource(R.string.details_content_type), it) },
    eTag?.let { Property(stringResource(R.string.details_etag), it) },
    storageClass?.let { Property(stringResource(R.string.details_storage_class), it) },
    cacheControl?.let { Property(stringResource(R.string.details_cache_control), it) },
    contentEncoding?.let { Property(stringResource(R.string.details_content_encoding), it) },
    contentDisposition?.let { Property(stringResource(R.string.details_content_disposition), it) },
    contentLanguage?.let { Property(stringResource(R.string.details_content_language), it) },
    versionId?.takeUnless { it == "null" }?.let { Property(stringResource(R.string.details_version), it) },
    serverSideEncryption?.let { Property(stringResource(R.string.details_encryption), it) },
  )

  return system to metadata.map { (key, value) -> Property(key, value) }
}
