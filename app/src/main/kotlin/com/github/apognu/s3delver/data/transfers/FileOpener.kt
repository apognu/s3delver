package com.github.apognu.s3delver.data.transfers

import android.net.Uri
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.ObjectDownloader
import com.github.apognu.s3delver.data.s3.S3File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val ANY_CONTENT_TYPE = "*/*"

data class OpenRequest(
  val uri: Uri,
  val contentType: String,
)

@Singleton
class FileOpener @Inject constructor(
  private val files: LocalFiles,
  private val downloader: ObjectDownloader,
) {
  suspend fun prepare(bucket: Bucket, file: S3File, onProgress: suspend (Long) -> Unit): OpenRequest {
    val target = withContext(Dispatchers.IO) { files.openCacheFile(file.name) }

    val served = withContext(Dispatchers.IO) { target.outputStream() }.use { output ->
      downloader.download(bucket, file.path, output, onProgress)
    }

    val contentType = contentTypeOf(file.path) ?: served?.takeUnless { it == DEFAULT_CONTENT_TYPE } ?: ANY_CONTENT_TYPE

    return OpenRequest(files.shareable(target), contentType)
  }
}
