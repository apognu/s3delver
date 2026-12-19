package com.github.apognu.s3delver.data.transfers

import android.net.Uri
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.github.apognu.s3delver.data.db.TransferDao
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.db.TransferEntity
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.data.s3.S3File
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

@Singleton
class TransferRepository @Inject constructor(
  private val dao: TransferDao,
  private val workManager: WorkManager,
  private val files: LocalFiles,
  private val settings: AppSettings,
) {
  suspend fun upload(bucketId: Long, folder: String, uris: List<Uri>) {
    uris.forEach { uri ->
      val file = files.describe(uri)
      val source = files.retain(file)

      enqueue(
        TransferEntity(
          id = "",
          direction = TransferDirection.Upload,
          bucketId = bucketId,
          path = folder + file.name,
          uri = source.toString(),
          size = file.size,
          contentType = file.contentType,
          createdAt = System.currentTimeMillis(),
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

  suspend fun retry(id: UUID) {
    val entity = dao.get(id.toString()) ?: return

    dao.delete(listOf(entity.id))
    enqueue(entity.copy(createdAt = System.currentTimeMillis()))
  }

  suspend fun clearFinished() {
    val active = workManager.getWorkInfosByTagFlow(TRANSFER_TAG).first()
      .filterNot { it.state.isFinished }
      .map { it.id.toString() }
      .toSet()

    val (kept, finished) = dao.all().partition { it.id in active }

    dao.delete(finished.map { it.id })
    workManager.pruneWork()
    files.releaseUnused(kept.map { it.uri.toUri() })
  }

  private suspend fun enqueue(entity: TransferEntity) {
    val worker: KClass<out ListenableWorker> = when (entity.direction) {
      TransferDirection.Upload -> UploadWorker::class
      TransferDirection.Download -> DownloadWorker::class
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
