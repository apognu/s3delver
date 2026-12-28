package com.github.apognu.s3delver.data.s3

import com.github.apognu.s3delver.data.buckets.Bucket

data class ObjectCopy(val source: S3File, val target: String)

data class ResolvedCopy(val source: S3File, val destination: Destination)

data class CopyPlan(
  val source: Bucket,
  val target: Bucket,
  val copies: List<ObjectCopy>,
  val folders: List<String>,
  val taken: Set<String>,
) {
  val conflicts: List<String>
    get() = copies.map { it.target }.filter { it in taken }

  // Servers can only copy between buckets that a single set of credentials gives access to.
  val serverSide: Boolean
    get() = source.connection == target.connection
}

// Copying an entry next to itself duplicates it under a new name.
suspend fun copyTarget(source: Bucket, entry: S3Entry, target: Bucket, folder: String, exists: suspend (String) -> Boolean): String {
  val path = Relocation.move(entry, folder).target

  // The same bucket can be configured twice, possibly with different root prefixes.
  if (source.connection.endpoint != target.connection.endpoint || source.name != target.name) {
    return path
  }

  val sourceKey = source.rootPrefix + entry.path
  val targetKey = target.rootPrefix + path

  return when {
    targetKey == sourceKey -> generateSequence(1) { it + 1 }.map { numberedPath(path, it) }.first { !exists(it) }
    entry is S3Folder && targetKey.startsWith(sourceKey) -> throw S3FailureException(S3Failure.MoveIntoItself)
    else -> path
  }
}
