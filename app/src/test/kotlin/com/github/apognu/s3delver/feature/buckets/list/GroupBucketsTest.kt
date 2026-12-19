package com.github.apognu.s3delver.feature.buckets.list

import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.S3Connection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupBucketsTest {
  private val connection = S3Connection("http://s3.dev.lan:7070", "us-east-1", "key", "secret", pathStyle = true)

  private fun bucket(id: Long, configId: Long, displayName: String = "", shared: Boolean = false) =
    Bucket(id, displayName, connection, "bucket-$id", "", configId = configId, shared = shared)

  @Test
  fun `standalone buckets come first in a single untitled group`() {
    val groups = groupBuckets(
      listOf(
        bucket(1, 1, "Photos"),
        bucket(2, 2, "Lake", shared = true),
        bucket(3, 3),
        bucket(4, 2, "Lake", shared = true),
      ),
    )

    assertEquals(listOf(null, "Lake"), groups.map { it.title })
    assertEquals(listOf(listOf(1L, 3L), listOf(2L, 4L)), groups.map { group -> group.buckets.map { it.id } })
  }

  @Test
  fun `untitled shared configurations are named after their host`() {
    val groups = groupBuckets(listOf(bucket(1, 1, shared = true), bucket(2, 1, shared = true)))

    assertEquals(listOf("s3.dev.lan:7070"), groups.map { it.title })
  }

  @Test
  fun `no buckets means no groups`() {
    assertTrue(groupBuckets(emptyList()).isEmpty())
  }
}
