package com.github.apognu.s3delver.data.transfers

import android.net.Uri
import com.github.apognu.s3delver.data.db.TransferDirection
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.data.s3.S3Failure
import java.util.UUID

enum class TransferStatus {
  Queued,
  Running,
  Succeeded,
  Failed,
  Cancelled;

  val active: Boolean
    get() = this == Queued || this == Running
}

data class Transfer(
  val id: UUID,
  val direction: TransferDirection,
  val bucketId: Long,
  val path: String,
  val uri: Uri,
  val contentType: String?,
  val status: TransferStatus,
  val transferred: Long = 0,
  val total: Long? = null,
  val failure: S3Failure? = null,
) {
  val name: String
    get() = ObjectPath.name(path)

  val fraction: Float?
    get() = total?.takeIf { it > 0 }?.let { (transferred.toFloat() / it).coerceIn(0f, 1f) }
}
