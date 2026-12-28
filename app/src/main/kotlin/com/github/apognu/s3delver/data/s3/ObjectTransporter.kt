package com.github.apognu.s3delver.data.s3

import com.github.apognu.s3delver.data.buckets.Bucket
import javax.inject.Inject
import javax.inject.Singleton

// Carries objects between servers that cannot reach each other, holding a single part in memory at a time.
@Singleton
class ObjectTransporter @Inject constructor(
  private val browser: ObjectBrowser,
  private val reader: ObjectReader,
  private val uploader: ObjectUploader,
) {
  suspend fun copy(source: Bucket, sourcePath: String, target: Bucket, targetPath: String, onProgress: suspend (Long) -> Unit) {
    val details = when (val result = browser.details(source, sourcePath)) {
      is S3Result.Success -> result.value
      is S3Result.Failure -> throw S3FailureException(result.failure)
    }

    val headers = ObjectHeaders(
      contentType = details.contentType,
      cacheControl = details.cacheControl,
      contentEncoding = details.contentEncoding,
      contentDisposition = details.contentDisposition,
      contentLanguage = details.contentLanguage,
      metadata = details.metadata,
    )

    var offset = 0L

    uploader.upload(
      bucket = target,
      path = targetPath,
      size = details.size,
      headers = headers,
      chunks = { size ->
        val expected = minOf(size.toLong(), details.size - offset).toInt()

        if (expected == 0) {
          ByteArray(0)
        } else {
          val chunk = reader.read(source, sourcePath, offset, expected, details.eTag)

          // The uploader takes a short part for the end of the file, which would silently truncate the copy.
          if (chunk.size != expected) {
            throw S3FailureException(S3Failure.Other(null))
          }

          offset += expected
          chunk
        }
      },
      onProgress = onProgress,
    )
  }
}
