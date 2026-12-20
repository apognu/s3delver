package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.abortMultipartUpload
import aws.sdk.kotlin.services.s3.completeMultipartUpload
import aws.sdk.kotlin.services.s3.copyObject
import aws.sdk.kotlin.services.s3.createMultipartUpload
import aws.sdk.kotlin.services.s3.deleteObjects
import aws.sdk.kotlin.services.s3.headObject
import aws.sdk.kotlin.services.s3.listObjectsV2
import aws.sdk.kotlin.services.s3.model.CompletedMultipartUpload
import aws.sdk.kotlin.services.s3.model.CompletedPart
import aws.sdk.kotlin.services.s3.model.Delete
import aws.sdk.kotlin.services.s3.model.ObjectIdentifier
import aws.sdk.kotlin.services.s3.putObject
import aws.sdk.kotlin.services.s3.uploadPartCopy
import aws.smithy.kotlin.runtime.content.ByteStream
import com.github.apognu.s3delver.data.buckets.Bucket
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

data class OperationProgress(val done: Int = 0, val total: Int? = null)

private const val DELETE_BATCH_SIZE = 1_000

private data class StoredObject(val path: String, val size: Long)

@Singleton
class ObjectOperations @Inject constructor(
  private val clients: S3ClientFactory,
  private val invalidations: ListingInvalidations,
) {
  fun delete(bucket: Bucket, entries: List<S3Entry>): Flow<OperationProgress> = changing(bucket) {
    emit(OperationProgress())

    val client = clients.client(bucket.connection)
    val paths = entries.flatMap { expand(client, bucket, it) }.map { it.path }

    deleteBatched(client, bucket, paths, OperationProgress(total = paths.size))
  }

  fun relocate(bucket: Bucket, relocations: List<Relocation>): Flow<OperationProgress> = changing(bucket) {
    emit(OperationProgress())

    val client = clients.client(bucket.connection)
    val pending = relocations.filterNot { it.noop }

    if (pending.any { it.intoItself }) {
      throw S3FailureException(S3Failure.MoveIntoItself)
    }

    pending.firstOrNull { exists(client, bucket, it.target) }?.let {
      throw S3FailureException(S3Failure.AlreadyExists(ObjectPath.name(it.target)))
    }

    val objects = pending.flatMap { relocation -> expand(client, bucket, relocation.source).map { relocation to it } }
    var progress = OperationProgress(total = objects.size * 2)

    emit(progress)

    objects.forEach { (relocation, obj) ->
      copy(client, bucket, obj, relocation.targetOf(obj.path))

      progress = progress.copy(done = progress.done + 1)
      emit(progress)
    }

    deleteBatched(client, bucket, objects.map { (_, obj) -> obj.path }, progress)
  }

  suspend fun createFolder(bucket: Bucket, path: String): S3Result<Unit> = s3Call {
    val client = clients.client(bucket.connection)

    if (exists(client, bucket, path)) {
      throw S3FailureException(S3Failure.AlreadyExists(ObjectPath.name(path)))
    }

    client.putObject {
      this.bucket = bucket.name
      key = bucket.rootPrefix + path
      body = ByteStream.fromBytes(ByteArray(0))
    }

    invalidations.invalidate(bucket.id)
  }

  suspend fun files(bucket: Bucket, entries: List<S3Entry>): List<S3File> {
    val client = clients.client(bucket.connection)

    return entries
      .flatMap { expand(client, bucket, it) }
      .filterNot { it.path.endsWith("/") }
      .distinctBy { it.path }
      .map { S3File(it.path, it.size, null) }
  }

  // Failed or cancelled operations may still have changed part of the bucket.
  private fun changing(bucket: Bucket, block: suspend FlowCollector<OperationProgress>.() -> Unit) = flow {
    try {
      block()
    } finally {
      invalidations.invalidate(bucket.id)
    }
  }

  private suspend fun FlowCollector<OperationProgress>.deleteBatched(
    client: S3Client,
    bucket: Bucket,
    paths: List<String>,
    initial: OperationProgress,
  ) {
    var progress = initial

    emit(progress)

    paths.chunked(DELETE_BATCH_SIZE).forEach { batch ->
      val response = client.deleteObjects {
        this.bucket = bucket.name
        delete = Delete {
          quiet = true
          objects = batch.map { ObjectIdentifier { key = bucket.rootPrefix + it } }
        }
      }

      response.errors?.firstOrNull()?.let { error ->
        throw S3FailureException(S3Failure.Other(error.message ?: error.code))
      }

      progress = progress.copy(done = progress.done + batch.size)
      emit(progress)
    }
  }

  private suspend fun expand(client: S3Client, bucket: Bucket, entry: S3Entry): List<StoredObject> = when (entry) {
    is S3File -> listOf(StoredObject(entry.path, entry.size))
    is S3Folder -> listAll(client, bucket, entry.path)
  }

  private suspend fun listAll(client: S3Client, bucket: Bucket, path: String): List<StoredObject> {
    val objects = mutableListOf<StoredObject>()
    var token: String? = null

    do {
      val response = client.listObjectsV2 {
        this.bucket = bucket.name
        prefix = bucket.rootPrefix + path
        continuationToken = token
      }

      response.contents.orEmpty().forEach { obj ->
        val key = obj.key ?: return@forEach

        objects += StoredObject(key.removePrefix(bucket.rootPrefix), obj.size ?: 0)
      }

      token = response.nextContinuationToken.takeIf { response.isTruncated == true }
    } while (token != null)

    return objects
  }

  // Listing rather than HEAD, because a folder exists whenever any key starts with its prefix, and a file's own key always sorts first under that prefix.
  private suspend fun exists(client: S3Client, bucket: Bucket, path: String): Boolean {
    val key = bucket.rootPrefix + path

    val response = client.listObjectsV2 {
      this.bucket = bucket.name
      prefix = key
      maxKeys = 1
    }

    val first = response.contents?.firstOrNull()?.key ?: return false

    return path.endsWith("/") || first == key
  }

  private suspend fun copy(client: S3Client, bucket: Bucket, obj: StoredObject, target: String) {
    val source = copySource(bucket.name, bucket.rootPrefix + obj.path)

    if (obj.size <= MAX_COPY_SIZE) {
      client.copyObject {
        this.bucket = bucket.name
        key = bucket.rootPrefix + target
        copySource = source
      }

      return
    }

    multipartCopy(client, bucket, obj, source, bucket.rootPrefix + target)
  }

  private suspend fun multipartCopy(client: S3Client, bucket: Bucket, obj: StoredObject, source: String, targetKey: String) {
    val head = client.headObject {
      this.bucket = bucket.name
      key = bucket.rootPrefix + obj.path
    }

    val uploadId = client.createMultipartUpload {
      this.bucket = bucket.name
      key = targetKey
      contentType = head.contentType
      cacheControl = head.cacheControl
      contentEncoding = head.contentEncoding
      contentDisposition = head.contentDisposition
      contentLanguage = head.contentLanguage
      metadata = head.metadata
    }.uploadId!!

    try {
      val parts = copyParts(obj.size).mapIndexed { index, range ->
        val response = client.uploadPartCopy {
          this.bucket = bucket.name
          key = targetKey
          this.uploadId = uploadId
          partNumber = index + 1
          copySource = source
          copySourceRange = "bytes=${range.first}-${range.last}"
        }

        CompletedPart {
          partNumber = index + 1
          eTag = response.copyPartResult?.eTag
        }
      }

      client.completeMultipartUpload {
        this.bucket = bucket.name
        key = targetKey
        this.uploadId = uploadId
        multipartUpload = CompletedMultipartUpload { this.parts = parts }
      }
    } catch (e: Throwable) {
      withContext(NonCancellable) {
        runCatching {
          client.abortMultipartUpload {
            this.bucket = bucket.name
            key = targetKey
            this.uploadId = uploadId
          }
        }
      }

      throw e
    }
  }
}

fun copySource(bucket: String, key: String): String {
  val encoded = URLEncoder.encode(key, "UTF-8")
    .replace("+", "%20")
    .replace("%2F", "/")

  return "$bucket/$encoded"
}
