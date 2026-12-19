package com.github.apognu.s3delver.data.transfers

import android.content.Context
import androidx.core.net.toUri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkerParameters
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.db.TransferDao
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.ObjectUploader
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import com.github.apognu.s3delver.data.s3.toS3Failure
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.cancellation.CancellationException

private val uploadPermits = Semaphore(2)

@HiltWorker
class UploadWorker @AssistedInject constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val dao: TransferDao,
  private val buckets: BucketRepository,
  private val uploader: ObjectUploader,
  private val files: LocalFiles,
  private val notifications: TransferNotifications,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val transfer = dao.get(id.toString()) ?: return Result.failure()
    val name = ObjectPath.name(transfer.path)
    val source = transfer.uri.toUri()

    try {
      promote(notifications.waiting(id, name))

      uploadPermits.withPermit {
        val bucket = buckets.get(transfer.bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

        setProgress(TransferData.progress(0))
        promote(notifications.uploading(id, name, bucket.title, 0, transfer.size))

        val input = try {
          files.open(source)
        } catch (_: Exception) {
          throw S3FailureException(S3Failure.FileUnreadable)
        }

        input.use {
          uploader.upload(bucket, transfer.path, it, transfer.size, transfer.contentType) { transferred ->
            setProgress(TransferData.progress(transferred))
            promote(notifications.uploading(id, name, bucket.title, transferred, transfer.size))
          }
        }
      }

      files.release(source)

      return Result.success()
    } catch (e: CancellationException) {
      if (stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP) {
        files.release(source)
      }

      throw e
    } catch (e: Exception) {
      val failure = e.toS3Failure()

      notifications.failed(id, name, failure)

      return Result.failure(TransferData.failure(failure))
    }
  }

  // Promotion is refused when the app is in the background on recent Android versions, which must not fail the upload itself.
  private suspend fun promote(info: ForegroundInfo) {
    try {
      setForeground(info)
    } catch (e: CancellationException) {
      throw e
    } catch (_: IllegalStateException) {
    }
  }
}
