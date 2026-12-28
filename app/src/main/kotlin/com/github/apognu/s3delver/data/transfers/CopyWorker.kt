package com.github.apognu.s3delver.data.transfers

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.db.TransferDao
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.s3.ObjectLookup
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.ObjectTransporter
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import com.github.apognu.s3delver.data.s3.toS3Failure
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

@HiltWorker
class CopyWorker @AssistedInject constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val dao: TransferDao,
  private val buckets: BucketRepository,
  private val lookup: ObjectLookup,
  private val transporter: ObjectTransporter,
  private val notifications: TransferNotifications,
  private val slots: TransferSlots,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val transfer = dao.get(id.toString()) ?: return Result.failure()
    val name = ObjectPath.name(transfer.path)

    try {
      promote(notifications.waiting(id, name, TransferDirection.Copy))

      slots.withSlot {
        val source = transfer.sourceBucketId?.let { buckets.get(it) } ?: throw S3FailureException(S3Failure.BucketNotFound)
        val bucket = buckets.get(transfer.bucketId) ?: throw S3FailureException(S3Failure.BucketNotFound)

        bucket.requireWritable()

        setProgress(TransferData.progress(0))
        promote(notifications.transferring(id, name, TransferDirection.Copy, bucket.title, 0, transfer.size))

        if (!transfer.overwrite && lookup.exists(bucket, transfer.path)) {
          throw S3FailureException(S3Failure.AlreadyExists(name))
        }

        transporter.copy(source, transfer.sourcePath.orEmpty(), bucket, transfer.path) { transferred ->
          setProgress(TransferData.progress(transferred))
          promote(notifications.transferring(id, name, TransferDirection.Copy, bucket.title, transferred, transfer.size))
        }
      }

      return Result.success()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      val failure = e.toS3Failure()

      Log.w(LOG_TAG, "Copy to ${transfer.path} failed", e)
      notifications.failed(id, name, TransferDirection.Copy, failure)

      return Result.failure(TransferData.failure(failure))
    }
  }
}
