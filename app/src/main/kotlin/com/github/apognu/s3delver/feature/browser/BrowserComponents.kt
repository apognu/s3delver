package com.github.apognu.s3delver.feature.browser

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import com.github.apognu.s3delver.data.db.TransferDirection
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.github.apognu.s3delver.data.images.ObjectThumbnail
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.data.transfers.Transfer
import com.github.apognu.s3delver.data.transfers.TransferStatus
import com.github.apognu.s3delver.ui.fileIcon

private const val DISABLED_ALPHA = 0.38f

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
  enabled: Boolean = true,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
  onLongClick: (() -> Unit)? = null,
) {
  ListItem(
    selected = selected,
    onClick = onClick,
    enabled = enabled,
    onLongClick = onLongClick,
    shapes = shapes,
    colors = entryColors(containerColor),
    modifier = modifier,
    leadingContent = {
      SelectableEntryIcon(
        icon = Icons.Rounded.Folder,
        selected = selected,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA),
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
  thumbnail: ObjectThumbnail? = null,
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
        thumbnail = thumbnail,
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
private fun entryColors(containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow) = ListItemDefaults.segmentedColors(
  containerColor = containerColor,
  disabledContainerColor = containerColor,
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
  modifier: Modifier = Modifier,
  thumbnail: ObjectThumbnail? = null,
) {
  Crossfade(targetState = selected, label = "entry-icon", modifier = modifier) { checked ->
    if (checked) {
      EntryIcon(
        icon = Icons.Rounded.Check,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      )
    } else {
      EntryIcon(icon = icon, containerColor = containerColor, contentColor = contentColor, thumbnail = thumbnail)
    }
  }
}

@Composable
fun EntryIcon(
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
  size: Dp = 40.dp,
  thumbnail: ObjectThumbnail? = null,
) {
  // Transparent images would otherwise let the icon show through.
  var covered by remember(thumbnail?.key) { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .size(size)
      .clip(RoundedCornerShape(size * 0.3f))
      .background(containerColor),
    contentAlignment = Alignment.Center,
  ) {
    if (!covered) {
      Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(size * 0.6f))
    }

    if (thumbnail != null) {
      AsyncImage(
        model = thumbnail,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onSuccess = { covered = true },
        modifier = Modifier.fillMaxSize(),
      )
    }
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

val TransferDirection.icon: ImageVector
  get() = when (this) {
    TransferDirection.Upload -> Icons.Rounded.Upload
    TransferDirection.Download -> Icons.Rounded.Download
    TransferDirection.Copy -> Icons.Rounded.ContentCopy
  }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UploadItem(
  upload: Transfer,
  shapes: ListItemShapes,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val fraction = upload.fraction

  val status = when {
    upload.status == TransferStatus.Queued -> stringResource(R.string.upload_waiting)
    upload.total != null -> stringResource(R.string.upload_progress, formatSize(context, upload.transferred), formatSize(context, upload.total))
    else -> formatSize(context, upload.transferred)
  }

  ListItem(
    shapes = shapes,
    colors = entryColors(),
    modifier = modifier,
    leadingContent = {
      EntryIcon(
        icon = upload.direction.icon,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      )
    },
    supportingContent = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(status, maxLines = 1)

        if (upload.status == TransferStatus.Running && fraction != null) {
          LinearWavyProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        } else {
          LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
      }
    },
    trailingContent = {
      IconButton(onClick = onCancel) {
        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.transfers_cancel))
      }
    },
  ) {
    Text(upload.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
  }
}

@Composable
fun Breadcrumbs(
  bucketTitle: String,
  path: String,
  onOpenFolder: (String) -> Unit,
) {
  val ancestors = ObjectPath.ancestors(path)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState(), reverseScrolling = true)
      .padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ancestors.forEachIndexed { index, ancestor ->
      val current = index == ancestors.lastIndex

      if (index > 0) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      TextButton(
        onClick = { onOpenFolder(ancestor) },
        enabled = !current,
        contentPadding = PaddingValues(horizontal = 8.dp),
        colors = ButtonDefaults.textButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurface),
      ) {
        if (index == 0) {
          Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
        }

        Text(
          text = if (index == 0) bucketTitle else ObjectPath.name(ancestor),
          maxLines = 1,
        )
      }
    }
  }
}
