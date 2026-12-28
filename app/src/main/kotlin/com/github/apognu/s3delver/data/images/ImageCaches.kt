package com.github.apognu.s3delver.data.images

import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageCaches @Inject constructor(
  private val loader: ImageLoader,
  private val thumbnails: ThumbnailStore,
) {
  private val disks
    get() = listOfNotNull(loader.diskCache, thumbnails.cache)

  suspend fun size(): Long = withContext(Dispatchers.IO) { disks.sumOf { it.size } }

  suspend fun clear() = withContext(Dispatchers.IO) {
    loader.memoryCache?.clear()
    disks.forEach { it.clear() }
  }
}
