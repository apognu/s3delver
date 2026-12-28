package com.github.apognu.s3delver.feature.browser

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarResult
import com.github.apognu.s3delver.data.prefs.TapAction
import com.github.apognu.s3delver.data.transfers.DEFAULT_CONTENT_TYPE
import com.github.apognu.s3delver.data.transfers.OpenRequest
import com.github.apognu.s3delver.data.transfers.contentTypeOf
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DriveFolderUpload
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.core.content.ContextCompat
import com.github.apognu.s3delver.data.transfers.Transfer
import java.util.UUID
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.feature.conflicts.ConflictDialog
import com.github.apognu.s3delver.feature.folders.FolderPickerActions
import com.github.apognu.s3delver.feature.folders.FolderPickerState
import com.github.apognu.s3delver.feature.folders.PreviewFolderPickerActions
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
import com.github.apognu.s3delver.feature.viewer.viewerType
import com.github.apognu.s3delver.navigation.Browser
import com.github.apognu.s3delver.ui.navSharedBounds
import com.github.apognu.s3delver.ui.navSharedElement
import com.github.apognu.s3delver.ui.text
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

private const val LOAD_MORE_THRESHOLD = 20

@Composable
fun BrowserScreen(
  route: Browser,
  onBack: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenTransfers: () -> Unit,
  onView: (S3File) -> Unit,
  viewModel: BrowserViewModel = hiltViewModel<BrowserViewModel, BrowserViewModel.Factory>(
    creationCallback = { it.create(route) },
  ),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val destinationPicker by viewModel.destinationPicker.state.collectAsStateWithLifecycle()
  val buckets by viewModel.buckets.collectAsStateWithLifecycle()
  val conflict by viewModel.conflicts.prompt.collectAsStateWithLifecycle()

  BrowserContent(
    // An upload being prepared waits for the answer, so its progress would only show behind the question.
    state = if (conflict == null) state else state.copy(operation = null),
    searchQuery = viewModel.searchQuery,
    actions = viewModel,
    buckets = buckets,
    destinationPicker = destinationPicker,
    destinationPickerActions = viewModel.destinationPicker,
    onBack = onBack,
    onOpenFolder = { path ->
      viewModel.closeDetails()
      viewModel.closeSearch()
      onOpenFolder(path)
    },
    onOpenTransfers = onOpenTransfers,
    onView = { file ->
      viewModel.closeDetails()
      onView(file)
    },
  )

  ConflictDialog(viewModel.conflicts)
}

