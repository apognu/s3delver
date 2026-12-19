package com.github.apognu.s3delver.data.s3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelocationTest {
  @Test
  fun `validates entry names`() {
    assertNull(EntryName.validate("report.pdf"))
    assertEquals(NameError.Required, EntryName.validate("  "))
    assertEquals(NameError.Slash, EntryName.validate("a/b"))
    assertEquals(NameError.Reserved, EntryName.validate(".."))
  }

  @Test
  fun `renames files and folders in place`() {
    assertEquals("a/b/new.txt", Relocation.rename(S3File("a/b/old.txt", 1, null), "new.txt").target)
    assertEquals("a/new/", Relocation.rename(S3Folder("a/old/"), "new").target)
    assertEquals("new/", Relocation.rename(S3Folder("old/"), "new").target)
  }

  @Test
  fun `moves entries into a folder`() {
    assertEquals("dest/old.txt", Relocation.move(S3File("a/old.txt", 1, null), "dest/").target)
    assertEquals("old/", Relocation.move(S3Folder("a/old/"), "").target)
  }

  @Test
  fun `maps nested objects to their target`() {
    val relocation = Relocation.rename(S3Folder("a/old/"), "new")

    assertEquals("a/new/", relocation.targetOf("a/old/"))
    assertEquals("a/new/x/y.txt", relocation.targetOf("a/old/x/y.txt"))
  }

  @Test
  fun `detects noops and moves into itself`() {
    assertTrue(Relocation.move(S3File("a/f", 1, null), "a/").noop)
    assertTrue(Relocation.move(S3Folder("a/"), "a/b/").intoItself)
    assertFalse(Relocation.move(S3Folder("a/"), "ab/").intoItself)
    assertFalse(Relocation.move(S3Folder("a/b/"), "").intoItself)
  }

  @Test
  fun `splits large copies into contiguous parts`() {
    val size = 6L * 1024 * 1024 * 1024 + 17
    val parts = copyParts(size)

    assertEquals(0L, parts.first().first)
    assertEquals(size - 1, parts.last().last)
    assertTrue(parts.zipWithNext().all { (a, b) -> a.last + 1 == b.first })
    assertTrue(parts.size <= 10_000)
  }

  @Test
  fun `encodes copy sources`() {
    assertEquals("bucket/a%20b/c%2Bd/%C3%A9.txt", copySource("bucket", "a b/c+d/é.txt"))
  }
}
