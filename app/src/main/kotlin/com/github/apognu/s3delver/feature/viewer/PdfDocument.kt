package com.github.apognu.s3delver.feature.viewer

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3FailureException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

private const val MAX_PIXELS = 12_000_000f

class PdfDocument private constructor(
  private val file: File,
  private val renderer: PdfRenderer,
  // Height of each page for a width of 1.
  val ratios: List<Float>,
) {
  // The platform renderer only supports a single open page at a time.
  private val mutex = Mutex()
  private var closed = false

  suspend fun render(index: Int, width: Int): Bitmap? = withContext(Dispatchers.IO) {
    mutex.withLock {
      if (closed) {
        return@withLock null
      }

      val ratio = ratios[index]
      val scale = minOf(1f, sqrt(MAX_PIXELS / (width.toFloat() * width * ratio)))
      val bitmap = createBitmap((width * scale).toInt().coerceAtLeast(1), (width * ratio * scale).toInt().coerceAtLeast(1))

      bitmap.eraseColor(Color.WHITE)

      renderer.openPage(index).use { it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }

      bitmap
    }
  }

  // Closing while a page is being rendered crashes, and outlives the screen that asked for it.
  fun close() {
    CoroutineScope(Dispatchers.IO).launch {
      mutex.withLock {
        closed = true
        renderer.close()
        file.delete()
      }
    }
  }

  companion object {
    suspend fun open(file: File): PdfDocument = withContext(Dispatchers.IO) {
      val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)

      val renderer = try {
        PdfRenderer(descriptor)
      } catch (e: Exception) {
        descriptor.close()

        throw when (e) {
          is SecurityException -> S3FailureException(S3Failure.PasswordProtected)
          is IOException -> S3FailureException(S3Failure.NotViewable)
          else -> e
        }
      }

      val ratios = List(renderer.pageCount) { index ->
        renderer.openPage(index).use { it.height.toFloat() / it.width.coerceAtLeast(1) }
      }

      PdfDocument(file, renderer, ratios)
    }
  }
}
