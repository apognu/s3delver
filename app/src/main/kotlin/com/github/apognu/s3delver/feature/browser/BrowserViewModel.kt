package com.github.apognu.s3delver.feature.browser

import android.net.Uri
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.NetworkMonitor
import com.github.apognu.s3delver.data.images.ObjectThumbnail
import com.github.apognu.s3delver.data.images.ThumbnailPolicy
import com.github.apognu.s3delver.data.images.thumbnailPolicy
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.data.prefs.BrowserPreferences
import com.github.apognu.s3delver.data.prefs.TapAction
import com.github.apognu.s3delver.data.s3.ListingInvalidations
import com.github.apognu.s3delver.data.s3.ObjectBrowser
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.s3.ObjectDetails
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.ObjectOperations
import com.github.apognu.s3delver.data.s3.ObjectPresigner
import com.github.apognu.s3delver.data.s3.PresignMethod
import com.github.apognu.s3delver.data.s3.OperationProgress
import com.github.apognu.s3delver.data.s3.Prefix
import com.github.apognu.s3delver.data.s3.Relocation
import com.github.apognu.s3delver.data.s3.toS3Failure
import com.github.apognu.s3delver.data.s3.S3Entry
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.data.s3.S3Result
import com.github.apognu.s3delver.data.s3.SortOrder
import com.github.apognu.s3delver.data.s3.sortEntries
import com.github.apognu.s3delver.data.transfers.DownloadDestination
import com.github.apognu.s3delver.data.transfers.FileOpener
import com.github.apognu.s3delver.data.transfers.OpenRequest
import com.github.apognu.s3delver.data.transfers.Transfer
import com.github.apognu.s3delver.data.transfers.TransferRepository
import com.github.apognu.s3delver.data.transfers.UploadPlan
import com.github.apognu.s3delver.feature.conflicts.ConflictResolver
import com.github.apognu.s3delver.feature.folders.FolderNavigator
import com.github.apognu.s3delver.data.transfers.TransferStatus
import com.github.apognu.s3delver.navigation.Browser
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val SEARCH_DEBOUNCE = 300.milliseconds
private val REFRESH_INTERVAL = 500.milliseconds
private const val MAX_SEARCH_RESULTS = 1_000

data class BrowserState(
  val path: String,
  val bucket: Bucket? = null,
  val entries: List<S3Entry> = emptyList(),
  val sort: SortOrder = SortOrder(),
  val tapAction: TapAction = TapAction.Details,
  val thumbnails: ThumbnailPolicy = ThumbnailPolicy(),
  val loading: Boolean = true,
  val refreshing: Boolean = false,
  val loadingMore: Boolean = false,
  val canLoadMore: Boolean = false,
  val error: S3Failure? = null,
  val loadMoreError: S3Failure? = null,
  val search: SearchState = SearchState(),
  val details: DetailsState? = null,
  val selection: Set<String> = emptySet(),
  val operation: OperationState? = null,
  val message: BrowserMessage? = null,
  val uploads: List<Transfer> = emptyList(),
  val opening: OpeningState? = null,
  val openRequest: OpenRequest? = null,
  val shareLink: ShareLinkState? = null,
) {
  val selecting: Boolean
    get() = selection.isNotEmpty()

  val readOnly: Boolean
    get() = bucket?.readOnly == true

  fun thumbnail(file: S3File): ObjectThumbnail? =
    bucket?.takeIf { thumbnails.accepts(file) }?.let { ObjectThumbnail(it, file, thumbnails.download) }

  val selectedEntries: List<S3Entry>
    get() = entries.filter { it.path in selection }
}

enum class OperationKind { Delete, Move, Copy, Rename, Upload, Download }

data class OperationState(
  val kind: OperationKind,
  val progress: OperationProgress = OperationProgress(),
)

