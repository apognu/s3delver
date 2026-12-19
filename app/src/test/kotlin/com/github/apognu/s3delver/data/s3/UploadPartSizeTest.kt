package com.github.apognu.s3delver.data.s3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MIB = 1024 * 1024

class UploadPartSizeTest {
  @Test
  fun unknownSizeUsesLargerParts() {
    assertEquals(16 * MIB, uploadPartSize(null))
  }

  @Test
  fun smallFilesUseMinimumPartSize() {
    assertEquals(8 * MIB, uploadPartSize(0))
    assertEquals(8 * MIB, uploadPartSize(50L * MIB))
  }

  @Test
  fun hugeFilesStayUnderPartLimit() {
    val size = 200L * 1024 * MIB
    val part = uploadPartSize(size)

    assertEquals(0, part % MIB)
    assertTrue((size + part - 1) / part <= 10_000)
  }
}
