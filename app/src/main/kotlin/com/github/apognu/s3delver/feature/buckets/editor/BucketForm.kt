package com.github.apognu.s3delver.feature.buckets.editor

import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.Endpoint
import com.github.apognu.s3delver.data.s3.Prefix
import com.github.apognu.s3delver.data.s3.S3Connection

const val DEFAULT_REGION = "us-east-1"

data class BucketForm(
  val displayName: String = "",
  val endpoint: String = "",
  val region: String = DEFAULT_REGION,
  val accessKey: String = "",
  val secretKey: String = "",
  val bucket: String = "",
  val pathStyle: Boolean = true,
  val rootPrefix: String = "",
)

enum class FormField {
  Endpoint,
  Region,
  AccessKey,
  SecretKey,
  Bucket,
}

enum class FormError {
  Required,
  InvalidEndpoint,
  InvalidBucket,
}

val CONNECTION_FIELDS = setOf(FormField.Endpoint, FormField.Region, FormField.AccessKey, FormField.SecretKey)
val ALL_FIELDS = FormField.entries.toSet()

fun BucketForm.validate(fields: Set<FormField> = ALL_FIELDS): Map<FormField, FormError> = buildMap {
  fun check(field: FormField, value: String, extra: (String) -> FormError? = { null }) {
    if (field !in fields) {
      return
    }

    val error = if (value.isBlank()) FormError.Required else extra(value.trim())

    error?.let { put(field, it) }
  }

  check(FormField.Endpoint, endpoint) { if (Endpoint.normalize(it) == null) FormError.InvalidEndpoint else null }
  check(FormField.Region, region)
  check(FormField.AccessKey, accessKey)
  check(FormField.SecretKey, secretKey)
  check(FormField.Bucket, bucket) { if (it.any { char -> char == '/' || char.isWhitespace() }) FormError.InvalidBucket else null }
}

fun BucketForm.toConnection(): S3Connection = S3Connection(
  endpoint = Endpoint.normalize(endpoint).orEmpty(),
  region = region.trim(),
  accessKey = accessKey.trim(),
  secretKey = secretKey.trim(),
  pathStyle = pathStyle,
)

fun BucketForm.toBucket(id: Long): Bucket = Bucket(
  id = id,
  displayName = displayName.trim(),
  connection = toConnection(),
  name = bucket.trim(),
  rootPrefix = Prefix.normalize(rootPrefix),
)

fun Bucket.toForm(): BucketForm = BucketForm(
  displayName = displayName,
  endpoint = connection.endpoint,
  region = connection.region,
  accessKey = connection.accessKey,
  secretKey = connection.secretKey,
  bucket = name,
  pathStyle = connection.pathStyle,
  rootPrefix = rootPrefix,
)
