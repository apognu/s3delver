package com.github.apognu.s3delver.data.transfers

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.github.apognu.s3delver.MainActivity
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.ui.message
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val CHANNEL_ID = "transfers"
private const val PROGRESS_MAX = 1_000

@Singleton
class TransferNotifications @Inject constructor(
  @ApplicationContext private val context: Context,
  private val workManager: WorkManager,
) {
  private val manager = NotificationManagerCompat.from(context)

  init {
    val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
      .setName(context.getString(R.string.transfers_channel))
      .setDescription(context.getString(R.string.transfers_channel_description))
      .build()

    manager.createNotificationChannel(channel)
  }

  fun waiting(id: UUID, name: String): ForegroundInfo =
    foreground(id, progress(id, name, context.getString(R.string.notification_waiting), null, null))

  fun uploading(id: UUID, name: String, bucket: String, transferred: Long, total: Long?): ForegroundInfo =
    foreground(id, progress(id, name, context.getString(R.string.notification_uploading, bucket), transferred, total))

  fun failed(id: UUID, name: String, failure: S3Failure) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      return
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_upload)
      .setContentTitle(context.getString(R.string.notification_upload_failed, name))
      .setContentText(failure.message(context.resources))
      .setContentIntent(openApp())
      .setAutoCancel(true)
      .build()

    manager.notify(id.failureTag(), id.hashCode(), notification)
  }

  private fun progress(id: UUID, name: String, text: String, transferred: Long?, total: Long?): Notification {
    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_upload)
      .setContentTitle(name)
      .setContentText(text)
      .setContentIntent(openApp())
      .setOngoing(true)
      .setSilent(true)
      .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
      .addAction(0, context.getString(R.string.action_cancel), workManager.createCancelPendingIntent(id))

    if (transferred != null && total != null && total > 0) {
      builder.setProgress(PROGRESS_MAX, (transferred * PROGRESS_MAX / total).toInt(), false)
    } else {
      builder.setProgress(0, 0, true)
    }

    return builder.build()
  }

  private fun foreground(id: UUID, notification: Notification) =
    ForegroundInfo(id.hashCode(), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

  private fun openApp(): PendingIntent =
    PendingIntent.getActivity(
      context,
      0,
      Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

  // Foreground notifications share the id space, so failures get a tag to survive the worker's notification being removed.
  private fun UUID.failureTag() = "failure-$this"
}
