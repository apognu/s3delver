package com.github.apognu.s3delver.feature.viewer

import com.github.apognu.s3delver.data.s3.ObjectPath

enum class ViewerType { Image, Text, Pdf }

private val IMAGE = setOf("png", "jpg", "jpeg", "gif", "webp", "heic", "heif", "avif", "bmp")

private val TEXT = setOf(
  "txt", "md", "rst", "log", "csv", "tsv", "sql", "svg", "json", "jsonl", "ndjson", "yaml", "yml", "toml", "xml", "html", "htm", "css",
  "scss", "js", "mjs", "jsx", "ts", "tsx", "vue", "kt", "kts", "java", "gradle", "groovy", "scala", "py", "rb", "go", "rs", "c", "h",
  "cc", "cpp", "hpp", "cs", "swift", "php", "pl", "lua", "r", "sh", "bash", "fish", "zsh", "bat", "ps1", "ini", "conf", "cfg", "env",
  "properties", "tf", "hcl", "nix", "proto", "graphql", "diff", "patch", "tex", "srt", "vtt", "ics", "vcf", "pem", "crt", "pub", "lock",
)

private val TEXT_NAMES = setOf(
  "readme", "license", "copying", "authors", "changelog", "notice", "dockerfile", "containerfile", "makefile", "justfile", "procfile",
  ".gitignore", ".gitattributes", ".dockerignore", ".editorconfig", ".bashrc", ".profile", ".zshrc",
)

fun viewerType(path: String): ViewerType? = when {
  ObjectPath.extension(path) in IMAGE -> ViewerType.Image
  ObjectPath.extension(path) == "pdf" -> ViewerType.Pdf
  ObjectPath.extension(path) in TEXT || ObjectPath.name(path).lowercase() in TEXT_NAMES -> ViewerType.Text
  else -> null
}
