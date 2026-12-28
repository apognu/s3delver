package com.github.apognu.s3delver.data.images

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import javax.inject.Inject

class ObjectThumbnailFetcher(
  private val thumbnail: ObjectThumbnail,
  private val options: Options,
  private val originals: DiskCache?,
  private val store: ThumbnailStore,
) : Fetcher {
  override suspend fun fetch(): FetchResult {
    val snapshot = store.get(thumbnail, originals)

    return SourceFetchResult(
      source = ImageSource(snapshot.data, options.fileSystem, thumbnail.key, snapshot),
      mimeType = "image/webp",
      dataSource = DataSource.DISK,
    )
  }

  class Factory @Inject constructor(private val store: ThumbnailStore) : Fetcher.Factory<ObjectThumbnail> {
    override fun create(data: ObjectThumbnail, options: Options, imageLoader: ImageLoader): Fetcher =
      ObjectThumbnailFetcher(data, options, imageLoader.diskCache, store)
  }
}