private enum class TopBarMode { Browse, Search, Select }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrowserContent(
  state: BrowserState,
  searchQuery: TextFieldState,
  actions: BrowserActions,
  buckets: List<Bucket>,
  destinationPicker: FolderPickerState,
  destinationPickerActions: FolderPickerActions,
  onBack: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onOpenTransfers: () -> Unit,
  onView: (S3File) -> Unit,
) {
  val snackbarHostState = remember { SnackbarHostState() }
  val message = state.message?.text()
  val viewLabel = stringResource(R.string.browser_view)
  val showsTransfers = state.message is BrowserMessage.UploadsQueued || state.message is BrowserMessage.DownloadsQueued || state.message is BrowserMessage.CopiesQueued

  LaunchedEffect(message) {
    if (message != null) {
      val result = snackbarHostState.showSnackbar(message, actionLabel = viewLabel.takeIf { showsTransfers })

      actions.dismissMessage()

      if (result == SnackbarResult.ActionPerformed) {
        onOpenTransfers()
      }
    }
  }

  var dialog by rememberSaveable { mutableStateOf<BrowserDialog?>(null) }

  val saveFile = rememberSaveFilePicker(onPicked = actions::downloadFile)
  val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    uri?.let(actions::downloadSelection)
  }

  OpenRequestEffect(state.openRequest, onConsumed = actions::consumeOpenRequest)

  val folderTitle = if (state.path.isEmpty()) state.bucket?.title.orEmpty() else ObjectPath.name(state.path)
  val searching = state.search.active && state.search.query.isNotEmpty()

  val mode = when {
    state.search.active -> TopBarMode.Search
    state.selecting -> TopBarMode.Select
    else -> TopBarMode.Browse
  }

  val pickFiles = rememberUploadPicker(onPicked = actions::uploadFiles)
  val pickUploadFolder = rememberUploadFolderPicker(onPicked = actions::uploadFolder)
  val motion = MaterialTheme.motionScheme

  val openFile: (S3File) -> Unit = { file ->
    when (state.tapAction) {
      TapAction.Details -> actions.openDetails(file)
      TapAction.View -> if (viewerType(file.path) != null) onView(file) else actions.openDetails(file)
      TapAction.OpenWith -> actions.openWith(file)
    }
  }

  BackHandler(enabled = state.search.active, onBack = actions::closeSearch)
  BackHandler(enabled = state.selecting, onBack = actions::clearSelection)

  Scaffold(
    topBar = {
      AnimatedContent(
        targetState = mode,
        transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) using SizeTransform { _, _ -> motion.defaultEffectsSpec() } },
        label = "top-bar",
        modifier = Modifier.navSharedBounds("browser-top-bar-${state.bucket?.id}").background(MaterialTheme.colorScheme.surface),
      ) { mode ->
        Column {
          when (mode) {
            TopBarMode.Search -> SearchTopBar(
              query = searchQuery,
              folderTitle = folderTitle,
              search = state.search,
              onClose = actions::closeSearch,
              onRecursiveChange = actions::setRecursiveSearch,
            )

            TopBarMode.Select -> SelectionTopBar(
              count = state.selection.size,
              canRename = state.selection.size == 1,
              canCopy = buckets.any { !it.readOnly },
              readOnly = state.readOnly,
              onClear = actions::clearSelection,
              onSelectAll = actions::selectAll,
              onRename = { dialog = BrowserDialog.Rename },
              onDetails = (state.selectedEntries.singleOrNull() as? S3File)?.let { file ->
                {
                  actions.clearSelection()
                  actions.openDetails(file)
                }
              },
              onDownload = {
                when (val single = state.selectedEntries.singleOrNull()) {
                  is S3File -> saveFile(single)
                  else -> pickFolder.launch(null)
                }
              },
              onCopy = {
                actions.startCopy()
                dialog = BrowserDialog.Copy
              },
              onMove = {
                actions.startMove()
                dialog = BrowserDialog.Move
              },
              onDelete = { dialog = BrowserDialog.Delete },
            )

            TopBarMode.Browse -> BrowserTopBar(
              state = state,
              onBack = onBack,
              onSearch = actions::openSearch,
              onSort = actions::setSort,
            )
          }

          if (mode != TopBarMode.Search) {
            Breadcrumbs(
              bucketTitle = state.bucket?.title.orEmpty(),
              path = state.path,
              onOpenFolder = onOpenFolder,
            )
          }
        }
      }
    },
    floatingActionButton = {
      AnimatedVisibility(
        visible = mode == TopBarMode.Browse && state.error == null && !state.readOnly,
        modifier = Modifier.navSharedElement("browser-fab-${state.bucket?.id}"),
        enter = scaleIn(motion.fastEffectsSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = scaleOut(motion.fastEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
      ) {
        AddMenu(
          onUpload = pickFiles,
          onUploadFolder = pickUploadFolder,
          onNewFolder = { dialog = BrowserDialog.NewFolder },
          onUploadLink = { dialog = BrowserDialog.UploadLink },
        )
      }
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { padding ->
    val pullState = rememberPullToRefreshState()

    PullToRefreshBox(
      isRefreshing = state.refreshing,
      onRefresh = actions::refresh,
      state = pullState,
      enabled = !state.loading && mode == TopBarMode.Browse,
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

        searching -> SearchResults(
          state = state,
          bottomPadding = padding.calculateBottomPadding(),
          onOpenFolder = onOpenFolder,
          onOpenFile = openFile,
          onLongPressFile = actions::openDetails,
          onStop = actions::stopSearch,
        )

        error != null -> Placeholder(
          icon = Icons.Rounded.CloudOff,
          title = stringResource(R.string.browser_error_title),
          body = error.text(),
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          bottomPadding = padding.calculateBottomPadding(),
        ) {
          Button(onClick = actions::retry) {
            Text(stringResource(R.string.action_retry))
          }
        }

        state.entries.isEmpty() && state.uploads.isEmpty() -> Placeholder(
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
          onOpenFile = openFile,
          onToggle = actions::toggleSelection,
          onLoadMore = actions::loadMore,
          onCancelUpload = actions::cancelUpload,
        )
      }
    }
  }

  state.details?.let { details ->
    ObjectDetailsSheet(
      state = details,
      bucketTitle = state.bucket?.title.orEmpty(),
      currentPath = state.path,
      onRetry = actions::retryDetails,
      onView = if (viewerType(details.file.path) != null) ({ onView(details.file) }) else null,
      onOpenWith = { actions.openWith(details.file) },
      onDownload = { saveFile(details.file) },
      onShareLink = { actions.openShareLink(details.file) },
      onShowInFolder = onOpenFolder,
      onDismiss = actions::closeDetails,
    )
  }

  state.shareLink?.let { link ->
    ShareLinkSheet(
      state = link,
      canUpload = !state.readOnly,
      onMethodChange = actions::setShareMethod,
      onExpiryChange = actions::setShareExpiry,
      onDismiss = actions::closeShareLink,
    )
  }

  state.opening?.let { opening ->
    OpeningDialog(opening = opening, onCancel = actions::cancelOpening)
  }

  BrowserDialogs(
    dialog = dialog,
    state = state,
    actions = actions,
    buckets = buckets,
    destinationPicker = destinationPicker,
    destinationPickerActions = destinationPickerActions,
    onDismiss = { dialog = null },
  )

  state.operation?.let { operation ->
    OperationDialog(operation = operation, onCancel = actions::cancelOperation)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddMenu(onUpload: () -> Unit, onUploadFolder: () -> Unit, onNewFolder: () -> Unit, onUploadLink: () -> Unit) {
  var expanded by rememberSaveable { mutableStateOf(false) }

  BackHandler(enabled = expanded) { expanded = false }

  // The menu reserves its own margins, which would otherwise stack with the ones Scaffold gives the FAB slot.
  FloatingActionButtonMenu(
    expanded = expanded,
    modifier = Modifier.offset(x = 16.dp, y = 16.dp),
    button = {
      ToggleFloatingActionButton(checked = expanded, onCheckedChange = { expanded = it }) {
        val icon by remember { derivedStateOf { if (checkedProgress > 0.5f) Icons.Rounded.Close else Icons.Rounded.Add } }

        Icon(
          imageVector = icon,
          contentDescription = stringResource(R.string.browser_add_menu),
          modifier = Modifier.animateIcon({ checkedProgress }),
        )
      }
    },
  ) {
    FloatingActionButtonMenuItem(
      onClick = {
        expanded = false
        onUpload()
      },
      text = { Text(stringResource(R.string.browser_upload)) },
      icon = { Icon(Icons.Rounded.Upload, contentDescription = null) },
    )

    FloatingActionButtonMenuItem(
      onClick = {
        expanded = false
        onUploadFolder()
      },
      text = { Text(stringResource(R.string.browser_upload_folder)) },
      icon = { Icon(Icons.Rounded.DriveFolderUpload, contentDescription = null) },
    )

    FloatingActionButtonMenuItem(
      onClick = {
        expanded = false
        onNewFolder()
      },
      text = { Text(stringResource(R.string.browser_new_folder)) },
      icon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
    )

    FloatingActionButtonMenuItem(
      onClick = {
        expanded = false
        onUploadLink()
      },
      text = { Text(stringResource(R.string.browser_upload_link)) },
      icon = { Icon(Icons.Rounded.Link, contentDescription = null) },
    )
  }
}

@Composable
private fun rememberUploadPicker(onPicked: (List<Uri>) -> Unit): () -> Unit {
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), onPicked)

  return rememberNotificationRequest { picker.launch(arrayOf("*/*")) }
}

@Composable
private fun rememberUploadFolderPicker(onPicked: (Uri) -> Unit): () -> Unit {
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let(onPicked) }

  return rememberNotificationRequest { picker.launch(null) }
}

