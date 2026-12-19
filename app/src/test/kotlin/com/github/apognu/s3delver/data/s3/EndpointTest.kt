package com.github.apognu.s3delver.data.s3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EndpointTest {
  @Test
  fun `adds https when scheme is missing`() {
    assertEquals("https://s3.example.com", Endpoint.normalize("s3.example.com"))
  }

  @Test
  fun `keeps http, port and path, drops trailing slashes`() {
    assertEquals("http://s3.dev.lan:7070/gateway", Endpoint.normalize("  HTTP://S3.dev.lan:7070/gateway// "))
  }

  @Test
  fun `rejects invalid endpoints`() {
    listOf("", "   ", "ftp://s3.example.com", "https://", "https://s3.example.com?x=1", "https://user:pass@s3.example.com", "not a url")
      .forEach { assertNull(it, Endpoint.normalize(it)) }
  }

  @Test
  fun `extracts host and port`() {
    assertEquals("s3.dev.lan:7070", Endpoint.host("http://s3.dev.lan:7070"))
  }

  @Test
  fun `normalizes prefixes`() {
    assertEquals("", Prefix.normalize("  / "))
    assertEquals("a/b/", Prefix.normalize("/a/b"))
    assertEquals("a/", Prefix.normalize("a/"))
  }
}
