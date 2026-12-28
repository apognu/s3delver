package com.github.apognu.s3delver.data.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import coil3.disk.DiskCache
import com.github.apognu.s3delver.data.s3.ObjectDownloader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

private const val THUMBNAIL_SIZE = 192
private const val QUALITY = 80
private const val MAX_CACHE_SIZE = 64L * 1024 * 1024
private const val PARALLEL_DOWNLOADS = 4

// S3 has no thumbnails, so they are made from the whole image, which is not worth keeping afterwards.
@Singleton
class ThumbnailStore @Inject constructor(
  @ApplicationContext private val context: Context,
  private val downloader: ObjectDownloader,
) {
  val cache: DiskCache by lazy {
    DiskCache.Builder()
      .directory(File(context.cacheDir, "thumbnails").toOkioPath())
      .maxSizeBytes(MAX_CACHE_SIZE)
      .build()
  }

  private val permits = Semaphore(PARALLEL_DOWNLOADS)

  // Files that are not really images would otherwise be downloaded again every time they scroll into view.
  private val undecodable: MutableSet<String> = ConcurrentHashMap.newKeySet()

  suspend fun get(thumbnail: ObjectThumbnail, originals: DiskCache?): DiskCache.Snapshot {
    cache.openSnapshot(thumbnail.key)?.let { return it }

    if (thumbnail.key in undecodable) {
      throw IOException("Not an image")
    }

    return permits.withPermit {
      cache.openSnapshot(thumbnail.key) ?: create(thumbnail, originals)
    }
  }

  private suspend fun create(thumbnail: ObjectThumbnail, originals: DiskCache?): DiskCache.Snapshot {
    val original = originals?.openSnapshot(thumbnail.image.key)

    if (original != null) {
      return original.use { store(thumbnail, it.data.toFile()) }
    }

    if (!thumbnail.download) {
      throw IOException("Waiting for an unmetered network")
    }

    val file = withContext(Dispatchers.IO) { File.createTempFile("thumbnail", null, context.cacheDir) }

    try {
      withContext(Dispatchers.IO) { file.outputStream() }.use { output ->
        downloader.download(thumbnail.bucket, thumbnail.file.path, output) {}
      }

      return store(thumbnail, file)
    } finally {
      file.delete()
    }
  }

  private suspend fun store(thumbnail: ObjectThumbnail, original: File): DiskCache.Snapshot = withContext(Dispatchers.IO) {
    val bitmap = try {
      decode(original)
    } catch (e: IOException) {
      undecodable += thumbnail.key
      throw e
    }

    val editor = cache.openEditor(thumbnail.key) ?: throw IOException("Thumbnail is being written")

    try {
      cache.fileSystem.write(editor.data) { bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, QUALITY, outputStream()) }
    } catch (e: Throwable) {
      editor.abort()
      throw e
    }

    editor.commitAndOpenSnapshot() ?: throw IOException("Thumbnail was not kept")
  }

  private fun decode(file: File): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
    val shortest = minOf(info.size.width, info.size.height)
    val scale = minOf(1f, THUMBNAIL_SIZE.toFloat() / shortest)
    val width = (info.size.width * scale).roundToInt().coerceAtLeast(1)
    val height = (info.size.height * scale).roundToInt().coerceAtLeast(1)
    val side = minOf(width, height)
    val left = (width - side) / 2
    val top = (height - side) / 2

    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    decoder.setTargetSize(width, height)
    decoder.crop = Rect(left, top, left + side, top + side)
  }
}
