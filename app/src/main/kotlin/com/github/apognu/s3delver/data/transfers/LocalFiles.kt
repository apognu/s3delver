package com.github.apognu.s3delver.data.transfers

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.database.getLongOrNull
import androidx.core.database.getStringOrNull
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class LocalFile(
  val uri: Uri,
  val name: String,
  val size: Long?,
  val contentType: String?,
)

@Singleton
class LocalFiles @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val resolver: ContentResolver
    get() = context.contentResolver

  private val stagingDir: File
    get() = File(context.cacheDir, "uploads")

  suspend fun describe(uri: Uri): LocalFile = withContext(Dispatchers.IO) {
    var name: String? = null
    var size: Long? = null

    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        name = cursor.getStringOrNull(0)
        size = cursor.getLongOrNull(1)
      }
    }

    LocalFile(
      uri = uri,
      name = (name ?: uri.lastPathSegment ?: UUID.randomUUID().toString()).replace('/', '_'),
      size = size?.takeIf { it >= 0 },
      contentType = resolver.getType(uri),
    )
  }

  // Shared content is only readable while the sharing activity is alive, so it is copied whenever the grant cannot be kept.
  suspend fun retain(file: LocalFile): Uri = withContext(Dispatchers.IO) {
    try {
      resolver.takePersistableUriPermission(file.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      file.uri
    } catch (_: SecurityException) {
      stage(file)
    }
  }

  fun open(uri: Uri): InputStream = resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())

  fun release(uri: Uri) {
    if (uri.scheme == ContentResolver.SCHEME_FILE) {
      uri.path?.let(::File)?.parentFile?.takeIf { it.parentFile == stagingDir }?.deleteRecursively()
      return
    }

    runCatching { resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
  }

  private fun stage(file: LocalFile): Uri {
    val directory = File(stagingDir, UUID.randomUUID().toString()).apply { mkdirs() }
    val target = File(directory, file.name)

    try {
      open(file.uri).use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
      }
    } catch (e: Exception) {
      directory.deleteRecursively()
      throw e
    }

    return Uri.fromFile(target)
  }
}
