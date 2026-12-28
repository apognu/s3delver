package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.sdk.kotlin.services.s3.model.PutObjectRequest
import aws.sdk.kotlin.services.s3.presigners.presignGetObject
import aws.sdk.kotlin.services.s3.presigners.presignPutObject
import com.github.apognu.s3delver.data.buckets.Bucket
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

// SigV4 refuses presigned requests valid for longer than a week.
val MAX_EXPIRY = 7.days

enum class PresignMethod { Get, Put }

enum class ExpiryPreset(val duration: Duration) {
  QuarterHour(15.minutes),
  Hour(1.hours),
  Day(1.days),
  Week(7.days),
}

enum class ExpiryUnit(val duration: Duration) {
  Minutes(1.minutes),
  Hours(1.hours),
  Days(1.days),
}

fun customExpiry(amount: String, unit: ExpiryUnit): Duration? {
  val count = amount.trim().toIntOrNull()?.takeIf { it > 0 } ?: return null

  return (unit.duration * count).takeIf { it <= MAX_EXPIRY }
}

fun Duration.toExpiryParts(): Pair<Int, ExpiryUnit> {
  val unit = ExpiryUnit.entries.last { this.inWholeSeconds % it.duration.inWholeSeconds == 0L }

  return (this / unit.duration).toInt() to unit
}

@Singleton
class ObjectPresigner @Inject constructor(
  private val clients: S3ClientFactory,
) {
  suspend fun presign(bucket: Bucket, path: String, method: PresignMethod, expiry: Duration): S3Result<String> = s3Call {
    if (method == PresignMethod.Put) {
      bucket.requireWritable()
    }

    val client = clients.client(bucket.connection)
    val key = bucket.rootPrefix + path

    val request = when (method) {
      PresignMethod.Get -> client.presignGetObject(
        GetObjectRequest {
          this.bucket = bucket.name
          this.key = key
        },
        expiry,
      )

      PresignMethod.Put -> client.presignPutObject(
        PutObjectRequest {
          this.bucket = bucket.name
          this.key = key
        },
        expiry,
      )
    }

    request.url.toString()
  }
}
