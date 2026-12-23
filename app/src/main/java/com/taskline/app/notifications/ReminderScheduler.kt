package com.taskline.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.taskline.app.model.TaskItem

class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private val notificationManager: NotificationManager
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Task Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled notifications for your TaskLine reminders"
            enableVibration(true)
            enableLights(true)
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(task: TaskItem) {
        val dueAt = task.dueAtMillis ?: return
        if (task.isCompleted) {
            cancel(task.id)
            return
        }
        if (dueAt <= System.currentTimeMillis()) {
            return
        }

        ensureChannel()
        val pendingIntent = buildReminderPendingIntent(task.id)

        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    dueAt,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    dueAt,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                dueAt,
                pendingIntent
            )
        }
    }

    fun cancel(taskId: Long) {
        alarmManager.cancel(buildReminderPendingIntent(taskId))
    }

    fun dismissNotification(taskId: Long) {
        notificationManager.cancel(notificationIdFor(taskId))
    }

    fun rescheduleAll(tasks: List<TaskItem>) {
        ensureChannel()
        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            val due = task.dueAtMillis
            if (!task.isCompleted && due != null && due > now) {
                schedule(task)
            }
        }
    }

    private fun buildReminderPendingIntent(taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "taskline_reminders"
        const val ACTION_TRIGGER_REMINDER = "com.taskline.app.ACTION_TRIGGER_REMINDER"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun notificationIdFor(taskId: Long): Int = (taskId.toInt() and 0x7FFFFFFF)
    }
}
