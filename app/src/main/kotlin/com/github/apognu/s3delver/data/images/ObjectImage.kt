package com.github.apognu.s3delver.data.images

import coil3.key.Keyer
import coil3.request.Options
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.S3File
import javax.inject.Inject

data class ObjectImage(val bucket: Bucket, val file: S3File) {
  // Size and date stand for the version of the object, so that a replaced image is fetched again.
  val key: String
    get() = with(bucket) { "${connection.endpoint}/$name/$rootPrefix${file.path}#${file.size}-${file.lastModified}" }
}

class ObjectImageKeyer @Inject constructor() : Keyer<ObjectImage> {
  override fun key(data: ObjectImage, options: Options): String = data.key
}
