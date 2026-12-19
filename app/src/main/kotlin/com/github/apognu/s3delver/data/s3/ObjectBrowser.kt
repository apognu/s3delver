package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.listObjectsV2
import aws.smithy.kotlin.runtime.time.epochMilliseconds
import com.github.apognu.s3delver.data.buckets.Bucket
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ObjectBrowser @Inject constructor(
  private val clients: S3ClientFactory,
) {
  suspend fun list(bucket: Bucket, path: String, continuationToken: String?): S3Result<ListingPage> = s3Call {
    val prefix = bucket.rootPrefix + path

    val response = clients.client(bucket.connection).listObjectsV2 {
      this.bucket = bucket.name
      this.prefix = prefix.ifEmpty { null }
      this.continuationToken = continuationToken
      delimiter = "/"
    }

    val folders = response.commonPrefixes.orEmpty()
      .mapNotNull { it.prefix }
      .map { S3Folder(it.removePrefix(bucket.rootPrefix)) }

    val files = response.contents.orEmpty()
      .filter { it.key != null && it.key != prefix }
      .map { obj ->
        S3File(
          path = obj.key!!.removePrefix(bucket.rootPrefix),
          size = obj.size ?: 0,
          lastModified = obj.lastModified?.epochMilliseconds,
        )
      }

    ListingPage(
      folders = folders,
      files = files,
      nextToken = response.nextContinuationToken.takeIf { response.isTruncated == true },
    )
  }
}
