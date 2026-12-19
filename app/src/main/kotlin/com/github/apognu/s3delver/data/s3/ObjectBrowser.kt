package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.headObject
import aws.sdk.kotlin.services.s3.listObjectsV2
import aws.smithy.kotlin.runtime.time.epochMilliseconds
import com.github.apognu.s3delver.data.buckets.Bucket
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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

  suspend fun details(bucket: Bucket, path: String): S3Result<ObjectDetails> {
    val result = s3Call {
      val response = clients.client(bucket.connection).headObject {
        this.bucket = bucket.name
        key = bucket.rootPrefix + path
      }

      ObjectDetails(
        size = response.contentLength ?: 0,
        lastModified = response.lastModified?.epochMilliseconds,
        contentType = response.contentType,
        eTag = response.eTag?.removeSurrounding("\""),
        storageClass = response.storageClass?.value,
        cacheControl = response.cacheControl,
        contentEncoding = response.contentEncoding,
        contentDisposition = response.contentDisposition,
        contentLanguage = response.contentLanguage,
        versionId = response.versionId,
        serverSideEncryption = response.serverSideEncryption?.value,
        metadata = response.metadata.orEmpty().toSortedMap(),
      )
    }

    // HEAD responses have no body, so a missing object is indistinguishable from a missing bucket.
    return if (result is S3Result.Failure && result.failure == S3Failure.BucketNotFound) {
      S3Result.Failure(S3Failure.ObjectNotFound)
    } else {
      result
    }
  }

  fun search(bucket: Bucket, path: String, query: String): Flow<SearchPage> = flow {
    val client = clients.client(bucket.connection)
    val matcher = SearchMatcher(path, query)
    var token: String? = null
    var scanned = 0

    do {
      val response = client.listObjectsV2 {
        this.bucket = bucket.name
        prefix = (bucket.rootPrefix + path).ifEmpty { null }
        continuationToken = token
      }

      val objects = response.contents.orEmpty()

      val matches = objects.flatMap { obj ->
        val key = obj.key ?: return@flatMap emptyList()

        matcher.match(key.removePrefix(bucket.rootPrefix), obj.size ?: 0, obj.lastModified?.epochMilliseconds)
      }

      scanned += objects.size
      token = response.nextContinuationToken.takeIf { response.isTruncated == true }

      emit(SearchPage(matches = matches, scanned = scanned, done = token == null))
    } while (token != null)
  }
}
