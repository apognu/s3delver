package com.github.apognu.s3delver.feature.buckets.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.Endpoint
import com.github.apognu.s3delver.data.s3.S3Connection
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

@Composable
fun BucketListScreen(
  onAddBucket: () -> Unit,
  onOpenBucket: (Bucket) -> Unit,
  onEditBucket: (Bucket) -> Unit,
  onDuplicateBucket: (Bucket) -> Unit,
  onOpenTransfers: () -> Unit,
  onOpenSettings: () -> Unit,
  viewModel: BucketListViewModel = hiltViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  BucketListContent(
    state = state,
    onAddBucket = onAddBucket,
    onOpenBucket = onOpenBucket,
    onEditBucket = onEditBucket,
    onDuplicateBucket = onDuplicateBucket,
    onOpenTransfers = onOpenTransfers,
    onOpenSettings = onOpenSettings,
    onDeleteBucket = viewModel::delete,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BucketListContent(
  state: BucketListState,
  onAddBucket: () -> Unit,
  onOpenBucket: (Bucket) -> Unit,
  onEditBucket: (Bucket) -> Unit,
  onDuplicateBucket: (Bucket) -> Unit,
  onOpenTransfers: () -> Unit,
  onOpenSettings: () -> Unit,
  onDeleteBucket: (Bucket) -> Unit,
) {
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  var pendingDeletionId by rememberSaveable { mutableStateOf<Long?>(null) }
  val pendingDeletion = state.buckets.find { it.id == pendingDeletionId }

  Scaffold(
    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      LargeFlexibleTopAppBar(
        title = { Text(stringResource(R.string.buckets_title)) },
        actions = {
          IconButton(onClick = onOpenTransfers) {
            Icon(Icons.Rounded.SwapVert, contentDescription = stringResource(R.string.buckets_transfers))
          }

          IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
          }
        },
        scrollBehavior = scrollBehavior,
      )
    },
    floatingActionButton = {
      SmallExtendedFloatingActionButton(
        onClick = onAddBucket,
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        text = { Text(stringResource(R.string.buckets_add)) },
      )
    },
  ) { padding ->
    AnimatedVisibility(visible = !state.loading, enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()), exit = ExitTransition.None) {
      when {
        state.buckets.isEmpty() -> EmptyBuckets(contentPadding = padding)

        else -> LazyColumn(
          contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 96.dp,
          ),
          verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
          modifier = Modifier.fillMaxSize(),
        ) {
          state.groups.forEachIndexed { groupIndex, group ->
            group.title?.let { title ->
              item(key = "header-${group.key}") {
                Text(
                  text = title,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier
                    .animateItem()
                    .padding(start = 16.dp, end = 16.dp, top = if (groupIndex == 0) 0.dp else 16.dp, bottom = 8.dp),
                )
              }
            }

            itemsIndexed(group.buckets, key = { _, bucket -> bucket.id }) { index, bucket ->
              BucketItem(
                bucket = bucket,
                shapes = ListItemDefaults.segmentedShapes(index, group.buckets.size),
                onClick = { onOpenBucket(bucket) },
                onEdit = { onEditBucket(bucket) },
                onDuplicate = { onDuplicateBucket(bucket) },
                onDelete = { pendingDeletionId = bucket.id },
                modifier = Modifier.animateItem(),
              )
            }
          }
        }
      }
    }
  }

  pendingDeletion?.let { bucket ->
    AlertDialog(
      onDismissRequest = { pendingDeletionId = null },
      icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
      title = { Text(stringResource(R.string.buckets_delete_title, bucket.title)) },
      text = { Text(stringResource(if (bucket.shared) R.string.buckets_delete_shared_body else R.string.buckets_delete_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            pendingDeletionId = null
            onDeleteBucket(bucket)
          },
        ) {
          Text(stringResource(R.string.action_delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeletionId = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BucketItem(
  bucket: Bucket,
  shapes: ListItemShapes,
  onClick: () -> Unit,
  onEdit: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var menuOpen by remember { mutableStateOf(false) }

  ListItem(
    onClick = onClick,
    shapes = shapes,
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = modifier,
    leadingContent = {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(MaterialShapes.Cookie6Sided.toShape())
          .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Inventory2,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    },
    supportingContent = {
      val details = listOfNotNull(bucket.label, Endpoint.host(bucket.connection.endpoint))

      Text(details.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
    },
    trailingContent = {
      Box {
        IconButton(onClick = { menuOpen = true }) {
          Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more))
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_edit)) },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            onClick = {
              menuOpen = false
              onEdit()
            },
          )

          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_duplicate)) },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
            onClick = {
              menuOpen = false
              onDuplicate()
            },
          )

          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete)) },
            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
            onClick = {
              menuOpen = false
              onDelete()
            },
          )
        }
      }
    },
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(bucket.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))

      if (bucket.readOnly) {
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = stringResource(R.string.bucket_read_only),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyBuckets(contentPadding: PaddingValues) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(contentPadding)
      .padding(horizontal = 32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier
        .size(144.dp)
        .clip(MaterialShapes.Cookie9Sided.toShape())
        .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Inventory2,
        contentDescription = null,
        modifier = Modifier.size(64.dp),
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }

    Spacer(Modifier.height(32.dp))

    Text(
      text = stringResource(R.string.buckets_empty_title),
      style = MaterialTheme.typography.headlineSmall,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(8.dp))

    Text(
      text = stringResource(R.string.buckets_empty_body),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun BucketListEmptyPreview() {
  S3DelverTheme(dynamicColor = false) {
    BucketListContent(
      state = BucketListState(loading = false),
      onAddBucket = {},
      onOpenBucket = {},
      onEditBucket = {},
      onDuplicateBucket = {},
      onOpenTransfers = {},
      onOpenSettings = {},
      onDeleteBucket = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun BucketListPreview() {
  val connection = S3Connection("http://s3.dev.lan:7070", "us-east-1", "key", "secret", pathStyle = true)

  S3DelverTheme(dynamicColor = false) {
    BucketListContent(
      state = BucketListState(
        loading = false,
        buckets = listOf(
          Bucket(1, "Photos", connection, "photos", ""),
          Bucket(2, "Archives", connection, "backups", "", configId = 2, shared = true),
          Bucket(4, "Archives", connection, "logs", "", configId = 2, shared = true),
          Bucket(3, "Website", connection.copy(endpoint = "https://s3.fr-par.scw.cloud"), "www-assets", "public/", configId = 3, readOnly = true),
        ),
      ),
      onAddBucket = {},
      onOpenBucket = {},
      onEditBucket = {},
      onDuplicateBucket = {},
      onOpenTransfers = {},
      onOpenSettings = {},
      onDeleteBucket = {},
    )
  }
}
