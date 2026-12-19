package com.github.apognu.s3delver.data.s3

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchMatcherTest {
  @Test
  fun `matches file names case-insensitively`() {
    val matcher = SearchMatcher("data/", "REPORT")

    assertEquals(
      listOf(S3File("data/2026/report.csv", 12, 34)),
      matcher.match("data/2026/report.csv", 12, 34),
    )
  }

  @Test
  fun `matches intermediate folders only once`() {
    val matcher = SearchMatcher("", "logs")

    assertEquals(listOf(S3Folder("app/logs/")), matcher.match("app/logs/a.txt", 1, null))
    assertEquals(emptyList<S3Entry>(), matcher.match("app/logs/b.txt", 1, null))
  }

  @Test
  fun `ignores the base folder and folders above it`() {
    val matcher = SearchMatcher("logs/", "logs")

    assertEquals(emptyList<S3Entry>(), matcher.match("logs/", 0, null))
    assertEquals(emptyList<S3Entry>(), matcher.match("logs/a.txt", 1, null))
    assertEquals(listOf(S3Folder("logs/old-logs/")), matcher.match("logs/old-logs/", 0, null))
  }

  @Test
  fun `parent of paths`() {
    assertEquals("", ObjectPath.parent("a.txt"))
    assertEquals("a/b/", ObjectPath.parent("a/b/c.txt"))
    assertEquals("a/", ObjectPath.parent("a/b/"))
  }
}
