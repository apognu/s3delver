package com.github.apognu.s3delver.data.transfers

import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.workDataOf
import com.github.apognu.s3delver.data.s3.S3Failure
import kotlinx.coroutines.sync.Semaphore
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

const val TRANSFER_TAG = "transfer"
internal const val LOG_TAG = "Transfers"

internal val transferPermits = Semaphore(2)

object TransferData {
  const val TRANSFERRED = "transferred"
  const val FAILURE = "failure"

  fun progress(transferred: Long): Data = workDataOf(TRANSFERRED to transferred)

  fun failure(failure: S3Failure): Data = workDataOf(FAILURE to Json.encodeToString(failure))

  fun failure(data: Data): S3Failure? = data.getString(FAILURE)?.let { Json.decodeFromString<S3Failure>(it) }
}

// Promotion is refused when the app is in the background on recent Android versions, which must not fail the transfer itself.
internal suspend fun CoroutineWorker.promote(info: ForegroundInfo) {
  try {
    setForeground(info)
  } catch (e: CancellationException) {
    throw e
  } catch (_: IllegalStateException) {
  }
}
