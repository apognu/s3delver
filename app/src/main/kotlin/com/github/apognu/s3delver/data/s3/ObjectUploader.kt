package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.abortMultipartUpload
import aws.sdk.kotlin.services.s3.completeMultipartUpload
import aws.sdk.kotlin.services.s3.createMultipartUpload
import aws.sdk.kotlin.services.s3.model.CompletedMultipartUpload
import aws.sdk.kotlin.services.s3.model.CompletedPart
import aws.sdk.kotlin.services.s3.putObject
import aws.sdk.kotlin.services.s3.uploadPart
import aws.smithy.kotlin.runtime.content.ByteStream
import com.github.apognu.s3delver.data.buckets.Bucket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

private const val MIB = 1024L * 1024
private const val MIN_PART_SIZE = 8 * MIB
private const val UNKNOWN_SIZE_PART_SIZE = 16 * MIB
private const val MAX_PARTS = 10_000

fun uploadPartSize(size: Long?): Int {
  if (size == null) {
    return UNKNOWN_SIZE_PART_SIZE.toInt()
  }

  val needed = (size + MAX_PARTS - 1) / MAX_PARTS
  val rounded = (needed + MIB - 1) / MIB * MIB

  return maxOf(MIN_PART_SIZE, rounded).toInt()
}

data class ObjectHeaders(
  val contentType: String? = null,
  val cacheControl: String? = null,
  val contentEncoding: String? = null,
  val contentDisposition: String? = null,
  val contentLanguage: String? = null,
  val metadata: Map<String, String> = emptyMap(),
)

fun interface ChunkSource {
  suspend fun next(size: Int): ByteArray
}

@Singleton
class ObjectUploader @Inject constructor(
  private val clients: S3ClientFactory,
  private val invalidations: ListingInvalidations,
) {
  suspend fun upload(
    bucket: Bucket,
    path: String,
    input: InputStream,
    size: Long?,
    contentType: String?,
    onProgress: suspend (Long) -> Unit,
  ) = upload(bucket, path, size, ObjectHeaders(contentType = contentType), { input.readChunk(it) }, onProgress)

  suspend fun upload(
    bucket: Bucket,
    path: String,
    size: Long?,
    headers: ObjectHeaders,
    chunks: ChunkSource,
    onProgress: suspend (Long) -> Unit,
  ) {
    bucket.requireWritable()

    val client = clients.client(bucket.connection)
    val key = bucket.rootPrefix + path
    val partSize = uploadPartSize(size)
    val first = chunks.next(partSize)

    if (first.size < partSize) {
      client.putObject {
        this.bucket = bucket.name
        this.key = key
        contentType = headers.contentType
        cacheControl = headers.cacheControl
        contentEncoding = headers.contentEncoding
        contentDisposition = headers.contentDisposition
        contentLanguage = headers.contentLanguage
        metadata = headers.metadata
        body = ByteStream.fromBytes(first)
      }

      onProgress(first.size.toLong())
    } else {
      multipartUpload(client, bucket, key, headers, first, partSize, chunks, onProgress)
    }

    invalidations.invalidate(bucket.id)
  }

  private suspend fun multipartUpload(
    client: S3Client,
    bucket: Bucket,
    key: String,
    headers: ObjectHeaders,
    first: ByteArray,
    partSize: Int,
    chunks: ChunkSource,
    onProgress: suspend (Long) -> Unit,
  ) {
    val uploadId = client.createMultipartUpload {
      this.bucket = bucket.name
      this.key = key
      contentType = headers.contentType
      cacheControl = headers.cacheControl
      contentEncoding = headers.contentEncoding
      contentDisposition = headers.contentDisposition
      contentLanguage = headers.contentLanguage
      metadata = headers.metadata
    }.uploadId!!

    try {
      val parts = mutableListOf<CompletedPart>()
      var chunk = first
      var sent = 0L

      while (chunk.isNotEmpty()) {
        val number = parts.size + 1

        val response = client.uploadPart {
          this.bucket = bucket.name
          this.key = key
          this.uploadId = uploadId
          partNumber = number
          body = ByteStream.fromBytes(chunk)
        }

        parts += CompletedPart {
          partNumber = number
          eTag = response.eTag
        }

        sent += chunk.size
        onProgress(sent)

        chunk = chunks.next(partSize)
      }

      client.completeMultipartUpload {
        this.bucket = bucket.name
        this.key = key
        this.uploadId = uploadId
        multipartUpload = CompletedMultipartUpload { this.parts = parts }
      }
    } catch (e: Throwable) {
      withContext(NonCancellable) {
        runCatching {
          client.abortMultipartUpload {
            this.bucket = bucket.name
            this.key = key
            this.uploadId = uploadId
          }
        }
      }

      throw e
    }
  }
}

internal suspend fun InputStream.readChunk(size: Int): ByteArray = withContext(Dispatchers.IO) {
  val buffer = ByteArray(size)
  var filled = 0

  while (filled < size) {
    val read = read(buffer, filled, size - filled)

    if (read < 0) {
      break
    }

    filled += read
  }

  if (filled == size) buffer else buffer.copyOf(filled)
}
