package com.github.apognu.s3delver.data.s3

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ConflictsTest {
  private suspend fun resolve(
    paths: List<String>,
    taken: Set<String> = emptySet(),
    choices: Map<String, ConflictChoice> = emptyMap(),
    existing: Set<String> = emptySet(),
  ) = resolveDestinations(paths, taken, choices) { it in existing }

  @Test
  fun `numbers names before their extension`() {
    assertEquals("a/photo (1).jpg", numberedPath("a/photo.jpg", 1))
    assertEquals("backup.tar (2).gz", numberedPath("backup.tar.gz", 2))
    assertEquals("a/Makefile (1)", numberedPath("a/Makefile", 1))
    assertEquals(".env (1)", numberedPath(".env", 1))
    assertEquals("a/v1.2 (1)/", numberedPath("a/v1.2/", 1))
  }

  @Test
  fun `keeps free paths untouched`() = runTest {
    assertEquals(listOf(Destination("a.txt"), Destination("b.txt")), resolve(listOf("a.txt", "b.txt")))
  }

  @Test
  fun `applies the choice made for each conflict`() = runTest {
    val choices = mapOf("a" to ConflictChoice.Replace, "b" to ConflictChoice.KeepBoth, "c" to ConflictChoice.Skip)

    assertEquals(
      listOf(Destination("a", overwrite = true), Destination("b (1)"), null, null),
      resolve(listOf("a", "b", "c", "d"), taken = setOf("a", "b", "c", "d"), choices = choices),
    )
  }

  @Test
  fun `looks for a number that is free everywhere`() = runTest {
    assertEquals(
      listOf(Destination("a (4)"), Destination("a (2)")),
      resolve(
        paths = listOf("a", "a (2)"),
        taken = setOf("a", "a (1)"),
        choices = mapOf("a" to ConflictChoice.KeepBoth),
        existing = setOf("a (3)"),
      ),
    )
  }

  @Test
  fun `never loses files sharing a name within a batch`() = runTest {
    assertEquals(listOf(Destination("a"), Destination("a (1)"), Destination("a (2)")), resolve(listOf("a", "a", "a")))

    assertEquals(
      listOf(Destination("a", overwrite = true), Destination("a (1)")),
      resolve(listOf("a", "a"), taken = setOf("a"), choices = mapOf("a" to ConflictChoice.Replace)),
    )
  }

  @Test
  fun `does not look into missing folders`() = runTest {
    val asked = mutableListOf<String>()

    val existing = existingPaths(listOf("new/a", "new/sub/b", "old/c", "old/d", "e")) { path ->
      asked += path
      path in setOf("old/", "old/c", "e")
    }

    assertEquals(setOf("old/c", "e"), existing)
    assertEquals(setOf("new/", "old/", "old/c", "old/d", "e"), asked.toSet())
    assertEquals(asked.size, asked.toSet().size)
  }
}
