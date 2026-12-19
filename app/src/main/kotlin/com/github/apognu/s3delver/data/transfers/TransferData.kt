package com.github.apognu.s3delver.data.transfers

import androidx.work.Data
import androidx.work.workDataOf
import com.github.apognu.s3delver.data.s3.S3Failure
import kotlinx.serialization.json.Json

const val TRANSFER_TAG = "transfer"

object TransferData {
  const val TRANSFERRED = "transferred"
  const val FAILURE = "failure"

  fun progress(transferred: Long): Data = workDataOf(TRANSFERRED to transferred)

  fun failure(failure: S3Failure): Data = workDataOf(FAILURE to Json.encodeToString(failure))

  fun failure(data: Data): S3Failure? = data.getString(FAILURE)?.let { Json.decodeFromString<S3Failure>(it) }
}
