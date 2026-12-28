package com.github.apognu.s3delver.data.s3

import com.github.apognu.s3delver.data.buckets.Bucket
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopiesTest {
  private val connection = S3Connection("https://s3.example.com", "us-east-1", "key", "secret", pathStyle = true)
  private val photos = Bucket(id = 1, displayName = "", connection = connection, name = "photos", rootPrefix = "")
  private val archive = photos.copy(id = 2, name = "archive")

  private val file = S3File("trip/a.txt", 1, null)
  private val folder = S3Folder("trip/")

  private suspend fun target(entry: S3Entry, target: Bucket, path: String, vararg existing: String) =
    copyTarget(photos, entry, target, path) { it in existing }

  @Test
  fun `keeps names in another folder or bucket`() = runTest {
    assertEquals("a.txt", target(file, photos, ""))
    assertEquals("trip/a.txt", target(file, archive, "trip/"))
    assertEquals("trip/trip/", target(folder, archive, "trip/"))
  }

  @Test
  fun `copying in place duplicates under a free name`() = runTest {
    assertEquals("trip/a (1).txt", target(file, photos, "trip/"))
    assertEquals("trip (2)/", target(folder, photos, "", "trip (1)/"))
  }

  @Test
  fun `recognizes the same place behind another root prefix`() = runTest {
    val nested = photos.copy(id = 3, rootPrefix = "trip/")

    assertEquals("a (1).txt", target(file, nested, ""))
    assertEquals(S3Result.Failure(S3Failure.MoveIntoItself), s3Call { target(folder, nested, "") })
  }

  @Test
  fun `refuses copying a folder into itself`() = runTest {
    assertEquals(S3Result.Failure(S3Failure.MoveIntoItself), s3Call { target(folder, photos, "trip/day/") })
  }

  @Test
  fun `only identical connections copy on the server`() {
    val plan = CopyPlan(photos, archive, emptyList(), emptyList(), emptySet())

    assertTrue(plan.serverSide)
    assertFalse(plan.copy(target = archive.copy(connection = connection.copy(accessKey = "other"))).serverSide)
  }
}
