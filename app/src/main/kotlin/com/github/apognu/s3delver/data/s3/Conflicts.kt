package com.github.apognu.s3delver.data.s3

enum class ConflictChoice { Replace, KeepBoth, Skip }

data class Destination(val path: String, val overwrite: Boolean = false)

// Files of a single batch never replace each other, whatever was chosen for the ones already in the bucket.
suspend fun resolveDestinations(
  paths: List<String>,
  taken: Set<String>,
  choices: Map<String, ConflictChoice>,
  exists: suspend (String) -> Boolean,
): List<Destination?> {
  val requested = paths.toSet()
  val claimed = mutableSetOf<String>()

  suspend fun numbered(path: String): Destination {
    val free = generateSequence(1) { it + 1 }
      .map { numberedPath(path, it) }
      .first { it !in requested && it !in claimed && it !in taken && !exists(it) }

    return Destination(free)
  }

  return paths.map { path ->
    val destination = when {
      path in claimed -> numbered(path)
      path !in taken -> Destination(path)

      else -> when (choices[path]) {
        ConflictChoice.Replace -> Destination(path, overwrite = true)
        ConflictChoice.KeepBoth -> numbered(path)
        ConflictChoice.Skip, null -> null
      }
    }

    destination?.also { claimed += it.path }
  }
}

fun numberedPath(path: String, number: Int): String {
  val parent = ObjectPath.parent(path)
  val name = ObjectPath.name(path)

  if (path.endsWith("/")) {
    return "$parent$name ($number)/"
  }

  val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length

  return "$parent${name.take(dot)} ($number)${name.drop(dot)}"
}