@Composable
private fun rememberNotificationRequest(onAnswered: () -> Unit): () -> Unit {
  // The answer does not matter, since uploads work without notifications.
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAnswered() }

  val context = LocalContext.current

  return {
    val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    if (granted) {
      onAnswered()
    } else {
      permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }
}

private class SaveDocument : ActivityResultContract<S3File, Uri?>() {
  override fun createIntent(context: Context, input: S3File) = Intent(Intent.ACTION_CREATE_DOCUMENT)
    .addCategory(Intent.CATEGORY_OPENABLE)
    .setType(contentTypeOf(input.path) ?: DEFAULT_CONTENT_TYPE)
    .putExtra(Intent.EXTRA_TITLE, input.name)

  override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent.takeIf { resultCode == Activity.RESULT_OK }?.data
}

@Composable
private fun rememberSaveFilePicker(onPicked: (S3File, Uri) -> Unit): (S3File) -> Unit {
  var pending by rememberSaveable { mutableStateOf<Pair<String, Long>?>(null) }

  val launcher = rememberLauncherForActivityResult(SaveDocument()) { uri ->
    val (path, size) = pending ?: return@rememberLauncherForActivityResult

    pending = null

    if (uri != null) {
      onPicked(S3File(path, size, lastModified = null), uri)
    }
  }

  return { file ->
    pending = file.path to file.size
    launcher.launch(file)
  }
}

