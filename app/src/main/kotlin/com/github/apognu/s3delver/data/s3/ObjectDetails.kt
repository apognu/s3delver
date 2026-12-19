package com.github.apognu.s3delver.data.s3

data class ObjectDetails(
  val size: Long,
  val lastModified: Long?,
  val contentType: String?,
  val eTag: String?,
  val storageClass: String?,
  val cacheControl: String?,
  val contentEncoding: String?,
  val contentDisposition: String?,
  val contentLanguage: String?,
  val versionId: String?,
  val serverSideEncryption: String?,
  val metadata: Map<String, String>,
)
