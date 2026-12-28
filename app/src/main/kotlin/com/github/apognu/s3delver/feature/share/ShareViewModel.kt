package com.github.apognu.s3delver.feature.share

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.s3.ObjectBrowser
import com.github.apognu.s3delver.data.s3.ObjectOperations
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.transfers.TransferRepository
import com.github.apognu.s3delver.feature.conflicts.ConflictResolver
import com.github.apognu.s3delver.feature.folders.FolderNavigator
import com.github.apognu.s3delver.feature.folders.FolderPickerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class ShareState(
  val buckets: List<Bucket>? = null,
  val picker: FolderPickerState = FolderPickerState(),
  val preparing: Boolean = false,
  val uploadError: S3Failure? = null,
  val queued: Int? = null,
) {
  val bucket get() = picker.bucket
}

private data class Submission(
  val preparing: Boolean = false,
  val error: S3Failure? = null,
  val queued: Int? = null,
)

@HiltViewModel
class ShareViewModel @Inject constructor(
  repository: BucketRepository,
  browser: ObjectBrowser,
  operations: ObjectOperations,
  private val transfers: TransferRepository,
) : ViewModel() {
  private val submission = MutableStateFlow(Submission())

  val navigator = FolderNavigator(viewModelScope, browser, operations)
  val conflicts = ConflictResolver()

  val state: StateFlow<ShareState> = combine(repository.observeAll(), navigator.state, submission) { buckets, picker, submission ->
    ShareState(
      buckets = buckets,
      picker = picker,
      preparing = submission.preparing,
      uploadError = submission.error,
      queued = submission.queued,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShareState())

  fun selectBucket(bucket: Bucket) = navigator.open(bucket)

  fun up() {
    submission.update { it.copy(error = null) }

    if (!navigator.up()) {
      navigator.close()
    }
  }

  fun dismissUploadError() = submission.update { it.copy(error = null) }

  fun upload(uris: List<Uri>) {
    val picker = navigator.state.value
    val bucket = picker.bucket ?: return

    if (submission.value.preparing) {
      return
    }

    viewModelScope.launch {
      submission.value = Submission(preparing = true)

      try {
        val plan = transfers.planUploads(bucket.id, picker.path, uris)
        val choices = conflicts.ask(plan.conflicts)

        submission.value = if (choices == null) Submission() else Submission(queued = transfers.upload(plan, choices))
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        submission.value = Submission(error = S3Failure.FileUnreadable)
      }
    }
  }
}
