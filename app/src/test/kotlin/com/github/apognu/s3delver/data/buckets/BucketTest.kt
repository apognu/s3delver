package com.github.apognu.s3delver.data.buckets

import com.github.apognu.s3delver.data.s3.ListingInvalidations
import com.github.apognu.s3delver.data.s3.ObjectLookup
import com.github.apognu.s3delver.data.s3.ObjectOperations
import com.github.apognu.s3delver.data.s3.ObjectPresigner
import com.github.apognu.s3delver.data.s3.ObjectUploader
import com.github.apognu.s3delver.data.s3.PresignMethod
import com.github.apognu.s3delver.data.s3.Relocation
import com.github.apognu.s3delver.data.s3.S3ClientFactory
import com.github.apognu.s3delver.data.s3.S3Connection
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.S3Result
import com.github.apognu.s3delver.data.s3.s3Call
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.time.Duration.Companion.hours

class BucketTest {
  private val bucket = Bucket(
    displayName = "",
    connection = S3Connection("http://127.0.0.1:1", "us-east-1", "key", "secret", pathStyle = true),
    name = "photos",
    rootPrefix = "",
    readOnly = true,
  )

  private val file = S3File("a.txt", 1, null)
  private val clients = S3ClientFactory()
  private val invalidations = ListingInvalidations()
  private val operations = ObjectOperations(clients, ObjectLookup(clients), invalidations)
  private val refused = S3Result.Failure(S3Failure.ReadOnly)

  @Test
  fun `read-only buckets refuse every change`() = runTest {
    val uploader = ObjectUploader(clients, invalidations)

    assertEquals(refused, s3Call { operations.delete(bucket, listOf(file)).collect() })
    assertEquals(refused, s3Call { operations.relocate(bucket, listOf(Relocation.rename(file, "b.txt"))).collect() })
    assertEquals(refused, operations.createFolder(bucket, "folder/"))
    assertEquals(refused, s3Call { uploader.upload(bucket, "b.txt", "b".byteInputStream(), 1, null) {} })
    assertEquals(refused, ObjectPresigner(clients).presign(bucket, "b.txt", PresignMethod.Put, 1.hours))
  }

  @Test
  fun `read-only buckets do not refuse download links`() = runTest {
    assertNotEquals(refused, ObjectPresigner(clients).presign(bucket, "a.txt", PresignMethod.Get, 1.hours))
  }
}
