package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.listObjectsV2
import com.github.apognu.s3delver.data.buckets.Bucket
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject
import javax.inject.Singleton

private const val PARALLEL_LOOKUPS = 8

@Singleton
class ObjectLookup @Inject constructor(
  private val clients: S3ClientFactory,
) {
  // Listing rather than HEAD, because a folder exists whenever any key starts with its prefix, and a file's own key always sorts first under that prefix.
  suspend fun exists(bucket: Bucket, path: String): Boolean {
    val key = bucket.rootPrefix + path

    val response = clients.client(bucket.connection).listObjectsV2 {
      this.bucket = bucket.name
      prefix = key
      maxKeys = 1
    }

    val first = response.contents?.firstOrNull()?.key ?: return false

    return path.endsWith("/") || first == key
  }

  suspend fun existing(bucket: Bucket, paths: Collection<String>): Set<String> = coroutineScope {
    val permits = Semaphore(PARALLEL_LOOKUPS)

    existingPaths(paths) { path -> permits.withPermit { exists(bucket, path) } }
  }
}

// Nothing can exist in a missing folder, which spares a request per file when a whole new folder is uploaded.
internal suspend fun existingPaths(paths: Collection<String>, exists: suspend (String) -> Boolean): Set<String> = coroutineScope {
  val folders = mutableMapOf("" to true)

  suspend fun folderExists(path: String): Boolean =
    folders[path] ?: (folderExists(ObjectPath.parent(path)) && exists(path)).also { folders[path] = it }

  paths.distinct()
    .filter { folderExists(ObjectPath.parent(it)) }
    .map { path -> async { path.takeIf { exists(it) } } }
    .awaitAll()
    .filterNotNullTo(HashSet())
}
