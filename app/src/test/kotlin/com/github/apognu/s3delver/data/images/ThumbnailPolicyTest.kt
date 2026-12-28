package com.github.apognu.s3delver.data.images

import com.github.apognu.s3delver.data.prefs.Settings
import com.github.apognu.s3delver.data.prefs.ThumbnailMode
import com.github.apognu.s3delver.data.s3.S3File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailPolicyTest {
  private val image = S3File("a.jpg", 10_000_000, null)

  @Test
  fun `accepts images up to the chosen size`() {
    val policy = Settings(thumbnailMaxSize = 10).thumbnailPolicy(unmetered = true)

    assertTrue(policy.accepts(image))
    assertFalse(policy.accepts(image.copy(size = 10_000_001)))
    assertFalse(policy.accepts(image.copy(size = 0)))
    assertFalse(policy.accepts(image.copy(path = "a.pdf")))
  }

  @Test
  fun `only downloads on the allowed networks`() {
    assertTrue(Settings(thumbnails = ThumbnailMode.WifiOnly).thumbnailPolicy(unmetered = true).download)
    assertFalse(Settings(thumbnails = ThumbnailMode.WifiOnly).thumbnailPolicy(unmetered = false).download)
    assertTrue(Settings(thumbnails = ThumbnailMode.Always).thumbnailPolicy(unmetered = false).download)
  }

  @Test
  fun `never shows any when disabled`() {
    assertFalse(Settings(thumbnails = ThumbnailMode.Never).thumbnailPolicy(unmetered = true).accepts(image))
  }
}
