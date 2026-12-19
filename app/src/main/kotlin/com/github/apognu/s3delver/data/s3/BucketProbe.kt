package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.listBuckets
import aws.sdk.kotlin.services.s3.listObjectsV2
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BucketProbe @Inject constructor(
  private val clients: S3ClientFactory,
) {
  // Listing returns an error document, unlike HeadBucket, which lets us tell bad credentials from missing permissions.
  suspend fun test(connection: S3Connection, bucket: String, prefix: String): S3Result<Unit> = s3Call<Unit> {
    clients.create(connection).use { client ->
      client.listObjectsV2 {
        this.bucket = bucket
        this.prefix = prefix.ifEmpty { null }
        maxKeys = 1
      }
    }
  }

  suspend fun listBuckets(connection: S3Connection): S3Result<List<String>> = s3Call {
    clients.create(connection).use { client ->
      client.listBuckets {}.buckets.orEmpty().mapNotNull { it.name }.sorted()
    }
  }
}
