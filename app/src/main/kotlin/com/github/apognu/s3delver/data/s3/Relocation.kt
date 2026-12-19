package com.github.apognu.s3delver.data.s3

enum class NameError { Required, Slash, Reserved }

object EntryName {
  fun validate(name: String): NameError? = when {
    name.isBlank() -> NameError.Required
    '/' in name -> NameError.Slash
    name == "." || name == ".." -> NameError.Reserved
    else -> null
  }
}

data class Relocation(val source: S3Entry, val target: String) {
  val noop: Boolean
    get() = source.path == target

  val intoItself: Boolean
    get() = source is S3Folder && target != source.path && target.startsWith(source.path)

  fun targetOf(path: String): String = target + path.removePrefix(source.path)

  companion object {
    fun rename(entry: S3Entry, name: String) = Relocation(entry, ObjectPath.parent(entry.path) + name + entry.suffix)

    fun move(entry: S3Entry, folder: String) = Relocation(entry, folder + entry.name + entry.suffix)

    private val S3Entry.suffix: String
      get() = if (this is S3Folder) "/" else ""
  }
}

const val MAX_COPY_SIZE = 5L * 1024 * 1024 * 1024

private const val MIN_COPY_PART_SIZE = 512L * 1024 * 1024
private const val MAX_PARTS = 10_000

fun copyParts(size: Long): List<LongRange> {
  val partSize = maxOf(MIN_COPY_PART_SIZE, (size + MAX_PARTS - 1) / MAX_PARTS)

  return (0 until size step partSize).map { start -> start..minOf(start + partSize, size) - 1 }
}