sealed interface BrowserMessage {
  data class RefreshFailed(val failure: S3Failure) : BrowserMessage
  data class OperationFailed(val failure: S3Failure) : BrowserMessage
  data class Deleted(val count: Int) : BrowserMessage
  data class Moved(val count: Int) : BrowserMessage
  data class Copied(val destination: String) : BrowserMessage
  data class CopiesQueued(val count: Int, val destination: String) : BrowserMessage
  data class Renamed(val name: String) : BrowserMessage
  data class FolderCreated(val name: String) : BrowserMessage
  data object NothingToUpload : BrowserMessage
  data class UploadsQueued(val count: Int) : BrowserMessage
  data class UploadFailed(val name: String) : BrowserMessage
  data class CopyFailed(val name: String) : BrowserMessage
  data class DownloadsQueued(val count: Int) : BrowserMessage
}

data class OpeningState(
  val file: S3File,
  val transferred: Long = 0,
)

data class ShareLinkState(
  val path: String,
  val existing: Boolean,
  val method: PresignMethod,
  val expiry: Duration,
  val url: String? = null,
  val expiresAt: Long? = null,
  val error: S3Failure? = null,
) {
  val name: String
    get() = ObjectPath.name(path)
}

data class SearchState(
  val active: Boolean = false,
  val recursive: Boolean = false,
  val query: String = "",
  val results: List<S3Entry> = emptyList(),
  val searching: Boolean = false,
  val scanned: Int = 0,
  val truncated: Boolean = false,
  val error: S3Failure? = null,
)

data class DetailsState(
  val file: S3File,
  val details: ObjectDetails? = null,
  val error: S3Failure? = null,
) {
  val loading: Boolean
    get() = details == null && error == null
}

private data class Listing(
  val bucket: Bucket? = null,
  val folders: List<S3Folder> = emptyList(),
  val files: List<S3File> = emptyList(),
  val nextToken: String? = null,
  val loading: Boolean = true,
  val refreshing: Boolean = false,
  val loadingMore: Boolean = false,
  val error: S3Failure? = null,
  val loadMoreError: S3Failure? = null,
)

private data class Interaction(
  val selection: Set<String> = emptySet(),
  val operation: OperationState? = null,
  val message: BrowserMessage? = null,
  val uploads: List<Transfer> = emptyList(),
  val opening: OpeningState? = null,
  val openRequest: OpenRequest? = null,
  val shareLink: ShareLinkState? = null,
)

private data class Display(
  val sort: SortOrder,
  val showHidden: Boolean,
  val tapAction: TapAction,
  val thumbnails: ThumbnailPolicy,
)

