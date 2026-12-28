package com.github.apognu.s3delver.feature.buckets.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class BucketEditorFields {
  val displayName = TextFieldState()
  val endpoint = TextFieldState()
  val region = TextFieldState(DEFAULT_REGION)
  val accessKey = TextFieldState()
  val secretKey = TextFieldState()
  val bucket = TextFieldState()
  val rootPrefix = TextFieldState()

  val buckets = mutableStateListOf<String>()

  var pathStyle by mutableStateOf(true)
  var readOnly by mutableStateOf(false)

  val validated: Map<FormField, TextFieldState> = mapOf(
    FormField.Endpoint to endpoint,
    FormField.Region to region,
    FormField.AccessKey to accessKey,
    FormField.SecretKey to secretKey,
    FormField.Bucket to bucket,
  )

  // Names still being typed count as added, so saving does not silently drop them.
  val allBuckets: List<String>
    get() = (buckets + splitBucketNames(bucket.text.toString())).distinct()

  fun commitBucket(): Boolean {
    val (valid, invalid) = splitBucketNames(bucket.text.toString()).partition(::isValidBucketName)

    valid.filterNot { it in buckets }.forEach { buckets.add(it) }

    // Only one rejected name is kept for correction, since separators between several would commit again.
    bucket.setTextAndPlaceCursorAtEnd(invalid.firstOrNull().orEmpty())

    return invalid.isEmpty()
  }

  fun toForm(): BucketForm = BucketForm(
    displayName = displayName.text.toString(),
    endpoint = endpoint.text.toString(),
    region = region.text.toString(),
    accessKey = accessKey.text.toString(),
    secretKey = secretKey.text.toString(),
    buckets = allBuckets,
    pathStyle = pathStyle,
    rootPrefix = rootPrefix.text.toString(),
    readOnly = readOnly,
  )

  fun load(form: BucketForm) {
    displayName.setTextAndPlaceCursorAtEnd(form.displayName)
    endpoint.setTextAndPlaceCursorAtEnd(form.endpoint)
    region.setTextAndPlaceCursorAtEnd(form.region)
    accessKey.setTextAndPlaceCursorAtEnd(form.accessKey)
    secretKey.setTextAndPlaceCursorAtEnd(form.secretKey)
    bucket.clearText()
    rootPrefix.setTextAndPlaceCursorAtEnd(form.rootPrefix)
    pathStyle = form.pathStyle
    readOnly = form.readOnly

    buckets.clear()
    buckets.addAll(form.buckets)
  }
}
