package com.github.apognu.s3delver.feature.buckets.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BucketFormTest {
  private val valid = BucketForm(
    endpoint = "s3.dev.lan:7070",
    accessKey = "key",
    secretKey = "secret",
    bucket = "photos",
  )

  @Test
  fun `valid form has no errors`() {
    assertTrue(valid.validate().isEmpty())
  }

  @Test
  fun `reports required and invalid fields`() {
    val errors = BucketForm(endpoint = "ftp://nope", region = " ", bucket = "a/b").validate()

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
  fun `connection validation ignores the bucket`() {
    assertTrue(valid.copy(bucket = "").validate(CONNECTION_FIELDS).isEmpty())
  }

  @Test
  fun `converts to a normalized bucket`() {
    val bucket = valid.copy(displayName = "  ", rootPrefix = "/archive", accessKey = " key ").toBucket(id = 3)

    assertEquals(3, bucket.id)
    assertEquals("photos", bucket.title)
    assertEquals("https://s3.dev.lan:7070", bucket.connection.endpoint)
    assertEquals("key", bucket.connection.accessKey)
    assertEquals("archive/", bucket.rootPrefix)
    assertEquals(bucket, bucket.toForm().toBucket(id = 3))
  }
}
