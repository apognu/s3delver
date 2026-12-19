package com.github.apognu.s3delver.data.s3

import java.net.URI
import java.net.URISyntaxException

data class S3Connection(
  val endpoint: String,
  val region: String,
  val accessKey: String,
  val secretKey: String,
  val pathStyle: Boolean,
)

object Endpoint {
  fun normalize(input: String): String? {
    val trimmed = input.trim()

    if (trimmed.isEmpty()) {
      return null
    }

    val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"

    val uri = try {
      URI(withScheme)
    } catch (_: URISyntaxException) {
      return null
    }

    if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.host.isNullOrEmpty()) {
      return null
    }

    if (uri.rawQuery != null || uri.rawFragment != null || uri.rawUserInfo != null) {
      return null
    }

    val port = if (uri.port == -1) "" else ":${uri.port}"
    val path = uri.rawPath.orEmpty().trimEnd('/')

    return "${uri.scheme.lowercase()}://${uri.host.lowercase()}$port$path"
  }

  fun host(endpoint: String): String =
    runCatching { URI(endpoint).authority }.getOrNull() ?: endpoint
}

object Prefix {
  fun normalize(input: String): String {
    val trimmed = input.trim().trim('/')

    return if (trimmed.isEmpty()) "" else "$trimmed/"
  }
}
