package com.github.apognu.s3delver.data.images

import coil3.key.Keyer
import coil3.request.Options
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.S3File
import javax.inject.Inject

data class ObjectThumbnail(val bucket: Bucket, val file: S3File, val download: Boolean) {
  val image: ObjectImage
    get() = ObjectImage(bucket, file)

  val key: String
    get() = "thumbnail:${image.key}"
}

class ObjectThumbnailKeyer @Inject constructor() : Keyer<ObjectThumbnail> {
  override fun key(data: ObjectThumbnail, options: Options): String = data.key
}