@Composable
fun OpenRequestEffect(request: OpenRequest?, onConsumed: () -> Unit) {
  val context = LocalContext.current
  val title = stringResource(R.string.browser_open_with)

  LaunchedEffect(request) {
    if (request == null) return@LaunchedEffect

    val view = Intent(Intent.ACTION_VIEW)
      .setDataAndType(request.uri, request.contentType)
      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    try {
      context.startActivity(Intent.createChooser(view, title))
    } catch (_: ActivityNotFoundException) {
      Toast.makeText(context, R.string.browser_no_app, Toast.LENGTH_SHORT).show()
    }

    onConsumed()
  }
}

@Composable
private fun BrowserDialogs(
  dialog: BrowserDialog?,
  state: BrowserState,
  actions: BrowserActions,
  buckets: List<Bucket>,
  destinationPicker: FolderPickerState,
  destinationPickerActions: FolderPickerActions,
  onDismiss: () -> Unit,
) {
  val selected = state.selectedEntries

  fun run(action: () -> Unit) {
    onDismiss()
    action()
  }

  when (dialog) {
    null -> Unit

    BrowserDialog.NewFolder -> NameDialog(
      title = stringResource(R.string.browser_new_folder),
      label = stringResource(R.string.browser_folder_name),
      confirmLabel = stringResource(R.string.browser_create),
      onConfirm = { name -> run { actions.createFolder(name) } },
      onDismiss = onDismiss,
    )

    BrowserDialog.UploadLink -> NameDialog(
      title = stringResource(R.string.browser_upload_link),
      label = stringResource(R.string.browser_file_name),
      confirmLabel = stringResource(R.string.browser_create),
      onConfirm = { name -> run { actions.createUploadLink(name) } },
      onDismiss = onDismiss,
    )

    BrowserDialog.Rename -> selected.singleOrNull()?.let { entry ->
      NameDialog(
        title = stringResource(R.string.browser_rename),
        label = stringResource(R.string.browser_name),
        confirmLabel = stringResource(R.string.browser_rename),
        entry = entry,
        onConfirm = { name -> run { actions.renameSelection(name) } },
        onDismiss = onDismiss,
      )
    }

    BrowserDialog.Move -> {
      // The picker lives in the view model and is lost with the process, unlike the open dialog.
      LaunchedEffect(state.bucket, destinationPicker.bucket) {
        if (state.bucket != null && destinationPicker.bucket == null) actions.startMove()
      }

      DestinationSheet(
        mode = DestinationMode.Move,
        count = selected.size,
        currentPath = state.path,
        excluded = selected.filterIsInstance<S3Folder>().map { it.path }.toSet(),
        picker = destinationPicker,
        actions = destinationPickerActions,
        buckets = buckets,
        onSelectBucket = actions::selectDestination,
        onConfirm = { run { actions.moveSelection(destinationPicker.path) } },
        onDismiss = onDismiss,
      )
    }

    BrowserDialog.Copy -> {
      LaunchedEffect(state.bucket, buckets, destinationPicker.bucket) {
        if (state.bucket != null && destinationPicker.bucket == null) actions.startCopy()
      }

      DestinationSheet(
        mode = DestinationMode.Copy,
        count = selected.size,
        currentPath = state.path,
        excluded = if (destinationPicker.bucket?.id == state.bucket?.id) selected.filterIsInstance<S3Folder>().map { it.path }.toSet() else emptySet(),
        picker = destinationPicker,
        actions = destinationPickerActions,
        buckets = buckets,
        onSelectBucket = actions::selectDestination,
        onConfirm = { run(actions::copySelection) },
        onDismiss = onDismiss,
      )
    }

    BrowserDialog.Delete -> DeleteDialog(
      entries = selected,
      onConfirm = { run(actions::deleteSelection) },
      onDismiss = onDismiss,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrowserTopBar(
  state: BrowserState,
  onBack: () -> Unit,
  onSearch: () -> Unit,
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
          text = listOfNotNull(
            if (atRoot) Endpoint.host(bucket.connection.endpoint) else bucket.title,
            stringResource(R.string.bucket_read_only).takeIf { bucket.readOnly },
          ).joinToString(" · "),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    navigationIcon = {
      IconButton(onClick = onBack, modifier = Modifier.navSharedElement("browser-back-${bucket?.id}")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
      }
    },
    actions = {
      IconButton(onClick = onSearch, modifier = Modifier.navSharedElement("browser-search-${bucket?.id}")) {
        Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.browser_search))
      }

      SortMenu(
        sort = state.sort,
        onSort = onSort,
        modifier = Modifier.navSharedElement("browser-sort-${bucket?.id}"),
      )
    },
  )
}

