package com.github.apognu.s3delver.data.buckets

import com.github.apognu.s3delver.data.s3.S3Connection

data class Bucket(
  val id: Long = 0,
  val displayName: String,
  val connection: S3Connection,
  val name: String,
  val rootPrefix: String,
) {
  val title: String
    get() = displayName.ifBlank { name }
}
