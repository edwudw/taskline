package com.taskline.app.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.taskline.app.MainActivity
import com.taskline.app.R
import com.taskline.app.TaskLineApp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val app = context.applicationContext as? TaskLineApp ?: return
        val task = app.repository.getTaskById(taskId) ?: return
        if (task.isCompleted) return

        val scheduler = ReminderScheduler(context)
        scheduler.ensureChannel()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (taskId * 10 + 1).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val donePendingIntent = buildActionIntent(
            context,
            NotificationActionReceiver.ACTION_COMPLETE,
            taskId,
            (taskId * 10 + 2).toInt()
        )
        val snooze15PendingIntent = buildActionIntent(
            context,
            NotificationActionReceiver.ACTION_SNOOZE_15M,
            taskId,
            (taskId * 10 + 3).toInt()
        )
        val snooze60PendingIntent = buildActionIntent(
            context,
            NotificationActionReceiver.ACTION_SNOOZE_1H,
            taskId,
            (taskId * 10 + 4).toInt()
        )

        val timeText = task.dueAtMillis?.let { millis ->
            val ldt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()
            ldt.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
        }

        val bodyText = buildString {
            if (task.notes.isNotBlank()) {
                append(task.notes.trim())
            } else if (timeText != null) {
                append("Scheduled for $timeText")
                if (task.recurrence.isRecurring) {
                    append(" · ${task.recurrence.displayLabel()}")
                }
            } else {
                append("Reminder")
            }
        }

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Done", donePendingIntent)
            .addAction(0, "Snooze 15m", snooze15PendingIntent)
            .addAction(0, "1 hr", snooze60PendingIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(ReminderScheduler.notificationIdFor(taskId), notification)
    }

    private fun buildActionIntent(
        context: Context,
        action: String,
        taskId: Long,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