@Composable
private fun SortMenu(sort: SortOrder, onSort: (SortOrder) -> Unit, modifier: Modifier = Modifier) {
  var open by remember { mutableStateOf(false) }

  Box {
    IconButton(onClick = { open = true }, modifier = modifier) {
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EntryList(
  state: BrowserState,
  bottomPadding: Dp,
  onOpenFolder: (String) -> Unit,
  onOpenFile: (S3File) -> Unit,
  onToggle: (S3Entry) -> Unit,
  onLoadMore: () -> Unit,
  onCancelUpload: (UUID) -> Unit,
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
    val count = state.uploads.size + state.entries.size

    itemsIndexed(
      items = state.uploads,
      key = { _, upload -> upload.id },
      contentType = { _, _ -> Transfer::class },
    ) { index, upload ->
      UploadItem(
        upload = upload,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        onCancel = { onCancelUpload(upload.id) },
        modifier = Modifier.animateItem(),
      )
    }

    itemsIndexed(
      items = state.entries,
      key = { _, entry -> entry.path },
      contentType = { _, entry -> entry::class },
    ) { index, entry ->
      val shapes = ListItemDefaults.segmentedShapes(state.uploads.size + index, count)
      val selected = entry.path in state.selection
      val onLongClick = { onToggle(entry) }

      when (entry) {
        is S3Folder -> FolderItem(
          folder = entry,
          shapes = shapes,
          onClick = { if (state.selecting) onToggle(entry) else onOpenFolder(entry.path) },
          modifier = Modifier.animateItem(),
          selected = selected,
          selecting = state.selecting,
          onLongClick = onLongClick,
        )

        is S3File -> FileItem(
          file = entry,
          shapes = shapes,
          onClick = { if (state.selecting) onToggle(entry) else onOpenFile(entry) },
          modifier = Modifier.animateItem(),
          selected = selected,
          thumbnail = state.thumbnail(entry),
          onLongClick = onLongClick,
        )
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

private val previewBucket = Bucket(
  id = 1,
  displayName = "Lake",
  connection = S3Connection("http://s3.dev.lan:7070", "us-east-1", "key", "secret", pathStyle = true),
  name = "ducklake",
  rootPrefix = "",
)

private val previewEntries: List<S3Entry> = listOf(
  S3Folder("warehouse/events/"),
  S3Folder("warehouse/snapshots/"),
  S3File("warehouse/catalog.duckdb", 48_234_112, 1_765_000_000_000),
  S3File("warehouse/README.md", 2_048, 1_764_000_000_000),
  S3File("warehouse/export-2026-12-01.parquet", 912_345_678, 1_764_600_000_000),
  S3File("warehouse/cover.png", 345_678, 1_763_000_000_000),
)

@Preview(showBackground = true)
@Composable
private fun BrowserPreview() {
  S3DelverTheme(dynamicColor = false) {
    BrowserContent(
      state = BrowserState(path = "warehouse/", bucket = previewBucket, entries = previewEntries, loading = false),
      searchQuery = TextFieldState(),
      actions = PreviewBrowserActions,
      buckets = listOf(previewBucket),
      destinationPicker = FolderPickerState(),
      destinationPickerActions = PreviewFolderPickerActions,
      onBack = {},
      onOpenFolder = {},
      onOpenTransfers = {},
      onView = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun BrowserSelectionPreview() {
  S3DelverTheme(dynamicColor = false) {
    BrowserContent(
      state = BrowserState(
        path = "warehouse/",
        bucket = previewBucket,
        entries = previewEntries,
        loading = false,
        selection = setOf("warehouse/snapshots/", "warehouse/README.md"),
      ),
      searchQuery = TextFieldState(),
      actions = PreviewBrowserActions,
      buckets = listOf(previewBucket),
      destinationPicker = FolderPickerState(),
      destinationPickerActions = PreviewFolderPickerActions,
      onBack = {},
      onOpenFolder = {},
      onOpenTransfers = {},
      onView = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun BrowserEmptyPreview() {
  S3DelverTheme(dynamicColor = false) {
    BrowserContent(
      state = BrowserState(path = "", bucket = previewBucket, loading = false),
      searchQuery = TextFieldState(),
      actions = PreviewBrowserActions,
      buckets = listOf(previewBucket),
      destinationPicker = FolderPickerState(),
      destinationPickerActions = PreviewFolderPickerActions,
      onBack = {},
      onOpenFolder = {},
      onOpenTransfers = {},
      onView = {},
    )
  }
}
