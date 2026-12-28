package com.github.apognu.s3delver.data.transfers

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.github.apognu.s3delver.MainActivity
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.db.TransferDirection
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

  fun waiting(id: UUID, name: String, direction: TransferDirection): ForegroundInfo {
    val text = when (direction) {
      TransferDirection.Upload -> R.string.notification_waiting_upload
      TransferDirection.Download -> R.string.notification_waiting_download
      TransferDirection.Copy -> R.string.notification_waiting_copy
    }

    return foreground(id, progress(id, name, direction, context.getString(text), null, null))
  }

  fun transferring(id: UUID, name: String, direction: TransferDirection, bucket: String, transferred: Long, total: Long?): ForegroundInfo {
    val text = when (direction) {
      TransferDirection.Upload -> R.string.notification_uploading
      TransferDirection.Download -> R.string.notification_downloading
      TransferDirection.Copy -> R.string.notification_copying
    }

    return foreground(id, progress(id, name, direction, context.getString(text, bucket), transferred, total))
  }

  fun failed(id: UUID, name: String, direction: TransferDirection, failure: S3Failure) {
    val title = when (direction) {
      TransferDirection.Upload -> R.string.notification_upload_failed
      TransferDirection.Download -> R.string.notification_download_failed
      TransferDirection.Copy -> R.string.notification_copy_failed
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(direction.icon)
      .setContentTitle(context.getString(title, name))
      .setContentText(failure.message(context.resources))
      .setContentIntent(showTransfers())
      .setAutoCancel(true)
      .build()

    post(id, notification)
  }

  fun downloaded(id: UUID, name: String, uri: Uri, contentType: String?) {
    val view = Intent(Intent.ACTION_VIEW)
      .setDataAndType(uri, contentType ?: DEFAULT_CONTENT_TYPE)
      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    val open = PendingIntent.getActivity(
      context,
      id.hashCode(),
      Intent.createChooser(view, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_download)
      .setContentTitle(context.getString(R.string.notification_downloaded))
      .setContentText(context.getString(R.string.notification_downloaded_body, name))
      .setContentIntent(open)
      .setAutoCancel(true)
      .build()

    post(id, notification)
  }

  private fun post(id: UUID, notification: Notification) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      return
    }

    manager.notify(id.resultTag(), id.hashCode(), notification)
  }

  private fun progress(
    id: UUID,
    name: String,
    direction: TransferDirection,
    text: String,
    transferred: Long?,
    total: Long?,
  ): Notification {
    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(direction.icon)
      .setContentTitle(name)
      .setContentText(text)
      .setContentIntent(showTransfers())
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

  private fun showTransfers(): PendingIntent =
    PendingIntent.getActivity(
      context,
      0,
      Intent(context, MainActivity::class.java)
        .setAction(MainActivity.ACTION_SHOW_TRANSFERS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

  private val TransferDirection.icon: Int
    get() = when (this) {
      TransferDirection.Upload -> R.drawable.ic_notification_upload
      TransferDirection.Download -> R.drawable.ic_notification_download
      TransferDirection.Copy -> R.drawable.ic_notification_copy
    }

  // Foreground notifications share the id space, so results get a tag to survive the worker's notification being removed.
  private fun UUID.resultTag() = "result-$this"
}