@HiltViewModel(assistedFactory = BrowserViewModel.Factory::class)
class BrowserViewModel @AssistedInject constructor(
  @Assisted private val route: Browser,
  private val repository: BucketRepository,
  private val browser: ObjectBrowser,
  private val operations: ObjectOperations,
  private val preferences: BrowserPreferences,
  private val settings: AppSettings,
  private val network: NetworkMonitor,
  private val transfers: TransferRepository,
  private val opener: FileOpener,
  private val presigner: ObjectPresigner,
  private val invalidations: ListingInvalidations,
) : ViewModel(), BrowserActions {
  @AssistedFactory
  interface Factory {
    fun create(route: Browser): BrowserViewModel
  }

  private val listing = MutableStateFlow(Listing(bucket = repository.peek(route.bucketId)))
  private val search = MutableStateFlow(SearchState())
  private val details = MutableStateFlow<DetailsState?>(null)
  private val interaction = MutableStateFlow(Interaction())

  val destinationPicker = FolderNavigator(viewModelScope, browser, operations)
  val buckets: StateFlow<List<Bucket>> = repository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
  val conflicts = ConflictResolver()

  private var job: Job? = null
  private var searchJob: Job? = null
  private var detailsJob: Job? = null
  private var operationJob: Job? = null
  private var openJob: Job? = null
  private var shareJob: Job? = null

  val searchQuery = TextFieldState()

  private val display = combine(preferences.sort, settings.settings, network.unmetered) { sort, settings, unmetered ->
    Display(sort, settings.showHidden, settings.tapAction, settings.thumbnailPolicy(unmetered))
  }

  val state: StateFlow<BrowserState> = combine(
    listing,
    display,
    search,
    details,
    interaction,
  ) { listing, (sort, showHidden, tapAction, thumbnails), search, details, interaction ->
    val entries = sortEntries(listing.folders, listing.files, sort)
      .filter { showHidden || !ObjectPath.hidden(it.path, route.path) }

    val paths = entries.mapTo(HashSet()) { it.path }

    val search = when {
      search.active && !search.recursive -> search.copy(results = entries.filter { it.name.contains(search.query, ignoreCase = true) })
      showHidden -> search
      else -> search.copy(results = search.results.filterNot { ObjectPath.hidden(it.path, route.path) })
    }

    BrowserState(
      path = route.path,
      bucket = listing.bucket,
      entries = entries,
      search = search,
      details = details,
      sort = sort,
      tapAction = tapAction,
      thumbnails = thumbnails,
      loading = listing.loading,
      refreshing = listing.refreshing,
      loadingMore = listing.loadingMore,
      canLoadMore = listing.nextToken != null,
      error = listing.error,
      loadMoreError = listing.loadMoreError,
      selection = interaction.selection.filterTo(HashSet()) { it in paths },
      operation = interaction.operation,
      message = interaction.message,
      uploads = interaction.uploads,
      opening = interaction.opening,
      openRequest = interaction.openRequest,
      shareLink = interaction.shareLink,
    )
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5_000),
      BrowserState(path = route.path, bucket = listing.value.bucket, sort = preferences.sort.value),
    )

  init {
    load(refresh = false)

    viewModelScope.launch {
      combine(
        snapshotFlow { searchQuery.text.toString().trim() },
        search.map { it.active && it.recursive }.distinctUntilChanged(),
        ::Pair,
      ).collectLatest { (query, recursive) ->
        searchJob?.cancel()
        search.update { it.copy(query = query, results = emptyList(), searching = false, scanned = 0, truncated = false, error = null) }

        if (recursive && query.isNotEmpty()) {
          delay(SEARCH_DEBOUNCE)
          searchJob = launch { searchRecursively(query) }
        }
      }
    }

    viewModelScope.launch { followUploads() }
    viewModelScope.launch { followInvalidations() }
  }

  // Many small transfers can finish within a second, and each refresh would cancel the previous one before it completes.
  private suspend fun followInvalidations() {
    invalidations.observe(route.bucketId).conflate().collect {
      refresh()
      job?.join()
      delay(REFRESH_INTERVAL)
    }
  }

  private suspend fun followUploads() {
    var known: Map<UUID, TransferStatus>? = null

    transfers.observe().collect { all ->
      val here = all.filter {
        it.direction != TransferDirection.Download && it.bucketId == route.bucketId && ObjectPath.parent(it.path) == route.path
      }
      val previous = known

      known = here.associate { it.id to it.status }
      interaction.update { it.copy(uploads = here.filter { upload -> upload.status.active }) }

      if (previous == null) {
        return@collect
      }

      val finished = here.filter { !it.status.active && previous[it.id]?.active != false }

      finished.firstOrNull { it.status == TransferStatus.Failed }?.let { failed ->
        val message = if (failed.direction == TransferDirection.Copy) BrowserMessage.CopyFailed(failed.name) else BrowserMessage.UploadFailed(failed.name)

        interaction.update { it.copy(message = message) }
      }
    }
  }

  override fun uploadFiles(uris: List<Uri>) {
    if (uris.isEmpty()) {
      return
    }

    viewModelScope.launch {
      val message = try {
        queueUploads { transfers.planUploads(route.bucketId, route.path, uris) }
      } catch (e: S3FailureException) {
        BrowserMessage.OperationFailed(e.failure)
      }

      interaction.update { it.copy(message = message) }
    }
  }

  override fun uploadFolder(tree: Uri) = runOperation(OperationKind.Upload) {
    queueUploads { transfers.planFolderUpload(route.bucketId, route.path, tree) }
  }

  private suspend fun queueUploads(prepare: suspend () -> UploadPlan): BrowserMessage? {
    try {
      val plan = prepare()

      if (plan.uploads.isEmpty()) {
        return BrowserMessage.NothingToUpload
      }

      val choices = conflicts.ask(plan.conflicts) ?: return null
      val count = transfers.upload(plan, choices)

      return BrowserMessage.UploadsQueued(count).takeIf { count > 0 }
    } catch (e: CancellationException) {
      throw e
    } catch (e: S3FailureException) {
      throw e
    } catch (_: Exception) {
      throw S3FailureException(S3Failure.FileUnreadable)
    }
  }

  override fun cancelUpload(id: UUID) = transfers.cancel(id)

  override fun downloadFile(file: S3File, destination: Uri) {
    closeDetails()

    viewModelScope.launch {
      val message = try {
        transfers.download(route.bucketId, listOf(file), ObjectPath.parent(file.path), DownloadDestination.Document(destination))
        BrowserMessage.DownloadsQueued(1)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        BrowserMessage.OperationFailed(S3Failure.FileUnwritable)
      }

      interaction.update { it.copy(message = message, selection = emptySet()) }
    }
  }

  override fun downloadSelection(destination: Uri) {
    val entries = state.value.selectedEntries

    runOperation(OperationKind.Download) { bucket ->
      emit(OperationProgress())

      val objects = operations.files(bucket, entries)

      try {
        transfers.download(route.bucketId, objects, route.path, DownloadDestination.Tree(destination))
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        throw S3FailureException(S3Failure.FileUnwritable)
      }

      BrowserMessage.DownloadsQueued(objects.size)
    }
  }

  override fun openWith(file: S3File) {
    val bucket = listing.value.bucket ?: return

    openJob?.cancel()

    openJob = viewModelScope.launch {
      interaction.update { it.copy(opening = OpeningState(file)) }

      try {
        val request = opener.prepare(bucket, file) { transferred ->
          interaction.update { it.copy(opening = it.opening?.copy(transferred = transferred)) }
        }

        interaction.update { it.copy(opening = null, openRequest = request) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        interaction.update { it.copy(opening = null, message = BrowserMessage.OperationFailed(e.toS3Failure())) }
      }
    }
  }

  override fun cancelOpening() {
    openJob?.cancel()
    interaction.update { it.copy(opening = null) }
  }

  override fun consumeOpenRequest() = interaction.update { it.copy(openRequest = null) }

  override fun openShareLink(file: S3File) {
    closeDetails()
    presign(ShareLinkState(path = file.path, existing = true, method = PresignMethod.Get, expiry = defaultExpiry))
  }

  override fun createUploadLink(name: String) =
    presign(ShareLinkState(path = route.path + name, existing = false, method = PresignMethod.Put, expiry = defaultExpiry))

  private val defaultExpiry: Duration
    get() = settings.settings.value.defaultExpiry.duration

  override fun setShareMethod(method: PresignMethod) {
    interaction.value.shareLink?.let { presign(it.copy(method = method)) }
  }

  override fun setShareExpiry(expiry: Duration) {
    interaction.value.shareLink?.let { presign(it.copy(expiry = expiry)) }
  }

  override fun closeShareLink() {
    shareJob?.cancel()
    interaction.update { it.copy(shareLink = null) }
  }

  private fun presign(link: ShareLinkState) {
    val bucket = listing.value.bucket ?: return
    val pending = link.copy(url = null, expiresAt = null, error = null)

    shareJob?.cancel()
    interaction.update { it.copy(shareLink = pending) }

    shareJob = viewModelScope.launch {
      val expiresAt = System.currentTimeMillis() + link.expiry.inWholeMilliseconds

      val generated = when (val result = presigner.presign(bucket, link.path, link.method, link.expiry)) {
        is S3Result.Success -> pending.copy(url = result.value, expiresAt = expiresAt)
        is S3Result.Failure -> pending.copy(error = result.failure)
      }

      interaction.update { if (it.shareLink == pending) it.copy(shareLink = generated) else it }
    }
  }

  override fun openSearch() = search.update { it.copy(active = true) }

  override fun closeSearch() {
    searchJob?.cancel()
    searchQuery.clearText()
    search.value = SearchState()
  }

  override fun setRecursiveSearch(recursive: Boolean) = search.update { it.copy(recursive = recursive) }

  override fun stopSearch() {
    searchJob?.cancel()
    search.update { it.copy(searching = false) }
  }

  override fun openDetails(file: S3File) {
    details.value = DetailsState(file)
    loadDetails(file)
  }

  override fun retryDetails() {
    val file = details.value?.file ?: return

    details.value = DetailsState(file)
    loadDetails(file)
  }

  override fun closeDetails() {
    detailsJob?.cancel()
    details.value = null
  }

  private fun loadDetails(file: S3File) {
    val bucket = listing.value.bucket ?: return

    detailsJob?.cancel()

    detailsJob = viewModelScope.launch {
      when (val result = browser.details(bucket, file.path)) {
        is S3Result.Success -> details.update { it?.copy(details = result.value) }
        is S3Result.Failure -> details.update { it?.copy(error = result.failure) }
      }
    }
  }

  private suspend fun searchRecursively(query: String) {
    val bucket = listing.value.bucket ?: return
    var found = 0

    search.update { it.copy(searching = true) }

    browser.search(bucket, route.path, query)
      .transformWhile { page ->
        emit(page)
        found += page.matches.size
        found < MAX_SEARCH_RESULTS
      }
      .catch { e -> search.update { it.copy(searching = false, error = e.toS3Failure()) } }
      .collect { page ->
        search.update {
          val results = it.results + page.matches
          val truncated = results.size >= MAX_SEARCH_RESULTS

          it.copy(
            results = results.take(MAX_SEARCH_RESULTS),
            scanned = page.scanned,
            searching = !page.done && !truncated,
            truncated = truncated,
          )
        }
      }
  }

  override fun retry() = load(refresh = false)

  override fun refresh() = load(refresh = true)

  override fun setSort(order: SortOrder) = preferences.setSort(order)

  override fun dismissMessage() = interaction.update { it.copy(message = null) }

  override fun toggleSelection(entry: S3Entry) = interaction.update {
    val selection = if (entry.path in it.selection) it.selection - entry.path else it.selection + entry.path

    it.copy(selection = selection)
  }

  override fun selectAll() = interaction.update { it.copy(selection = state.value.entries.mapTo(HashSet()) { entry -> entry.path }) }

  override fun clearSelection() = interaction.update { it.copy(selection = emptySet()) }

  override fun deleteSelection() {
    val entries = state.value.selectedEntries

    runOperation(OperationKind.Delete) { bucket ->
      emitAll(operations.delete(bucket, entries))
      BrowserMessage.Deleted(entries.size)
    }
  }

  override fun renameSelection(name: String) {
    val entry = state.value.selectedEntries.singleOrNull() ?: return

    runOperation(OperationKind.Rename) { bucket ->
      emitAll(operations.relocate(bucket, listOf(Relocation.rename(entry, name))))
      BrowserMessage.Renamed(name)
    }
  }

  override fun startMove() {
    val bucket = listing.value.bucket ?: return

    destinationPicker.open(bucket, route.path)
  }

  override fun startCopy() {
    val bucket = listing.value.bucket ?: return

    if (bucket.readOnly) {
      buckets.value.firstOrNull { !it.readOnly }?.let { destinationPicker.open(it) }
    } else {
      destinationPicker.open(bucket, route.path)
    }
  }

  override fun selectDestination(bucket: Bucket) = destinationPicker.open(bucket)

  override fun copySelection() {
    val entries = state.value.selectedEntries
    val picker = destinationPicker.state.value
    val target = picker.bucket ?: return
    val destination = ObjectPath.name(picker.path).ifEmpty { target.title }

    destinationPicker.close()

    runOperation(OperationKind.Copy) { source ->
      emit(OperationProgress())

      val plan = operations.planCopy(source, entries, target, picker.path).let { it.copy(taken = it.taken + transfers.incomingPaths(target.id)) }
      val choices = conflicts.ask(plan.conflicts) ?: return@runOperation null
      val copies = operations.resolve(plan, choices)

      if (plan.serverSide) {
        emitAll(operations.copy(plan, copies))
      } else {
        transfers.copy(plan, copies)
      }

      operations.createCopiedFolders(plan)

      when {
        copies.isEmpty() && plan.folders.isEmpty() -> null
        plan.serverSide || copies.isEmpty() -> BrowserMessage.Copied(destination)
        else -> BrowserMessage.CopiesQueued(copies.size, destination)
      }
    }
  }

  override fun moveSelection(destination: String) {
    val entries = state.value.selectedEntries
    val folder = Prefix.normalize(destination)

    destinationPicker.close()

    runOperation(OperationKind.Move) { bucket ->
      emitAll(operations.relocate(bucket, entries.map { Relocation.move(it, folder) }))
      BrowserMessage.Moved(entries.size)
    }
  }

  override fun cancelOperation() {
    operationJob?.cancel()
    interaction.update { it.copy(operation = null) }
  }

  override fun createFolder(name: String) {
    val bucket = listing.value.bucket ?: return

    viewModelScope.launch {
      val message = when (val result = operations.createFolder(bucket, route.path + name + "/")) {
        is S3Result.Success -> BrowserMessage.FolderCreated(name)
        is S3Result.Failure -> BrowserMessage.OperationFailed(result.failure)
      }

      interaction.update { it.copy(message = message) }
    }
  }

  private fun runOperation(kind: OperationKind, operation: suspend FlowCollector<OperationProgress>.(Bucket) -> BrowserMessage?) {
    val bucket = listing.value.bucket ?: return

    if (operationJob?.isActive == true) {
      return
    }

    operationJob = viewModelScope.launch {
      interaction.update { it.copy(operation = OperationState(kind)) }

      try {
        val progress = FlowCollector<OperationProgress> { progress ->
          interaction.update { it.copy(operation = OperationState(kind, progress)) }
        }

        val message = progress.operation(bucket)

        interaction.update { it.copy(operation = null, selection = emptySet(), message = message) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        interaction.update { it.copy(operation = null, message = BrowserMessage.OperationFailed(e.toS3Failure())) }
      }
    }
  }

  override fun loadMore() {
    val token = listing.value.nextToken ?: return
    val bucket = listing.value.bucket ?: return

    if (job?.isActive == true) {
      return
    }

    job = viewModelScope.launch {
      listing.update { it.copy(loadingMore = true, loadMoreError = null) }

      when (val result = browser.list(bucket, route.path, token)) {
        is S3Result.Success -> listing.update {
          it.copy(
            folders = it.folders + result.value.folders,
            files = it.files + result.value.files,
            nextToken = result.value.nextToken,
            loadingMore = false,
          )
        }

        is S3Result.Failure -> listing.update { it.copy(loadingMore = false, loadMoreError = result.failure) }
      }
    }
  }

  private fun load(refresh: Boolean) {
    job?.cancel()

    job = viewModelScope.launch {
      listing.update {
        if (refresh) {
          it.copy(refreshing = true, loadingMore = false)
        } else {
          it.copy(loading = true, loadingMore = false, error = null)
        }
      }

      val bucket = listing.value.bucket ?: repository.get(route.bucketId)

      if (bucket == null) {
        listing.update { it.copy(loading = false, refreshing = false, error = S3Failure.BucketNotFound) }
        return@launch
      }

      listing.update { it.copy(bucket = bucket) }

      when (val result = browser.list(bucket, route.path, null)) {
        is S3Result.Success -> listing.value = Listing(
          bucket = bucket,
          folders = result.value.folders,
          files = result.value.files,
          nextToken = result.value.nextToken,
          loading = false,
        )

        is S3Result.Failure -> {
          val hasContent = listing.value.let { it.folders.isNotEmpty() || it.files.isNotEmpty() }

          listing.update {
            it.copy(bucket = bucket, loading = false, refreshing = false, error = result.failure.takeUnless { hasContent })
          }

          if (hasContent) {
            interaction.update { it.copy(message = BrowserMessage.RefreshFailed(result.failure)) }
          }
        }
      }
    }
  }
}
