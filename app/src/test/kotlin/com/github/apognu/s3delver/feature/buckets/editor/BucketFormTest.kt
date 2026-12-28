package com.github.apognu.s3delver.feature.buckets.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BucketFormTest {
  private val valid = BucketForm(
    endpoint = "s3.dev.lan:7070",
    accessKey = "key",
    secretKey = "secret",
    buckets = listOf("photos"),
  )

  @Test
  fun `valid form has no errors`() {
    assertTrue(valid.validate().isEmpty())
  }

  @Test
  fun `reports required and invalid fields`() {
    val errors = BucketForm(endpoint = "ftp://nope", region = " ", buckets = listOf("ok", "a/b")).validate()

    assertEquals(
      mapOf(
        FormField.Endpoint to FormError.InvalidEndpoint,
        FormField.Region to FormError.Required,
        FormField.AccessKey to FormError.Required,
        FormField.SecretKey to FormError.Required,
        FormField.Bucket to FormError.InvalidBucket,
      ),
      errors,
    )
  }

  @Test
  fun `requires at least one bucket`() {
    assertEquals(mapOf(FormField.Bucket to FormError.Required), valid.copy(buckets = emptyList()).validate())
  }

  @Test
  fun `connection validation ignores the bucket`() {
    assertTrue(valid.copy(buckets = emptyList()).validate(CONNECTION_FIELDS).isEmpty())
  }

  @Test
  fun `converts to a normalized bucket`() {
    val bucket = valid.copy(displayName = "  ", rootPrefix = "/archive", accessKey = " key ", readOnly = true).toBuckets().single()

    assertEquals("photos", bucket.title)
    assertEquals(null, bucket.label)
    assertEquals("https://s3.dev.lan:7070", bucket.connection.endpoint)
    assertEquals("key", bucket.connection.accessKey)
    assertEquals("archive/", bucket.rootPrefix)
    assertTrue(bucket.readOnly)
    assertEquals(listOf(bucket), listOf(bucket).toForm()?.toBuckets())
  }

  @Test
  fun `single bucket is titled by its display name`() {
    val bucket = valid.copy(displayName = "Photos").toBuckets().single()

    assertEquals("Photos", bucket.title)
    assertEquals("photos", bucket.label)
  }

  @Test
  fun `shared buckets are titled by their name`() {
    val buckets = valid.copy(displayName = "Archives", buckets = listOf("photos", "backups")).toBuckets()

    assertEquals(listOf("photos", "backups"), buckets.map { it.title })
    assertEquals(listOf(null, null), buckets.map { it.label })
    assertEquals(1, buckets.map { it.connection }.distinct().size)
    assertEquals(listOf("photos", "backups"), buckets.toForm()?.buckets)
  }

  @Test
  fun `splits names on commas and whitespace`() {
    assertEquals(listOf("a", "b", "c"), splitBucketNames(" a, b ,,c "))
    assertTrue(splitBucketNames(" , ").isEmpty())
  }
}
