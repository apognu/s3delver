package com.github.apognu.s3delver.feature.buckets.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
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

  var pathStyle by mutableStateOf(true)

  val validated: Map<FormField, TextFieldState> = mapOf(
    FormField.Endpoint to endpoint,
    FormField.Region to region,
    FormField.AccessKey to accessKey,
    FormField.SecretKey to secretKey,
    FormField.Bucket to bucket,
  )

  fun toForm(): BucketForm = BucketForm(
    displayName = displayName.text.toString(),
    endpoint = endpoint.text.toString(),
    region = region.text.toString(),
    accessKey = accessKey.text.toString(),
    secretKey = secretKey.text.toString(),
    bucket = bucket.text.toString(),
    pathStyle = pathStyle,
    rootPrefix = rootPrefix.text.toString(),
  )

  fun load(form: BucketForm) {
    displayName.setTextAndPlaceCursorAtEnd(form.displayName)
    endpoint.setTextAndPlaceCursorAtEnd(form.endpoint)
    region.setTextAndPlaceCursorAtEnd(form.region)
    accessKey.setTextAndPlaceCursorAtEnd(form.accessKey)
    secretKey.setTextAndPlaceCursorAtEnd(form.secretKey)
    bucket.setTextAndPlaceCursorAtEnd(form.bucket)
    rootPrefix.setTextAndPlaceCursorAtEnd(form.rootPrefix)
    pathStyle = form.pathStyle
  }
}
