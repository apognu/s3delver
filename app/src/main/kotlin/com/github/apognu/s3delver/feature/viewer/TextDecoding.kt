package com.github.apognu.s3delver.feature.viewer

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

// Laying out a line is linear in its length, which makes minified files freeze the list otherwise.
private const val MAX_LINE_LENGTH = 2_000

private const val TAB = "    "

// A missing result means that the content is binary. Only the beginning of a truncated file is given, which can end inside a character.
fun decodeText(bytes: ByteArray, truncated: Boolean): String? = when {
  bytes.startsWith(0xEF, 0xBB, 0xBF) -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
  bytes.startsWith(0xFF, 0xFE) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
  bytes.startsWith(0xFE, 0xFF) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
  bytes.any { it == 0.toByte() } -> null
  else -> bytes.decodeUtf8(truncated) ?: String(bytes, Charset.forName("windows-1252"))
}

fun textLines(text: String): List<String> = text.lineSequence()
  .map { it.replace("\t", TAB) }
  .flatMap { line -> if (line.length <= MAX_LINE_LENGTH) sequenceOf(line) else line.chunkedSequence(MAX_LINE_LENGTH) }
  .toList()

private fun ByteArray.decodeUtf8(truncated: Boolean): String? {
  val end = if (truncated) completeLength() else size

  return try {
    Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(this, 0, end)).toString()
  } catch (_: CharacterCodingException) {
    null
  }
}

private fun ByteArray.completeLength(): Int {
  val start = (size - 1 downTo maxOf(0, size - 4)).firstOrNull { this[it].toInt() and 0xC0 != 0x80 } ?: return size
  val lead = this[start].toInt() and 0xFF

  val length = when {
    lead >= 0xF0 -> 4
    lead >= 0xE0 -> 3
    lead >= 0xC0 -> 2
    else -> 1
  }

  return if (start + length > size) start else size
}

private fun ByteArray.startsWith(vararg prefix: Int): Boolean =
  size >= prefix.size && prefix.indices.all { this[it] == prefix[it].toByte() }
