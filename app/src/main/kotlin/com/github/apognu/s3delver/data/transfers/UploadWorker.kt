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
import com.github.apognu.s3delver.data.s3.ObjectLookup
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.ObjectUploader
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import com.github.apognu.s3delver.data.s3.toS3Failure
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

@HiltWorker
class UploadWorker @AssistedInject constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val dao: TransferDao,
  private val buckets: BucketRepository,
  private val lookup: ObjectLookup,
  private val uploader: ObjectUploader,
  private val files: LocalFiles,
  private val notifications: TransferNotifications,
  private val slots: TransferSlots,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val transfer = dao.get(id.toString()) ?: return Result.failure()
    val name = ObjectPath.name(transfer.path)
    val source = transfer.uri.toUri()

    try {
      promote(notifications.waiting(id, name, TransferDirection.Upload))

      slots.withSlot {
        val bucket = buckets.get(transfer.bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

        bucket.requireWritable()

        setProgress(TransferData.progress(0))
        promote(notifications.transferring(id, name, TransferDirection.Upload, bucket.title, 0, transfer.size))

        if (!transfer.overwrite && lookup.exists(bucket, transfer.path)) {
          throw S3FailureException(S3Failure.AlreadyExists(name))
        }

        val input = try {
          files.open(source)
        } catch (_: Exception) {
          throw S3FailureException(S3Failure.FileUnreadable)
        }

        input.use {
          uploader.upload(bucket, transfer.path, it, transfer.size, transfer.contentType) { transferred ->
            setProgress(TransferData.progress(transferred))
            promote(notifications.transferring(id, name, TransferDirection.Upload, bucket.title, transferred, transfer.size))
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

      Log.w(LOG_TAG, "Upload of ${transfer.path} failed", e)
      notifications.failed(id, name, TransferDirection.Upload, failure)

      return Result.failure(TransferData.failure(failure))
    }
  }
}
