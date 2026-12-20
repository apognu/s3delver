package com.github.apognu.s3delver.feature.folders

import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.ObjectBrowser
import com.github.apognu.s3delver.data.s3.ObjectOperations
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3Folder
import com.github.apognu.s3delver.data.s3.S3Result
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MAX_FOLDER_PAGES = 10

data class FolderPickerState(
  val bucket: Bucket? = null,
  val path: String = "",
  val folders: List<S3Folder> = emptyList(),
  val loading: Boolean = false,
  val error: S3Failure? = null,
)

interface FolderPickerActions {
  fun openFolder(path: String)

  fun retry()

  fun createFolder(name: String)
}

object PreviewFolderPickerActions : FolderPickerActions {
  override fun openFolder(path: String) = Unit
  override fun retry() = Unit
  override fun createFolder(name: String) = Unit
}

class FolderNavigator(
  private val scope: CoroutineScope,
  private val browser: ObjectBrowser,
  private val operations: ObjectOperations,
) : FolderPickerActions {
  private val mutableState = MutableStateFlow(FolderPickerState())
  private var job: Job? = null

  val state: StateFlow<FolderPickerState> = mutableState.asStateFlow()

  fun open(bucket: Bucket, path: String = "") = navigate(bucket, path) { fetch(bucket, path) }

  override fun openFolder(path: String) {
    val bucket = mutableState.value.bucket ?: return

    open(bucket, path)
  }

  fun up(): Boolean {
    val current = mutableState.value
    val bucket = current.bucket ?: return false

    if (current.path.isEmpty()) {
      return false
    }

    open(bucket, ObjectPath.parent(current.path))

    return true
  }

  fun close() {
    job?.cancel()
    mutableState.value = FolderPickerState()
  }

  override fun retry() = openFolder(mutableState.value.path)

  override fun createFolder(name: String) {
    val current = mutableState.value
    val bucket = current.bucket ?: return
    val path = current.path + name + "/"

    navigate(bucket, current.path) {
      when (val result = operations.createFolder(bucket, path)) {
        is S3Result.Success -> mutableState.value = FolderPickerState(bucket = bucket, path = path)

        is S3Result.Failure -> if (result.failure is S3Failure.AlreadyExists) {
          mutableState.value = FolderPickerState(bucket = bucket, path = path, loading = true)
          fetch(bucket, path)
        } else {
          mutableState.update { it.copy(loading = false, error = result.failure) }
        }
      }
    }
  }

  private fun navigate(bucket: Bucket, path: String, block: suspend () -> Unit) {
    job?.cancel()
    mutableState.value = FolderPickerState(bucket = bucket, path = path, loading = true)
    job = scope.launch { block() }
  }

  private suspend fun fetch(bucket: Bucket, path: String) {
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
          mutableState.update { it.copy(loading = false, error = result.failure) }
          return
        }
      }

      pages++
    } while (token != null && pages < MAX_FOLDER_PAGES)

    mutableState.update { it.copy(loading = false, folders = folders.sortedBy { folder -> folder.name.lowercase() }) }
  }
}
