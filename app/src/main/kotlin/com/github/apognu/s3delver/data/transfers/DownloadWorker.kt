package com.github.apognu.s3delver.data.transfers

import android.content.Context
import android.util.Log
import androidx.core.net.toUri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkInfo
import androidx.work.WorkerParameters
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.db.TransferDao
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.s3.ObjectDownloader
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import com.github.apognu.s3delver.data.s3.toS3Failure
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.cancellation.CancellationException

@HiltWorker
class DownloadWorker @AssistedInject constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val dao: TransferDao,
  private val buckets: BucketRepository,
  private val downloader: ObjectDownloader,
  private val files: LocalFiles,
  private val notifications: TransferNotifications,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val transfer = dao.get(id.toString()) ?: return Result.failure()
    val name = ObjectPath.name(transfer.path)
    val target = transfer.uri.toUri()

    try {
      promote(notifications.waiting(id, name, TransferDirection.Download))

      transferPermits.withPermit {
        val bucket = buckets.get(transfer.bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

        setProgress(TransferData.progress(0))
        promote(notifications.transferring(id, name, TransferDirection.Download, bucket.title, 0, transfer.size))

        val output = try {
          files.openOutput(target)
        } catch (_: Exception) {
          throw S3FailureException(S3Failure.FileUnwritable)
        }

        output.use {
          downloader.download(bucket, transfer.path, it) { transferred ->
            setProgress(TransferData.progress(transferred))
            promote(notifications.transferring(id, name, TransferDirection.Download, bucket.title, transferred, transfer.size))
          }
        }
      }

      notifications.downloaded(id, name, target, transfer.contentType)

      return Result.success()
    } catch (e: CancellationException) {
      if (stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP) {
        files.delete(target)
      }

      throw e
    } catch (e: Exception) {
      val failure = e.toS3Failure()

      Log.w(LOG_TAG, "Download of ${transfer.path} failed", e)
      notifications.failed(id, name, TransferDirection.Download, failure)

      return Result.failure(TransferData.failure(failure))
    }
  }
}
