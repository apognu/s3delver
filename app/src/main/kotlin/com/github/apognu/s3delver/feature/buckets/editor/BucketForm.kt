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
  val buckets: List<String> = emptyList(),
  val pathStyle: Boolean = true,
  val rootPrefix: String = "",
  val readOnly: Boolean = false,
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
  if (FormField.Bucket in fields) {
    when {
      buckets.isEmpty() -> put(FormField.Bucket, FormError.Required)
      buckets.any { !isValidBucketName(it) } -> put(FormField.Bucket, FormError.InvalidBucket)
    }
  }
}

fun isValidBucketName(name: String): Boolean = name.isNotEmpty() && name.none { it == '/' || it.isWhitespace() }

// S3 bucket names cannot contain commas or whitespace, so either safely separates several names typed or pasted at once.
val BUCKET_NAME_SEPARATORS = charArrayOf(',', ' ', '\n', '\t')

fun splitBucketNames(input: String): List<String> = input.split(*BUCKET_NAME_SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }

fun BucketForm.toConnection(): S3Connection = S3Connection(
  endpoint = Endpoint.normalize(endpoint).orEmpty(),
  region = region.trim(),
  accessKey = accessKey.trim(),
  secretKey = secretKey.trim(),
  pathStyle = pathStyle,
)

fun BucketForm.toBuckets(): List<Bucket> {
  val connection = toConnection()
  val prefix = Prefix.normalize(rootPrefix)

  return buckets.map { name ->
    Bucket(
      displayName = displayName.trim(),
      connection = connection,
      name = name,
      rootPrefix = prefix,
      shared = buckets.size > 1,
      readOnly = readOnly,
    )
  }
}

fun List<Bucket>.toForm(): BucketForm? = firstOrNull()?.let { bucket ->
  BucketForm(
    displayName = bucket.displayName,
    endpoint = bucket.connection.endpoint,
    region = bucket.connection.region,
    accessKey = bucket.connection.accessKey,
    secretKey = bucket.connection.secretKey,
    buckets = map { it.name },
    pathStyle = bucket.connection.pathStyle,
    rootPrefix = bucket.rootPrefix,
    readOnly = bucket.readOnly,
  )
}
