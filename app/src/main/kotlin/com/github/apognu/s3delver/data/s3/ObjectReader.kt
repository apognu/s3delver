package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.smithy.kotlin.runtime.content.toInputStream
import com.github.apognu.s3delver.data.buckets.Bucket
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ObjectReader @Inject constructor(
  private val clients: S3ClientFactory,
) {
  // Fewer bytes than requested are returned when the object ends before.
  suspend fun read(bucket: Bucket, path: String, offset: Long, count: Int, eTag: String? = null): ByteArray {
    val request = GetObjectRequest {
      this.bucket = bucket.name
      key = bucket.rootPrefix + path
      range = "bytes=$offset-${offset + count - 1}"
      ifMatch = eTag?.let { "\"$it\"" }
    }

    return clients.client(bucket.connection).getObject(request) { response ->
      // Servers ignoring ranges send the object from its beginning.
      if (offset > 0 && response.contentRange == null) {
        throw S3FailureException(S3Failure.RangeUnsupported)
      }

      response.body?.toInputStream()?.use { it.readChunk(count) } ?: ByteArray(0)
    }
  }
}
