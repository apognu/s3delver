package com.github.apognu.s3delver.data.buckets

import com.github.apognu.s3delver.data.s3.S3Connection
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException

data class Bucket(
  val id: Long = 0,
  val displayName: String,
  val connection: S3Connection,
  val name: String,
  val rootPrefix: String,
  val configId: Long = 0,
  val shared: Boolean = false,
  val readOnly: Boolean = false,
) {
  // A display name set on a shared configuration titles the section listing its buckets, so it cannot stand for any single one.
  val title: String
    get() = if (shared) name else displayName.ifBlank { name }

  val label: String?
    get() = name.takeIf { !shared && displayName.isNotBlank() }

  fun requireWritable() {
    if (readOnly) {
      throw S3FailureException(S3Failure.ReadOnly)
    }
  }
}
