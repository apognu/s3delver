package com.github.apognu.s3delver.data.s3

sealed interface S3Entry {
  val path: String

  val name: String
    get() = ObjectPath.name(path)
}

data class S3Folder(override val path: String) : S3Entry

data class S3File(
  override val path: String,
  val size: Long,
  val lastModified: Long?,
) : S3Entry

data class ListingPage(
  val folders: List<S3Folder>,
  val files: List<S3File>,
  val nextToken: String?,
)

object ObjectPath {
  fun name(path: String): String = path.removeSuffix("/").substringAfterLast('/')

  fun extension(path: String): String = name(path).substringAfterLast('.', "").lowercase()

  fun parent(path: String): String = path.removeSuffix("/").substringBeforeLast('/', "").let {
    if (it.isEmpty()) "" else "$it/"
  }

  fun ancestors(path: String): List<String> =
    listOf("") + path.indices.filter { path[it] == '/' }.map { path.substring(0, it + 1) }

  fun hidden(path: String, base: String = ""): Boolean =
    path.removePrefix(base).split('/').any { it.startsWith('.') }
}

enum class SortField { Name, Size, Modified }

data class SortOrder(
  val field: SortField = SortField.Name,
  val descending: Boolean = false,
)

fun sortEntries(folders: List<S3Folder>, files: List<S3File>, order: SortOrder): List<S3Entry> {
  fun <T : S3Entry> byName() = Comparator<T> { a, b -> String.CASE_INSENSITIVE_ORDER.compare(a.name, b.name) }

  val folderComparator = byName<S3Folder>().let {
    if (order.field == SortField.Name && order.descending) it.reversed() else it
  }

  val fileComparator = when (order.field) {
    SortField.Name -> byName()
    SortField.Size -> compareBy<S3File> { it.size }.then(byName())
    SortField.Modified -> compareBy<S3File> { it.lastModified ?: 0 }.then(byName())
  }

  return folders.sortedWith(folderComparator) +
    files.sortedWith(if (order.descending) fileComparator.reversed() else fileComparator)
}
