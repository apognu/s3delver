package com.github.apognu.s3delver.feature.browser

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.prefs.BrowserPreferences
import com.github.apognu.s3delver.data.s3.ObjectBrowser
import com.github.apognu.s3delver.data.s3.ObjectDetails
import com.github.apognu.s3delver.data.s3.toS3Failure
import com.github.apognu.s3delver.data.s3.S3Entry
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.data.s3.S3Result
import com.github.apognu.s3delver.data.s3.SortOrder
import com.github.apognu.s3delver.data.s3.sortEntries
import com.github.apognu.s3delver.navigation.Browser
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private val SEARCH_DEBOUNCE = 300.milliseconds
private const val MAX_SEARCH_RESULTS = 1_000

data class BrowserState(
  val path: String,
  val bucket: Bucket? = null,
  val entries: List<S3Entry> = emptyList(),
  val sort: SortOrder = SortOrder(),
  val loading: Boolean = true,
  val refreshing: Boolean = false,
  val loadingMore: Boolean = false,
  val canLoadMore: Boolean = false,
  val error: S3Failure? = null,
  val loadMoreError: S3Failure? = null,
  val refreshError: S3Failure? = null,
  val search: SearchState = SearchState(),
  val details: DetailsState? = null,
)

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
  val refreshError: S3Failure? = null,
)

@HiltViewModel(assistedFactory = BrowserViewModel.Factory::class)
class BrowserViewModel @AssistedInject constructor(
  @Assisted private val route: Browser,
  private val repository: BucketRepository,
  private val browser: ObjectBrowser,
  private val preferences: BrowserPreferences,
) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(route: Browser): BrowserViewModel
  }

  private val listing = MutableStateFlow(Listing(bucket = repository.peek(route.bucketId)))
  private val search = MutableStateFlow(SearchState())
  private val details = MutableStateFlow<DetailsState?>(null)

  private var job: Job? = null
  private var searchJob: Job? = null
  private var detailsJob: Job? = null

  val searchQuery = TextFieldState()

  val state: StateFlow<BrowserState> = combine(listing, preferences.sort, search, details) { listing, sort, search, details ->
    val entries = sortEntries(listing.folders, listing.files, sort)

    val search = if (search.active && !search.recursive) {
      search.copy(results = entries.filter { it.name.contains(search.query, ignoreCase = true) })
    } else {
      search
    }

    BrowserState(
      path = route.path,
      bucket = listing.bucket,
      entries = entries,
      search = search,
      details = details,
      sort = sort,
      loading = listing.loading,
      refreshing = listing.refreshing,
      loadingMore = listing.loadingMore,
      canLoadMore = listing.nextToken != null,
      error = listing.error,
      loadMoreError = listing.loadMoreError,
      refreshError = listing.refreshError,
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
  }

  fun openSearch() = search.update { it.copy(active = true) }

  fun closeSearch() {
    searchJob?.cancel()
    searchQuery.clearText()
    search.value = SearchState()
  }

  fun setRecursiveSearch(recursive: Boolean) = search.update { it.copy(recursive = recursive) }

  fun stopSearch() {
    searchJob?.cancel()
    search.update { it.copy(searching = false) }
  }

  fun openDetails(file: S3File) {
    details.value = DetailsState(file)
    loadDetails(file)
  }

  fun retryDetails() {
    val file = details.value?.file ?: return

    details.value = DetailsState(file)
    loadDetails(file)
  }

  fun closeDetails() {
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

  fun retry() = load(refresh = false)

  fun refresh() = load(refresh = true)

  fun setSort(order: SortOrder) = preferences.setSort(order)

  fun dismissRefreshError() = listing.update { it.copy(refreshError = null) }

  fun loadMore() {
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
          it.copy(refreshing = true, loadingMore = false, refreshError = null)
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

        is S3Result.Failure -> listing.update {
          val hasContent = it.folders.isNotEmpty() || it.files.isNotEmpty()

          it.copy(
            bucket = bucket,
            loading = false,
            refreshing = false,
            error = result.failure.takeUnless { hasContent },
            refreshError = result.failure.takeIf { hasContent },
          )
        }
      }
    }
  }
}
