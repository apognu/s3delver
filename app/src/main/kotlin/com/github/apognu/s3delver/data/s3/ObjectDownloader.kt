package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.smithy.kotlin.runtime.content.toInputStream
import com.github.apognu.s3delver.data.buckets.Bucket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

private const val BUFFER_SIZE = 256 * 1024
private const val PROGRESS_STEP = 1024L * 1024

@Singleton
class ObjectDownloader @Inject constructor(
  private val clients: S3ClientFactory,
) {
  suspend fun download(
    bucket: Bucket,
    path: String,
    output: OutputStream,
    onProgress: suspend (Long) -> Unit,
  ): String? {
    val client = clients.client(bucket.connection)

    val request = GetObjectRequest {
      this.bucket = bucket.name
      key = bucket.rootPrefix + path
    }

    return client.getObject(request) { response ->
      response.body?.toInputStream()?.use { input ->
        val buffer = ByteArray(BUFFER_SIZE)
        var received = 0L
        var reported = 0L

        onProgress(0)

        while (true) {
          val read = withContext(Dispatchers.IO) {
            input.read(buffer).also { if (it > 0) output.write(buffer, 0, it) }
          }

          if (read < 0) {
            break
          }

          received += read

          if (received - reported >= PROGRESS_STEP) {
            reported = received
            onProgress(received)
          }
        }

        withContext(Dispatchers.IO) { output.flush() }
        onProgress(received)
      }

      response.contentType
    }
  }
}
