package com.github.apognu.s3delver.data.transfers

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.database.getLongOrNull
import androidx.core.database.getStringOrNull
import androidx.documentfile.provider.DocumentFile
import com.github.apognu.s3delver.data.s3.ObjectPath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream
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

  private val openDir: File
    get() = File(context.cacheDir, "open")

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

  // Paths start with the name of the picked folder itself. Folders without any file have no equivalent in S3 and are left out.
  suspend fun describeTree(tree: Uri): List<Pair<String, LocalFile>> = withContext(Dispatchers.IO) {
    val rootId = DocumentsContract.getTreeDocumentId(tree)
    val root = describe(DocumentsContract.buildDocumentUriUsingTree(tree, rootId))
    val pending = ArrayDeque(listOf(root.name + "/" to rootId))
    val files = mutableListOf<Pair<String, LocalFile>>()

    while (pending.isNotEmpty()) {
      ensureActive()

      val (path, folderId) = pending.removeFirst()
      val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)

      val cursor = resolver.query(
        children,
        arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE),
        null,
        null,
        null,
      ) ?: throw FileNotFoundException(path)

      cursor.use {
        while (cursor.moveToNext()) {
          val id = cursor.getString(0)
          val name = (cursor.getStringOrNull(1) ?: id).replace('/', '_')
          val type = cursor.getStringOrNull(2)

          if (type == Document.MIME_TYPE_DIR) {
            pending += "$path$name/" to id
          } else {
            files += path + name to LocalFile(
              uri = DocumentsContract.buildDocumentUriUsingTree(tree, id),
              name = name,
              size = cursor.getLongOrNull(3)?.takeIf { it >= 0 },
              contentType = type,
            )
          }
        }
      }
    }

    files
  }

  // Shared content is only readable while the sharing activity is alive, so it is copied whenever the grant cannot be kept.
  suspend fun retain(file: LocalFile): Uri = withContext(Dispatchers.IO) {
    if (retainedByTree(file.uri)) {
      return@withContext file.uri
    }

    try {
      resolver.takePersistableUriPermission(file.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      file.uri
    } catch (_: SecurityException) {
      stage(file)
    }
  }

  fun open(uri: Uri): InputStream = resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())

  fun openOutput(uri: Uri): OutputStream =
    runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
      ?: resolver.openOutputStream(uri, "w")
      ?: throw FileNotFoundException(uri.toString())

  fun persist(uri: Uri) {
    runCatching {
      resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }
  }

  fun delete(uri: Uri) {
    runCatching { DocumentsContract.deleteDocument(resolver, uri) }
  }

  // Creating every document upfront keeps concurrent workers from racing to create the same subfolders.
  suspend fun createInTree(tree: Uri, files: List<Pair<String, String>>): List<Uri> = withContext(Dispatchers.IO) {
    val root = DocumentFile.fromTreeUri(context, tree) ?: throw FileNotFoundException(tree.toString())
    val directories = mutableMapOf("" to root)

    fun directory(path: String): DocumentFile = directories.getOrPut(path) {
      val parent = directory(ObjectPath.parent(path))
      val name = ObjectPath.name(path)

      parent.findFile(name)?.takeIf { it.isDirectory }
        ?: parent.createDirectory(name)
        ?: throw FileNotFoundException(path)
    }

    files.map { (path, contentType) ->
      directory(ObjectPath.parent(path)).createFile(contentType, ObjectPath.name(path))?.uri
        ?: throw FileNotFoundException(path)
    }
  }

  fun openCacheFile(name: String): File {
    openDir.deleteRecursively()

    return File(File(openDir, UUID.randomUUID().toString()).apply { mkdirs() }, name)
  }

  fun shareable(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

  // Grants and staged copies are only kept while a transfer may still need them.
  suspend fun releaseUnused(inUse: Collection<Uri>) = withContext(Dispatchers.IO) {
    val used = inUse.map { it.toString() }

    resolver.persistedUriPermissions
      .filter { permission -> used.none { it.startsWith(permission.uri.toString()) } }
      .forEach { permission ->
        val flags = (if (permission.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
          (if (permission.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)

        runCatching { resolver.releasePersistableUriPermission(permission.uri, flags) }
      }

    stagingDir.listFiles()
      .orEmpty()
      .filter { directory -> used.none { it.startsWith(Uri.fromFile(directory).toString()) } }
      .forEach { it.deleteRecursively() }
  }

  fun release(uri: Uri) {
    if (uri.scheme == ContentResolver.SCHEME_FILE) {
      uri.path?.let(::File)?.parentFile?.takeIf { it.parentFile == stagingDir }?.deleteRecursively()
      return
    }

    runCatching { resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
  }

  private fun retainedByTree(uri: Uri): Boolean =
    DocumentsContract.isTreeUri(uri) &&
      resolver.persistedUriPermissions.any { it.isReadPermission && uri.toString().startsWith("${it.uri}/") }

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
