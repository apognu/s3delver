package com.github.apognu.s3delver.data.images

import com.github.apognu.s3delver.data.prefs.Settings
import com.github.apognu.s3delver.data.prefs.ThumbnailMode
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.feature.viewer.ViewerType
import com.github.apognu.s3delver.feature.viewer.viewerType

private const val MEGABYTE = 1_000_000L

data class ThumbnailPolicy(
  val maxSize: Long = 0,
  val download: Boolean = false,
) {
  fun accepts(file: S3File): Boolean = file.size in 1..maxSize && viewerType(file.path) == ViewerType.Image
}

// Thumbnails made earlier stay visible on metered networks, where only new downloads are held back.
fun Settings.thumbnailPolicy(unmetered: Boolean) = when (thumbnails) {
  ThumbnailMode.Always -> ThumbnailPolicy(thumbnailMaxSize * MEGABYTE, download = true)
  ThumbnailMode.WifiOnly -> ThumbnailPolicy(thumbnailMaxSize * MEGABYTE, download = unmetered)
  ThumbnailMode.Never -> ThumbnailPolicy()
}
