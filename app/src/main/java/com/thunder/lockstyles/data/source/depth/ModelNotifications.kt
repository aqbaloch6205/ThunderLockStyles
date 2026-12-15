package com.thunder.lockstyles.data.source.depth

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.ModelDownload

/**
 * The notifications of the subject model download. They are worded like the system's own "Thunder Intelligence"
 * downloads: the ongoing one has a progress bar and a Pause action, the paused / interrupted one has Resume.
 */
object ModelNotifications {

    private const val CHANNEL = "depth_model"
    private const val ONGOING_ID = 4101
    private const val RESULT_ID = 4102

    const val ACTION_PAUSE = "com.thunder.lockstyles.action.DEPTH_MODEL_PAUSE"
    const val ACTION_RESUME = "com.thunder.lockstyles.action.DEPTH_MODEL_RESUME"

    private fun manager(context: Context): NotificationManager {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.depth_notification_channel), NotificationManager.IMPORTANCE_LOW)
                    .apply { setShowBadge(false) }
            )
        }
        return manager
    }

    private fun action(context: Context, action: String, label: Int, code: Int): NotificationCompat.Action {
        val intent = Intent(action).setPackage(context.packageName)
        val pending = PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Action.Builder(0, context.getString(label), pending).build()
    }

    private fun base(context: Context): NotificationCompat.Builder {
        manager(context)
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_depth)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
    }

    private fun megabytes(bytes: Long) = (bytes / MB).toInt()

    fun ongoing(context: Context, download: ModelDownload): Notification {
        val verifying = download.phase == ModelDownload.Phase.VERIFYING
        val builder = base(context)
            .setContentTitle(context.getString(R.string.depth_notification_title))
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (verifying) {
            builder.setContentText(context.getString(R.string.depth_notification_verifying)).setProgress(0, 0, true)
        } else {
            val total = download.total
            builder.setContentText(
                if (total > 0) context.getString(R.string.depth_notification_progress, download.percent, megabytes(download.downloaded), megabytes(total))
                else context.getString(R.string.depth_notification_starting)
            ).setProgress(if (total > 0) 100 else 0, download.percent, total <= 0)
            builder.addAction(action(context, ACTION_PAUSE, R.string.depth_action_pause, 1))
        }
        return builder.build()
    }

    fun foreground(context: Context, download: ModelDownload) =
        ForegroundInfo(ONGOING_ID, ongoing(context, download), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

    fun update(context: Context, download: ModelDownload) {
        runCatching { manager(context).notify(ONGOING_ID, ongoing(context, download)) }
    }

    fun paused(context: Context, download: ModelDownload) {
        cancelOngoing(context)
        val notification = base(context)
            .setContentTitle(context.getString(R.string.depth_notification_paused_title))
            .setContentText(context.getString(R.string.depth_notification_paused_text, download.percent))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .addAction(action(context, ACTION_RESUME, R.string.depth_action_resume, 2))
            .build()
        runCatching { manager(context).notify(RESULT_ID, notification) }
    }

    fun failed(context: Context, download: ModelDownload) {
        cancelOngoing(context)
        val notification = base(context)
            .setContentTitle(context.getString(R.string.depth_notification_failed_title))
            .setContentText(context.getString(R.string.depth_notification_failed_text, download.percent))
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .addAction(action(context, ACTION_RESUME, R.string.depth_action_resume, 2))
            .build()
        runCatching { manager(context).notify(RESULT_ID, notification) }
    }

    fun done(context: Context) {
        cancelOngoing(context)
        val notification = base(context)
            .setContentTitle(context.getString(R.string.depth_notification_done_title))
            .setContentText(context.getString(R.string.depth_notification_done_text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setTimeoutAfter(DONE_TIMEOUT_MS)
            .build()
        runCatching { manager(context).notify(RESULT_ID, notification) }
    }

    /** Clears the paused / failed notification, e.g. when the download starts again. */
    fun clearResult(context: Context) {
        runCatching { manager(context).cancel(RESULT_ID) }
    }

    private fun cancelOngoing(context: Context) {
        runCatching { manager(context).cancel(ONGOING_ID) }
    }

    private const val MB = 1024L * 1024L
    private const val DONE_TIMEOUT_MS = 60_000L
}
