package com.github.apognu.s3delver.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.ui.graphics.vector.ImageVector
import com.github.apognu.s3delver.data.s3.ObjectPath

private val IMAGE = setOf("png", "jpg", "jpeg", "gif", "webp", "heic", "heif", "avif", "bmp", "svg", "tif", "tiff", "ico")
private val VIDEO = setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "wmv", "flv")
private val AUDIO = setOf("mp3", "flac", "ogg", "opus", "wav", "m4a", "aac", "wma")
private val ARCHIVE = setOf("zip", "tar", "gz", "tgz", "bz2", "xz", "zst", "7z", "rar")
private val TABLE = setOf("csv", "tsv", "xls", "xlsx", "ods", "parquet", "avro", "orc")
private val DATABASE = setOf("db", "sqlite", "sqlite3", "duckdb", "sql")
private val TEXT = setOf("txt", "md", "rst", "log", "doc", "docx", "odt", "rtf")

private val CODE = setOf(
  "json", "yaml", "yml", "toml", "xml", "html", "htm", "css", "js", "ts", "kt", "java", "py", "rb", "go", "rs",
  "c", "h", "cpp", "sh", "ini", "conf",
)

fun fileIcon(path: String): ImageVector = when (ObjectPath.extension(path)) {
  in IMAGE -> Icons.Rounded.Image
  in VIDEO -> Icons.Rounded.Movie
  in AUDIO -> Icons.Rounded.AudioFile
  in ARCHIVE -> Icons.Rounded.FolderZip
  in TABLE -> Icons.Rounded.TableChart
  in DATABASE -> Icons.Rounded.Storage
  in CODE -> Icons.Rounded.Code
  in TEXT -> Icons.Rounded.Description
  "pdf" -> Icons.Rounded.PictureAsPdf
  else -> Icons.Rounded.InsertDriveFile
}
