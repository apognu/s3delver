package com.github.apognu.s3delver.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.S3Failure

@Composable
fun S3Failure.text(): String = message(LocalResources.current)

fun S3Failure.message(resources: Resources): String = when (this) {
  S3Failure.InvalidCredentials -> resources.getString(R.string.s3_error_invalid_credentials)
  S3Failure.AccessDenied -> resources.getString(R.string.s3_error_access_denied)
  S3Failure.BucketNotFound -> resources.getString(R.string.s3_error_bucket_not_found)
  S3Failure.ObjectNotFound -> resources.getString(R.string.s3_error_object_not_found)
  S3Failure.HostNotFound -> resources.getString(R.string.s3_error_host_not_found)
  S3Failure.ConnectionRefused -> resources.getString(R.string.s3_error_connection_refused)
  S3Failure.Timeout -> resources.getString(R.string.s3_error_timeout)
  S3Failure.Tls -> resources.getString(R.string.s3_error_tls)
  is S3Failure.AlreadyExists -> resources.getString(R.string.s3_error_already_exists, name)
  S3Failure.MoveIntoItself -> resources.getString(R.string.s3_error_move_into_itself)
  S3Failure.ReadOnly -> resources.getString(R.string.s3_error_read_only)
  S3Failure.RangeUnsupported -> resources.getString(R.string.s3_error_range_unsupported)
  S3Failure.NotViewable -> resources.getString(R.string.s3_error_not_viewable)
  S3Failure.PasswordProtected -> resources.getString(R.string.s3_error_password_protected)
  S3Failure.FileUnreadable -> resources.getString(R.string.s3_error_file_unreadable)
  S3Failure.FileUnwritable -> resources.getString(R.string.s3_error_file_unwritable)
  is S3Failure.Other -> message?.let { resources.getString(R.string.s3_error_other, it) } ?: resources.getString(R.string.s3_error_unknown)
}
