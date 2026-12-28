package com.github.apognu.s3delver.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object BucketList : NavKey

@Serializable
data class BucketEditor(
  val bucketId: Long? = null,
  val duplicate: Boolean = false,
) : NavKey

@Serializable
data class Browser(
  val bucketId: Long,
  val path: String = "",
) : NavKey

@Serializable
data object Transfers : NavKey

@Serializable
data object Settings : NavKey

@Serializable
data class Viewer(
  val bucketId: Long,
  val path: String,
  val size: Long,
  val lastModified: Long?,
) : NavKey
