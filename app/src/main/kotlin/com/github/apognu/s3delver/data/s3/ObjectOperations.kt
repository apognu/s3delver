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
  private val lookup: ObjectLookup,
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

    pending.firstOrNull { lookup.exists(bucket, it.target) }?.let {
      throw S3FailureException(S3Failure.AlreadyExists(ObjectPath.name(it.target)))
    }

    val objects = pending.flatMap { relocation -> expand(client, bucket, relocation.source).map { relocation to it } }
    var progress = OperationProgress(total = objects.size * 2)

    emit(progress)

    objects.forEach { (relocation, obj) ->
      copy(client, bucket, obj, bucket, relocation.targetOf(obj.path))

      progress = progress.copy(done = progress.done + 1)
      emit(progress)
    }

    deleteBatched(client, bucket, objects.map { (_, obj) -> obj.path }, progress)
  }

  suspend fun planCopy(source: Bucket, entries: List<S3Entry>, target: Bucket, folder: String): CopyPlan {
    target.requireWritable()

    val client = clients.client(source.connection)

    val objects = entries.flatMap { entry ->
      val root = copyTarget(source, entry, target, folder) { lookup.exists(target, it) }

      expand(client, source, entry).map { ObjectCopy(S3File(it.path, it.size, null), root + it.path.removePrefix(entry.path)) }
    }

    val (folders, copies) = objects.partition { it.source.path.endsWith("/") }

    return CopyPlan(
      source = source,
      target = target,
      copies = copies,
      folders = folders.map { it.target },
      taken = lookup.existing(target, copies.map { it.target }),
    )
  }

  suspend fun resolve(plan: CopyPlan, choices: Map<String, ConflictChoice>): List<ResolvedCopy> {
    val destinations = resolveDestinations(plan.copies.map { it.target }, plan.taken, choices) { lookup.exists(plan.target, it) }

    return plan.copies.zip(destinations).mapNotNull { (copy, destination) -> destination?.let { ResolvedCopy(copy.source, it) } }
  }

  fun copy(plan: CopyPlan, copies: List<ResolvedCopy>): Flow<OperationProgress> = changing(plan.target) {
    val client = clients.client(plan.target.connection)
    var progress = OperationProgress(total = copies.size)

    emit(progress)

    copies.forEach { (file, destination) ->
      copy(client, plan.source, StoredObject(file.path, file.size), plan.target, destination.path)

      progress = progress.copy(done = progress.done + 1)
      emit(progress)
    }
  }

  suspend fun createCopiedFolders(plan: CopyPlan) {
    plan.folders.filterNot { lookup.exists(plan.target, it) }.forEach { putFolder(plan.target, it) }
  }

  suspend fun createFolder(bucket: Bucket, path: String): S3Result<Unit> = s3Call {
    bucket.requireWritable()

    if (lookup.exists(bucket, path)) {
      throw S3FailureException(S3Failure.AlreadyExists(ObjectPath.name(path)))
    }

    putFolder(bucket, path)
  }

  private suspend fun putFolder(bucket: Bucket, path: String) {
    clients.client(bucket.connection).putObject {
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
    bucket.requireWritable()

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

  private suspend fun copy(client: S3Client, source: Bucket, obj: StoredObject, target: Bucket, path: String) {
    val from = copySource(source.name, source.rootPrefix + obj.path)
    val targetKey = target.rootPrefix + path

    if (obj.size <= MAX_COPY_SIZE) {
      client.copyObject {
        bucket = target.name
        key = targetKey
        copySource = from
      }

      return
    }

    multipartCopy(client, source, obj, from, target, targetKey)
  }

  private suspend fun multipartCopy(
    client: S3Client,
    source: Bucket,
    obj: StoredObject,
    from: String,
    target: Bucket,
    targetKey: String,
  ) {
    val head = client.headObject {
      bucket = source.name
      key = source.rootPrefix + obj.path
    }

    val uploadId = client.createMultipartUpload {
      bucket = target.name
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
          bucket = target.name
          key = targetKey
          this.uploadId = uploadId
          partNumber = index + 1
          copySource = from
          copySourceRange = "bytes=${range.first}-${range.last}"
        }

        CompletedPart {
          partNumber = index + 1
          eTag = response.copyPartResult?.eTag
        }
      }

      client.completeMultipartUpload {
        bucket = target.name
        key = targetKey
        this.uploadId = uploadId
        multipartUpload = CompletedMultipartUpload { this.parts = parts }
      }
    } catch (e: Throwable) {
      withContext(NonCancellable) {
        runCatching {
          client.abortMultipartUpload {
            bucket = target.name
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
