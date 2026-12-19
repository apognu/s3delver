package com.github.apognu.s3delver.feature.share

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.s3.ObjectBrowser
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.data.s3.S3Result
import com.github.apognu.s3delver.data.transfers.TransferRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

private const val MAX_FOLDER_PAGES = 10

data class ShareState(
  val buckets: List<Bucket>? = null,
  val bucket: Bucket? = null,
  val path: String = "",
  val folders: List<S3Folder> = emptyList(),
  val loading: Boolean = false,
  val error: S3Failure? = null,
  val preparing: Boolean = false,
  val done: Boolean = false,
)

private data class Destination(
  val bucket: Bucket? = null,
  val path: String = "",
  val folders: List<S3Folder> = emptyList(),
  val loading: Boolean = false,
  val error: S3Failure? = null,
  val preparing: Boolean = false,
  val done: Boolean = false,
)

@HiltViewModel
class ShareViewModel @Inject constructor(
  repository: BucketRepository,
  private val browser: ObjectBrowser,
  private val transfers: TransferRepository,
) : ViewModel() {
  private val destination = MutableStateFlow(Destination())
  private var job: Job? = null

  val state: StateFlow<ShareState> = combine(repository.observeAll(), destination) { buckets, destination ->
    ShareState(
      buckets = buckets,
      bucket = destination.bucket,
      path = destination.path,
      folders = destination.folders,
      loading = destination.loading,
      error = destination.error,
      preparing = destination.preparing,
      done = destination.done,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShareState())

  fun selectBucket(bucket: Bucket) = load(bucket, "")

  fun openFolder(path: String) {
    val bucket = destination.value.bucket ?: return

    load(bucket, path)
  }

  fun up() {
    val current = destination.value
    val bucket = current.bucket ?: return

    if (current.path.isEmpty()) {
      job?.cancel()
      destination.value = Destination()
    } else {
      load(bucket, ObjectPath.parent(current.path))
    }
  }

  fun retry() = openFolder(destination.value.path)

  fun upload(uris: List<Uri>) {
    val current = destination.value
    val bucket = current.bucket ?: return

    if (current.preparing) {
      return
    }

    viewModelScope.launch {
      destination.update { it.copy(preparing = true) }

      try {
        transfers.upload(bucket.id, current.path, uris)
        destination.update { it.copy(preparing = false, done = true) }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        destination.update { it.copy(preparing = false, error = S3Failure.FileUnreadable) }
      }
    }
  }

  private fun load(bucket: Bucket, path: String) {
    job?.cancel()
    destination.value = Destination(bucket = bucket, path = path, loading = true)

    job = viewModelScope.launch {
      val folders = mutableListOf<S3Folder>()
      var token: String? = null
      var pages = 0

      do {
        when (val result = browser.list(bucket, path, token)) {
          is S3Result.Success -> {
            folders += result.value.folders
            token = result.value.nextToken
          }

          is S3Result.Failure -> {
            destination.update { it.copy(loading = false, error = result.failure) }
            return@launch
          }
        }

        pages++
      } while (token != null && pages < MAX_FOLDER_PAGES)

      destination.update { it.copy(loading = false, folders = folders.sortedBy { folder -> folder.name.lowercase() }) }
    }
  }
}
