package com.github.apognu.s3delver.data.images

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.github.apognu.s3delver.data.s3.ObjectDownloader
import com.github.apognu.s3delver.data.transfers.contentTypeOf
import okio.Buffer
import okio.buffer
import java.io.OutputStream
import javax.inject.Inject

class ObjectImageFetcher(
  private val image: ObjectImage,
  private val options: Options,
  private val cache: DiskCache?,
  private val downloader: ObjectDownloader,
) : Fetcher {
  override suspend fun fetch(): FetchResult {
    cache?.openSnapshot(image.key)?.let { return result(it, DataSource.DISK) }

    val editor = cache?.openEditor(image.key) ?: return uncached()

    try {
      cache.fileSystem.sink(editor.data).buffer().outputStream().use { download(it) }
    } catch (e: Throwable) {
      editor.abort()
      throw e
    }

    return editor.commitAndOpenSnapshot()?.let { result(it, DataSource.NETWORK) } ?: uncached()
  }

  private fun result(snapshot: DiskCache.Snapshot, source: DataSource) = SourceFetchResult(
    source = ImageSource(snapshot.data, options.fileSystem, image.key, snapshot),
    mimeType = contentTypeOf(image.file.path),
    dataSource = source,
  )

  // The cache only accepts one writer for an image, which may be another request still in progress.
  private suspend fun uncached(): FetchResult {
    val buffer = Buffer()

    download(buffer.outputStream())

    return SourceFetchResult(
      source = ImageSource(buffer, options.fileSystem),
      mimeType = contentTypeOf(image.file.path),
      dataSource = DataSource.NETWORK,
    )
  }

  private suspend fun download(output: OutputStream) {
    downloader.download(image.bucket, image.file.path, output) {}
  }

  class Factory @Inject constructor(private val downloader: ObjectDownloader) : Fetcher.Factory<ObjectImage> {
    override fun create(data: ObjectImage, options: Options, imageLoader: ImageLoader): Fetcher =
      ObjectImageFetcher(data, options, imageLoader.diskCache, downloader)
  }
}
