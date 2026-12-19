package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.runtime.auth.credentials.StaticCredentialsProvider
import aws.sdk.kotlin.services.s3.S3Client
import aws.smithy.kotlin.runtime.client.config.RequestHttpChecksumConfig
import aws.smithy.kotlin.runtime.client.config.ResponseHttpChecksumConfig
import aws.smithy.kotlin.runtime.http.engine.okhttp.OkHttpEngine
import aws.smithy.kotlin.runtime.net.url.Url
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@Singleton
class S3ClientFactory @Inject constructor() {
  private val engine by lazy {
    OkHttpEngine {
      connectTimeout = 10.seconds
      socketReadTimeout = 30.seconds
    }
  }

  private val clients = mutableMapOf<S3Connection, S3Client>()

  @Synchronized
  fun client(connection: S3Connection): S3Client = clients.getOrPut(connection) { create(connection) }

  fun create(connection: S3Connection): S3Client = S3Client {
    region = connection.region
    endpointUrl = Url.parse(connection.endpoint)
    forcePathStyle = connection.pathStyle
    httpClient = engine

    credentialsProvider = StaticCredentialsProvider {
      accessKeyId = connection.accessKey
      secretAccessKey = connection.secretKey
    }

    // Many S3-compatible servers reject the flexible checksums the SDK sends by default.
    requestChecksumCalculation = RequestHttpChecksumConfig.WHEN_REQUIRED
    responseChecksumValidation = ResponseHttpChecksumConfig.WHEN_REQUIRED
  }
}
