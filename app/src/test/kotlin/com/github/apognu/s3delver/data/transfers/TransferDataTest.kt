package com.github.apognu.s3delver.data.transfers

import com.github.apognu.s3delver.data.s3.S3Failure
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class TransferDataTest {
  @Test
  fun `failures survive serialization`() {
    val failures = listOf(
      S3Failure.ObjectNotFound,
      S3Failure.FileUnwritable,
      S3Failure.AlreadyExists("a.txt"),
      S3Failure.Other("boom"),
      S3Failure.Other(null),
    )

    failures.forEach { failure ->
      val encoded = Json.encodeToString<S3Failure>(failure)

      assertEquals(failure, Json.decodeFromString<S3Failure>(encoded))
    }
  }
}
