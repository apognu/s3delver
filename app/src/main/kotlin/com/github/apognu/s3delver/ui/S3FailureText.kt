package com.github.apognu.s3delver.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.S3Failure

@Composable
fun S3Failure.text(): String = when (this) {
  S3Failure.InvalidCredentials -> stringResource(R.string.s3_error_invalid_credentials)
  S3Failure.AccessDenied -> stringResource(R.string.s3_error_access_denied)
  S3Failure.BucketNotFound -> stringResource(R.string.s3_error_bucket_not_found)
  S3Failure.ObjectNotFound -> stringResource(R.string.s3_error_object_not_found)
  S3Failure.HostNotFound -> stringResource(R.string.s3_error_host_not_found)
  S3Failure.ConnectionRefused -> stringResource(R.string.s3_error_connection_refused)
  S3Failure.Timeout -> stringResource(R.string.s3_error_timeout)
  S3Failure.Tls -> stringResource(R.string.s3_error_tls)
  is S3Failure.AlreadyExists -> stringResource(R.string.s3_error_already_exists, name)
  S3Failure.MoveIntoItself -> stringResource(R.string.s3_error_move_into_itself)
  is S3Failure.Other -> message?.let { stringResource(R.string.s3_error_other, it) } ?: stringResource(R.string.s3_error_unknown)
}
