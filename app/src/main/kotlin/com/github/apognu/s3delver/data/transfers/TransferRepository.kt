package com.github.apognu.s3delver.data.transfers

import android.net.Uri
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.github.apognu.s3delver.data.db.TransferDao
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.db.TransferEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransferRepository @Inject constructor(
  private val dao: TransferDao,
  private val workManager: WorkManager,
  private val files: LocalFiles,
) {
  suspend fun upload(bucketId: Long, folder: String, uris: List<Uri>) {
    uris.forEach { uri ->
      val file = files.describe(uri)
      val source = files.retain(file)

      val request = OneTimeWorkRequestBuilder<UploadWorker>()
        .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
        .addTag(TRANSFER_TAG)
        .build()

      dao.insert(
        TransferEntity(
          id = request.id.toString(),
          direction = TransferDirection.Upload,
          bucketId = bucketId,
          path = folder + file.name,
          uri = source.toString(),
          size = file.size,
          contentType = file.contentType,
          createdAt = System.currentTimeMillis(),
        ),
      )

      workManager.enqueue(request)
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
      bucketId = bucketId,
      path = path,
      status = status,
      transferred = if (status == TransferStatus.Succeeded) size ?: 0 else info.progress.getLong(TransferData.TRANSFERRED, 0),
      total = size,
      failure = TransferData.failure(info.outputData),
    )
  }
}
