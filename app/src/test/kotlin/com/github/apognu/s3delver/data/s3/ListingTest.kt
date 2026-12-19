package com.github.apognu.s3delver.data.s3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingTest {
  @Test
  fun `names strip the parent path and trailing slash`() {
    assertEquals("photos", ObjectPath.name("media/photos/"))
    assertEquals("cat.jpg", ObjectPath.name("media/photos/cat.jpg"))
    assertEquals("top", ObjectPath.name("top"))
  }

  @Test
  fun `extensions are lowercased and empty when missing`() {
    assertEquals("jpg", ObjectPath.extension("a/Cat.JPG"))
    assertEquals("gz", ObjectPath.extension("archive.tar.gz"))
    assertEquals("", ObjectPath.extension("Makefile"))
  }

  @Test
  fun `hidden paths have a dotted segment below the base`() {
    assertTrue(ObjectPath.hidden(".env"))
    assertTrue(ObjectPath.hidden("a/.git/"))
    assertTrue(ObjectPath.hidden("a/.git/config", base = "a/"))
    assertFalse(ObjectPath.hidden(".git/config", base = ".git/"))
    assertFalse(ObjectPath.hidden("a/file.txt"))
  }

  @Test
  fun `ancestors start at the root and end at the path`() {
    assertEquals(listOf(""), ObjectPath.ancestors(""))
    assertEquals(listOf("", "a/", "a/b/"), ObjectPath.ancestors("a/b/"))
    assertEquals(listOf("", "a/", "a//"), ObjectPath.ancestors("a//"))
  }

  private val folders = listOf(S3Folder("b/"), S3Folder("A/"))

  private val files = listOf(
    S3File("c.txt", size = 30, lastModified = 1),
    S3File("a.txt", size = 10, lastModified = 3),
    S3File("B.txt", size = 20, lastModified = 2),
  )

  private fun names(order: SortOrder) = sortEntries(folders, files, order).map { it.name }

  @Test
  fun `folders come first and names ignore case`() {
    assertEquals(listOf("A", "b", "a.txt", "B.txt", "c.txt"), names(SortOrder()))
    assertEquals(listOf("b", "A", "c.txt", "B.txt", "a.txt"), names(SortOrder(descending = true)))
  }

  @Test
  fun `size and date sorting only reorder files`() {
    assertEquals(listOf("A", "b", "a.txt", "B.txt", "c.txt"), names(SortOrder(SortField.Size)))
    assertEquals(listOf("A", "b", "a.txt", "B.txt", "c.txt"), names(SortOrder(SortField.Modified, descending = true)))
    assertEquals(listOf("A", "b", "c.txt", "B.txt", "a.txt"), names(SortOrder(SortField.Modified)))
  }
}
