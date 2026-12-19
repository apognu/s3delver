package com.github.apognu.s3delver.feature.browser

import android.text.format.DateUtils
import android.text.format.Formatter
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.Endpoint
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Connection
import com.github.apognu.s3delver.data.s3.S3Entry
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.data.s3.SortField
import com.github.apognu.s3delver.data.s3.SortOrder
import com.github.apognu.s3delver.navigation.Browser
import com.github.apognu.s3delver.ui.fileIcon
import com.github.apognu.s3delver.ui.text
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

private const val LOAD_MORE_THRESHOLD = 20

@Composable
fun BrowserScreen(
  route: Browser,
  onBack: () -> Unit,
  onOpenFolder: (String) -> Unit,
  viewModel: BrowserViewModel = hiltViewModel<BrowserViewModel, BrowserViewModel.Factory>(
    creationCallback = { it.create(route) },
  ),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  BrowserContent(
    state = state,
    onBack = onBack,
    onOpenFolder = onOpenFolder,
    onRefresh = viewModel::refresh,
    onRetry = viewModel::retry,
    onLoadMore = viewModel::loadMore,
    onSort = viewModel::setSort,
    onDismissRefreshError = viewModel::dismissRefreshError,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrowserContent(
  state: BrowserState,
  onBack: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onRefresh: () -> Unit,
  onRetry: () -> Unit,
  onLoadMore: () -> Unit,
  onSort: (SortOrder) -> Unit,
  onDismissRefreshError: () -> Unit,
) {
  val snackbarHostState = remember { SnackbarHostState() }
  val refreshError = state.refreshError?.text()

  LaunchedEffect(refreshError) {
    if (refreshError != null) {
      snackbarHostState.showSnackbar(refreshError)
      onDismissRefreshError()
    }
  }

  Scaffold(
    topBar = {
      Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        BrowserTopBar(state = state, onBack = onBack, onSort = onSort)

        Breadcrumbs(
          bucketTitle = state.bucket?.title.orEmpty(),
          path = state.path,
          onOpenFolder = onOpenFolder,
        )
      }
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { padding ->
    val pullState = rememberPullToRefreshState()

    PullToRefreshBox(
      isRefreshing = state.refreshing,
      onRefresh = onRefresh,
      state = pullState,
      enabled = !state.loading,
      modifier = Modifier
        .fillMaxSize()
        .padding(top = padding.calculateTopPadding()),
      indicator = {
        PullToRefreshDefaults.LoadingIndicator(
          state = pullState,
          isRefreshing = state.refreshing,
          modifier = Modifier.align(Alignment.TopCenter),
        )
      },
    ) {
      val error = state.error

      when {
        state.loading -> LoadingIndicator(Modifier.align(Alignment.Center))

        error != null -> Placeholder(
          icon = Icons.Rounded.CloudOff,
          title = stringResource(R.string.browser_error_title),
          body = error.text(),
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          bottomPadding = padding.calculateBottomPadding(),
        ) {
          Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
          }
        }

        state.entries.isEmpty() -> Placeholder(
          icon = Icons.Rounded.FolderOpen,
          title = stringResource(R.string.browser_empty_title),
          body = stringResource(R.string.browser_empty_body),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          bottomPadding = padding.calculateBottomPadding(),
        )

        else -> EntryList(
          state = state,
          bottomPadding = padding.calculateBottomPadding(),
          onOpenFolder = onOpenFolder,
          onLoadMore = onLoadMore,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrowserTopBar(
  state: BrowserState,
  onBack: () -> Unit,
  onSort: (SortOrder) -> Unit,
) {
  val bucket = state.bucket
  val atRoot = state.path.isEmpty()

  TopAppBar(
    title = {
      Text(
        text = if (atRoot) bucket?.title.orEmpty() else ObjectPath.name(state.path),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    subtitle = {
      if (bucket != null) {
        Text(
          text = if (atRoot) Endpoint.host(bucket.connection.endpoint) else bucket.title,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    navigationIcon = {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
      }
    },
    actions = {
      SortMenu(sort = state.sort, onSort = onSort)
    },
  )
}

@Composable
private fun SortMenu(sort: SortOrder, onSort: (SortOrder) -> Unit) {
  var open by remember { mutableStateOf(false) }

  Box {
    IconButton(onClick = { open = true }) {
      Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.browser_sort))
    }

    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      SortField.entries.forEach { field ->
        DropdownMenuItem(
          text = { Text(stringResource(field.label)) },
          trailingIcon = {
            if (sort.field == field) {
              Icon(Icons.Rounded.Check, contentDescription = null)
            }
          },
          onClick = {
            open = false
            onSort(sort.copy(field = field))
          },
        )
      }

      HorizontalDivider()

      DropdownMenuItem(
        text = { Text(stringResource(R.string.browser_sort_descending)) },
        trailingIcon = {
          if (sort.descending) {
            Icon(Icons.Rounded.Check, contentDescription = null)
          }
        },
        onClick = {
          open = false
          onSort(sort.copy(descending = !sort.descending))
        },
      )
    }
  }
}

private val SortField.label: Int
  get() = when (this) {
    SortField.Name -> R.string.browser_sort_name
    SortField.Size -> R.string.browser_sort_size
    SortField.Modified -> R.string.browser_sort_modified
  }

@Composable
private fun Breadcrumbs(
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EntryList(
  state: BrowserState,
  bottomPadding: Dp,
  onOpenFolder: (String) -> Unit,
  onLoadMore: () -> Unit,
) {
  val listState = rememberLazyListState()

  val nearEnd by remember {
    derivedStateOf {
      val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0

      lastVisible >= listState.layoutInfo.totalItemsCount - LOAD_MORE_THRESHOLD
    }
  }

  LaunchedEffect(nearEnd, state.canLoadMore, state.loadingMore, state.loadMoreError) {
    if (nearEnd && state.canLoadMore && !state.loadingMore && state.loadMoreError == null) {
      onLoadMore()
    }
  }

  LazyColumn(
    state = listState,
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    modifier = Modifier.fillMaxSize(),
  ) {
    itemsIndexed(
      items = state.entries,
      key = { _, entry -> entry.path },
      contentType = { _, entry -> entry::class },
    ) { index, entry ->
      val shapes = ListItemDefaults.segmentedShapes(index, state.entries.size)

      when (entry) {
        is S3Folder -> FolderItem(
          folder = entry,
          shapes = shapes,
          onClick = { onOpenFolder(entry.path) },
          modifier = Modifier.animateItem(),
        )

        is S3File -> FileItem(file = entry, shapes = shapes, modifier = Modifier.animateItem())
      }
    }

    if (state.loadingMore) {
      item(key = "loading-more") {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
          LoadingIndicator()
        }
      }
    }

    if (state.loadMoreError != null) {
      item(key = "load-more-error") {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = stringResource(R.string.browser_load_more_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          TextButton(onClick = onLoadMore) {
            Text(stringResource(R.string.action_retry))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderItem(
  folder: S3Folder,
  shapes: ListItemShapes,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ListItem(
    onClick = onClick,
    shapes = shapes,
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = modifier,
    leadingContent = {
      EntryIcon(
        icon = Icons.Rounded.Folder,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    },
    trailingContent = {
      Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    },
  ) {
    Text(folder.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FileItem(
  file: S3File,
  shapes: ListItemShapes,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  val details = listOfNotNull(
    Formatter.formatShortFileSize(context, file.size),
    file.lastModified?.let {
      DateUtils.formatDateTime(
        context,
        it,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME,
      )
    },
  )

  ListItem(
    shapes = shapes,
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = modifier,
    leadingContent = {
      EntryIcon(
        icon = fileIcon(file.path),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    },
    supportingContent = {
      Text(details.joinToString(" · "), maxLines = 1)
    },
  ) {
    Text(file.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
  }
}

@Composable
private fun EntryIcon(icon: ImageVector, containerColor: Color, contentColor: Color) {
  Box(
    modifier = Modifier
      .size(40.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(containerColor),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = null, tint = contentColor)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Placeholder(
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

private val previewBucket = Bucket(
  id = 1,
  displayName = "Lake",
  connection = S3Connection("http://s3.dev.lan:7070", "us-east-1", "key", "secret", pathStyle = true),
  name = "ducklake",
  rootPrefix = "",
)

@Preview(showBackground = true)
@Composable
private fun BrowserPreview() {
  val entries: List<S3Entry> = listOf(
    S3Folder("warehouse/events/"),
    S3Folder("warehouse/snapshots/"),
    S3File("warehouse/catalog.duckdb", 48_234_112, 1_765_000_000_000),
    S3File("warehouse/README.md", 2_048, 1_764_000_000_000),
    S3File("warehouse/export-2026-12-01.parquet", 912_345_678, 1_764_600_000_000),
    S3File("warehouse/cover.png", 345_678, 1_763_000_000_000),
  )

  S3DelverTheme(dynamicColor = false) {
    BrowserContent(
      state = BrowserState(path = "warehouse/", bucket = previewBucket, entries = entries, loading = false),
      onBack = {},
      onOpenFolder = {},
      onRefresh = {},
      onRetry = {},
      onLoadMore = {},
      onSort = {},
      onDismissRefreshError = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun BrowserEmptyPreview() {
  S3DelverTheme(dynamicColor = false) {
    BrowserContent(
      state = BrowserState(path = "", bucket = previewBucket, loading = false),
      onBack = {},
      onOpenFolder = {},
      onRefresh = {},
      onRetry = {},
      onLoadMore = {},
      onSort = {},
      onDismissRefreshError = {},
    )
  }
}
