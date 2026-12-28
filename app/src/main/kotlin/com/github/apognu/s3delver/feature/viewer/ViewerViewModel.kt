package com.github.apognu.s3delver.feature.viewer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.data.prefs.BrowserPreferences
import com.github.apognu.s3delver.data.s3.ObjectBrowser
import com.github.apognu.s3delver.data.s3.ObjectDownloader
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.ObjectReader
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Result
import com.github.apognu.s3delver.data.s3.sortEntries
import com.github.apognu.s3delver.data.s3.toS3Failure
import com.github.apognu.s3delver.data.transfers.FileOpener
import com.github.apognu.s3delver.data.transfers.OpenRequest
import com.github.apognu.s3delver.feature.browser.OpeningState
import com.github.apognu.s3delver.navigation.Viewer
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

private const val MAX_TEXT_SIZE = 1024 * 1024
private const val MAX_SIBLING_PAGES = 10

sealed interface ViewerContent {
  data class Loading(val transferred: Long = 0) : ViewerContent
  data class Images(val bucket: Bucket, val files: List<S3File>) : ViewerContent
  data class Text(val lines: List<String>, val truncated: Boolean) : ViewerContent
  data class Pdf(val document: PdfDocument) : ViewerContent
  data class Failed(val failure: S3Failure) : ViewerContent
}

data class ViewerState(
  val file: S3File,
  val content: ViewerContent = ViewerContent.Loading(),
  val opening: OpeningState? = null,
  val openRequest: OpenRequest? = null,
  val openFailure: S3Failure? = null,
)

@HiltViewModel(assistedFactory = ViewerViewModel.Factory::class)
class ViewerViewModel @AssistedInject constructor(
  @Assisted private val route: Viewer,
  @ApplicationContext private val context: Context,
  private val buckets: BucketRepository,
  private val browser: ObjectBrowser,
  private val reader: ObjectReader,
  private val downloader: ObjectDownloader,
  private val opener: FileOpener,
  private val preferences: BrowserPreferences,
  private val settings: AppSettings,
) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(route: Viewer): ViewerViewModel
  }

  private val file = S3File(route.path, route.size, route.lastModified)
  private val mutableState = MutableStateFlow(ViewerState(file))

  private var document: PdfDocument? = null
  private var openJob: Job? = null

  val state: StateFlow<ViewerState> = mutableState.asStateFlow()

  init {
    load()
  }

  fun load() {
    show(ViewerContent.Loading())

    viewModelScope.launch {
      try {
        val bucket = buckets.get(route.bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

        when (viewerType(file.path)) {
          ViewerType.Image -> showImages(bucket)
          ViewerType.Text -> showText(bucket)
          ViewerType.Pdf -> showPdf(bucket)
          null -> throw S3FailureException(S3Failure.NotViewable)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        show(ViewerContent.Failed(e.toS3Failure()))
      }
    }
  }

  // The image itself does not wait for its neighbors, which only matter once the user swipes.
  private suspend fun showImages(bucket: Bucket) {
    show(ViewerContent.Images(bucket, listOf(file)))

    val folder = ObjectPath.parent(file.path)
    val files = mutableListOf<S3File>()
    var token: String? = null
    var pages = 0

    do {
      val page = (browser.list(bucket, folder, token) as? S3Result.Success)?.value ?: return

      files += page.files
      token = page.nextToken
      pages++
    } while (token != null && pages < MAX_SIBLING_PAGES)

    val showHidden = settings.settings.value.showHidden

    val images = withContext(Dispatchers.Default) {
      sortEntries(emptyList(), files, preferences.sort.value)
        .filterIsInstance<S3File>()
        .filter { viewerType(it.path) == ViewerType.Image }
        .filter { it.path == file.path || showHidden || !ObjectPath.hidden(it.path, folder) }
    }

    if (images.any { it.path == file.path }) {
      show(ViewerContent.Images(bucket, images))
    }
  }

  private suspend fun showText(bucket: Bucket) {
    val bytes = if (file.size == 0L) ByteArray(0) else reader.read(bucket, file.path, 0, MAX_TEXT_SIZE)
    val truncated = file.size > bytes.size

    val lines = withContext(Dispatchers.Default) { decodeText(bytes, truncated)?.let(::textLines) }
      ?: throw S3FailureException(S3Failure.NotViewable)

    show(ViewerContent.Text(lines, truncated))
  }

  private suspend fun showPdf(bucket: Bucket) {
    val target = withContext(Dispatchers.IO) { File.createTempFile("viewer", ".pdf", context.cacheDir) }

    try {
      withContext(Dispatchers.IO) { target.outputStream() }.use { output ->
        downloader.download(bucket, file.path, output) { show(ViewerContent.Loading(it)) }
      }

      show(ViewerContent.Pdf(PdfDocument.open(target).also { document = it }))
    } finally {
      if (document == null) {
        target.delete()
      }
    }
  }

  fun openWith(file: S3File) {
    openJob?.cancel()

    openJob = viewModelScope.launch {
      mutableState.update { it.copy(opening = OpeningState(file)) }

      try {
        val bucket = buckets.get(route.bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

        val request = opener.prepare(bucket, file) { transferred ->
          mutableState.update { it.copy(opening = it.opening?.copy(transferred = transferred)) }
        }

        mutableState.update { it.copy(opening = null, openRequest = request) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        mutableState.update { it.copy(opening = null, openFailure = e.toS3Failure()) }
      }
    }
  }

  fun cancelOpening() {
    openJob?.cancel()
    mutableState.update { it.copy(opening = null) }
  }

  fun consumeOpenRequest() = mutableState.update { it.copy(openRequest = null) }

  fun dismissOpenFailure() = mutableState.update { it.copy(openFailure = null) }

  private fun show(content: ViewerContent) = mutableState.update { it.copy(content = content) }

  override fun onCleared() {
    document?.close()
  }
}
