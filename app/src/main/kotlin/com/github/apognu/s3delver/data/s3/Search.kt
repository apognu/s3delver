package com.github.apognu.s3delver.data.s3

data class SearchPage(
  val matches: List<S3Entry>,
  val scanned: Int,
  val done: Boolean,
)

class SearchMatcher(private val base: String, query: String) {
  private val needle = query.trim()
  private val seenFolders = HashSet<String>()

  fun match(path: String, size: Long, lastModified: Long?): List<S3Entry> {
    if (!path.startsWith(base)) {
      return emptyList()
    }

    val segments = path.substring(base.length).split('/')
    val matches = mutableListOf<S3Entry>()
    var end = base.length

    segments.dropLast(1).forEach { segment ->
      end += segment.length + 1

      if (segment.contains(needle, ignoreCase = true)) {
        val folder = path.substring(0, end)

        if (seenFolders.add(folder)) {
          matches += S3Folder(folder)
        }
      }
    }

    val name = segments.last()

    if (name.isNotEmpty() && name.contains(needle, ignoreCase = true)) {
      matches += S3File(path, size, lastModified)
    }

    return matches
  }
}
