package com.github.apognu.s3delver.feature.browser

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.ui.fileIcon

fun formatSize(context: Context, size: Long): String = Formatter.formatShortFileSize(context, size)

fun formatDate(context: Context, millis: Long): String = DateUtils.formatDateTime(
  context,
  millis,
  DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderItem(
  folder: S3Folder,
  shapes: ListItemShapes,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  location: String? = null,
  selected: Boolean = false,
  selecting: Boolean = false,
  onLongClick: (() -> Unit)? = null,
) {
  ListItem(
    selected = selected,
    onClick = onClick,
    onLongClick = onLongClick,
    shapes = shapes,
    colors = entryColors(),
    modifier = modifier,
    leadingContent = {
      SelectableEntryIcon(
        icon = Icons.Rounded.Folder,
        selected = selected,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    },
    supportingContent = location?.let {
      { Text(it, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
    },
    trailingContent = {
      if (!selecting) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
      }
    },
  ) {
    Text(folder.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FileItem(
  file: S3File,
  shapes: ListItemShapes,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  location: String? = null,
  selected: Boolean = false,
  onLongClick: (() -> Unit)? = null,
) {
  val context = LocalContext.current

  val details = if (location != null) {
    listOf(location, formatSize(context, file.size))
  } else {
    listOfNotNull(formatSize(context, file.size), file.lastModified?.let { formatDate(context, it) })
  }

  ListItem(
    selected = selected,
    onClick = onClick,
    onLongClick = onLongClick,
    shapes = shapes,
    colors = entryColors(),
    modifier = modifier,
    leadingContent = {
      SelectableEntryIcon(
        icon = fileIcon(file.path),
        selected = selected,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    },
    supportingContent = {
      Text(details.joinToString(" · "), maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
    },
  ) {
    Text(file.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun entryColors() = ListItemDefaults.segmentedColors(
  containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
  selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
  selectedSupportingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
)

@Composable
private fun SelectableEntryIcon(
  icon: ImageVector,
  selected: Boolean,
  containerColor: Color,
  contentColor: Color,
) {
  Crossfade(targetState = selected, label = "entry-icon") { checked ->
    if (checked) {
      EntryIcon(
        icon = Icons.Rounded.Check,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      )
    } else {
      EntryIcon(icon = icon, containerColor = containerColor, contentColor = contentColor)
    }
  }
}

@Composable
fun EntryIcon(
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
  size: Dp = 40.dp,
) {
  Box(
    modifier = Modifier
      .size(size)
      .clip(RoundedCornerShape(size * 0.3f))
      .background(containerColor),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(size * 0.6f))
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Placeholder(
  icon: ImageVector,
  title: String,
  body: String,
  containerColor: Color,
  contentColor: Color,
  bottomPadding: Dp,
  action: @Composable () -> Unit = {},
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(start = 32.dp, end = 32.dp, bottom = bottomPadding),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier
        .size(120.dp)
        .clip(MaterialShapes.Cookie9Sided.toShape())
        .background(containerColor),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = contentColor)
    }

    Spacer(Modifier.height(24.dp))

    Text(
      text = title,
      style = MaterialTheme.typography.headlineSmall,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(8.dp))

    Text(
      text = body,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(24.dp))

    action()
  }
}
