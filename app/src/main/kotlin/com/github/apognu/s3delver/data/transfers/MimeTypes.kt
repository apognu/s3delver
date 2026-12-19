package com.github.apognu.s3delver.data.transfers

import android.webkit.MimeTypeMap
import com.github.apognu.s3delver.data.s3.ObjectPath

const val DEFAULT_CONTENT_TYPE = "application/octet-stream"

fun contentTypeOf(path: String): String? =
  ObjectPath.extension(path).takeIf { it.isNotEmpty() }?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
