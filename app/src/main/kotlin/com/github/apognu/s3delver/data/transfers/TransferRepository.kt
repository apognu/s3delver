package com.github.apognu.s3delver.data.transfers

import android.net.Uri
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.db.TransferDao
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.db.TransferEntity
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.data.s3.ConflictChoice
import com.github.apognu.s3delver.data.s3.CopyPlan
import com.github.apognu.s3delver.data.s3.ObjectLookup
import com.github.apognu.s3delver.data.s3.ResolvedCopy
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Result
import com.github.apognu.s3delver.data.s3.resolveDestinations
import com.github.apognu.s3delver.data.s3.s3Call
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass

sealed interface DownloadDestination {
  val uri: Uri

  data class Document(override val uri: Uri) : DownloadDestination
  data class Tree(override val uri: Uri) : DownloadDestination
}

data class PendingUpload(val file: LocalFile, val path: String)

data class UploadPlan(
  val bucketId: Long,
  val uploads: List<PendingUpload>,
  val taken: Set<String>,
) {
  val conflicts: List<String>
    get() = uploads.map { it.path }.distinct().filter { it in taken }
}

@Singleton
class TransferRepository @Inject constructor(
  private val dao: TransferDao,
  private val buckets: BucketRepository,
  private val lookup: ObjectLookup,
  private val workManager: WorkManager,
  private val files: LocalFiles,
  private val settings: AppSettings,
) {
  suspend fun planUploads(bucketId: Long, folder: String, uris: List<Uri>): UploadPlan = plan(bucketId) {
    uris.map { uri -> files.describe(uri).let { PendingUpload(it, folder + it.name) } }
  }

  suspend fun planFolderUpload(bucketId: Long, folder: String, tree: Uri): UploadPlan = plan(bucketId) {
    files.persist(tree)
    files.describeTree(tree).map { (path, file) -> PendingUpload(file, folder + path) }
  }

  // Uploads can be queued offline, in which case the worker is the one to find out about existing files.
  private suspend fun plan(bucketId: Long, describe: suspend () -> List<PendingUpload>): UploadPlan {
    val bucket = buckets.get(bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

    bucket.requireWritable()

    val uploads = describe()

    val existing = when (val result = s3Call { lookup.existing(bucket, uploads.map { it.path }) }) {
      is S3Result.Success -> result.value
      is S3Result.Failure -> emptySet()
    }

    return UploadPlan(bucketId, uploads, existing + incomingPaths(bucketId))
  }

  suspend fun upload(plan: UploadPlan, choices: Map<String, ConflictChoice>): Int {
    val bucket = buckets.get(plan.bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

    val destinations = resolveDestinations(plan.uploads.map { it.path }, plan.taken, choices) { path ->
      when (val result = s3Call { lookup.exists(bucket, path) }) {
        is S3Result.Success -> result.value
        is S3Result.Failure -> false
      }
    }

    plan.uploads.zip(destinations).forEach { (upload, destination) ->
      if (destination == null) return@forEach

      val source = files.retain(upload.file)

      enqueue(
        TransferEntity(
          id = "",
          direction = TransferDirection.Upload,
          bucketId = plan.bucketId,
          path = destination.path,
          uri = source.toString(),
          size = upload.file.size,
          contentType = upload.file.contentType,
          createdAt = System.currentTimeMillis(),
          overwrite = destination.overwrite,
        ),
      )
    }

    return destinations.count { it != null }
  }

  suspend fun copy(plan: CopyPlan, copies: List<ResolvedCopy>) {
    copies.forEach { (file, destination) ->
      enqueue(
        TransferEntity(
          id = "",
          direction = TransferDirection.Copy,
          bucketId = plan.target.id,
          path = destination.path,
          uri = "",
          size = file.size,
          contentType = null,
          createdAt = System.currentTimeMillis(),
          overwrite = destination.overwrite,
          sourceBucketId = plan.source.id,
          sourcePath = file.path,
        ),
      )
    }
  }

  suspend fun download(bucketId: Long, objects: List<S3File>, base: String, destination: DownloadDestination) {
    val types = objects.map { contentTypeOf(it.path) ?: DEFAULT_CONTENT_TYPE }

    val targets = when (destination) {
      is DownloadDestination.Document -> listOf(destination.uri)
      is DownloadDestination.Tree -> files.createInTree(destination.uri, objects.map { it.path.removePrefix(base) }.zip(types))
    }

    files.persist(destination.uri)

    objects.forEachIndexed { index, file ->
      enqueue(
        TransferEntity(
          id = "",
          direction = TransferDirection.Download,
          bucketId = bucketId,
          path = file.path,
          uri = targets[index].toString(),
          size = file.size,
          contentType = types[index],
          createdAt = System.currentTimeMillis(),
        ),
      )
    }
  }

  fun observe(): Flow<List<Transfer>> =
    combine(dao.observeAll(), workManager.getWorkInfosByTagFlow(TRANSFER_TAG)) { entities, infos ->
      val byId = infos.associateBy { it.id }

      entities.mapNotNull { entity ->
        byId[UUID.fromString(entity.id)]?.let { entity.toTransfer(it) }
      }
    }.flowOn(Dispatchers.Default)

  fun cancel(id: UUID) {
    workManager.cancelWorkById(id)
  }

  suspend fun retry(id: UUID, overwrite: Boolean = false) {
    val entity = dao.get(id.toString()) ?: return

    dao.delete(listOf(entity.id))
    enqueue(entity.copy(createdAt = System.currentTimeMillis(), overwrite = entity.overwrite || overwrite))
  }

  suspend fun clearFinished() {
    val active = activeIds()
    val (kept, finished) = dao.all().partition { it.id in active }

    dao.delete(finished.map { it.id })
    workManager.pruneWork()
    files.releaseUnused(kept.map { it.uri.toUri() })
  }

  private suspend fun activeIds(): Set<String> =
    workManager.getWorkInfosByTagFlow(TRANSFER_TAG).first()
      .filterNot { it.state.isFinished }
      .mapTo(HashSet()) { it.id.toString() }

  suspend fun incomingPaths(bucketId: Long): Set<String> {
    val active = activeIds()

    return dao.all()
      .filter { it.id in active && it.bucketId == bucketId && it.direction != TransferDirection.Download }
      .mapTo(HashSet()) { it.path }
  }

  private suspend fun enqueue(entity: TransferEntity) {
    val worker: KClass<out ListenableWorker> = when (entity.direction) {
      TransferDirection.Upload -> UploadWorker::class
      TransferDirection.Download -> DownloadWorker::class
      TransferDirection.Copy -> CopyWorker::class
    }

    val network = if (settings.settings.value.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED

    val request = OneTimeWorkRequest.Builder(worker.java)
      .setConstraints(Constraints(requiredNetworkType = network))
      .addTag(TRANSFER_TAG)
      .build()

    dao.insert(entity.copy(id = request.id.toString()))
    workManager.enqueue(request)
  }

  private fun TransferEntity.toTransfer(info: WorkInfo): Transfer {
    val started = info.progress.keyValueMap.containsKey(TransferData.TRANSFERRED)

    val status = when (info.state) {
      WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> TransferStatus.Queued
      WorkInfo.State.RUNNING -> if (started) TransferStatus.Running else TransferStatus.Queued
      WorkInfo.State.SUCCEEDED -> TransferStatus.Succeeded
      WorkInfo.State.FAILED -> TransferStatus.Failed
      WorkInfo.State.CANCELLED -> TransferStatus.Cancelled
    }

    return Transfer(
      id = info.id,
      direction = direction,
      bucketId = bucketId,
      path = path,
      uri = uri.toUri(),
      contentType = contentType,
      status = status,
      transferred = if (status == TransferStatus.Succeeded) size ?: 0 else info.progress.getLong(TransferData.TRANSFERRED, 0),
      total = size,
      failure = TransferData.failure(info.outputData),
    )
  }
}
