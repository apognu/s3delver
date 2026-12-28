package com.github.apognu.s3delver.feature.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ViewerTest {
  @Test
  fun `recognizes files by extension or name`() {
    assertEquals(ViewerType.Image, viewerType("trip/IMG_1.JPG"))
    assertEquals(ViewerType.Pdf, viewerType("report.pdf"))
    assertEquals(ViewerType.Text, viewerType("src/main.rs"))
    assertEquals(ViewerType.Text, viewerType("Dockerfile"))
    assertEquals(ViewerType.Text, viewerType("LICENSE"))
    assertNull(viewerType("movie.mkv"))
    assertNull(viewerType("pdf"))
  }

  @Test
  fun `decodes common encodings`() {
    assertEquals("é", decodeText("é".toByteArray(), truncated = false))
    assertEquals("é", decodeText(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "é".toByteArray(), truncated = false))
    assertEquals("é", decodeText(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "é".toByteArray(Charsets.UTF_16LE), truncated = false))
    assertEquals("caf\u00e9", decodeText("café".toByteArray(Charsets.ISO_8859_1), truncated = false))
    assertEquals("", decodeText(ByteArray(0), truncated = false))
  }

  @Test
  fun `refuses binary content`() {
    assertNull(decodeText(byteArrayOf(0x7F, 0x45, 0x00, 0x01), truncated = false))
  }

  @Test
  fun `drops a character cut by truncation`() {
    val bytes = "ab€".toByteArray()

    assertEquals("ab€", decodeText(bytes, truncated = true))
    assertEquals("ab", decodeText(bytes.copyOf(bytes.size - 1), truncated = true))
    assertEquals("ab", decodeText(bytes.copyOf(bytes.size - 2), truncated = true))
  }

  @Test
  fun `splits lines`() {
    assertEquals(listOf("a", "    b", ""), textLines("a\r\n\tb\n"))
    assertEquals(listOf(2_000, 2_000, 1), textLines("x".repeat(4_001)).map { it.length })
  }
}
