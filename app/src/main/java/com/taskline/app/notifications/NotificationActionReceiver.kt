package com.taskline.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskline.app.TaskLineApp

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return
        val app = context.applicationContext as? TaskLineApp ?: return

        when (intent.action) {
            ACTION_COMPLETE -> app.repository.toggleComplete(taskId)
            ACTION_SNOOZE_15M -> app.repository.snoozeTask(taskId, 15L)
            ACTION_SNOOZE_1H -> app.repository.snoozeTask(taskId, 60L)
        }
    }

    companion object {
        const val ACTION_COMPLETE = "com.taskline.app.ACTION_COMPLETE"
        const val ACTION_SNOOZE_15M = "com.taskline.app.ACTION_SNOOZE_15M"
        const val ACTION_SNOOZE_1H = "com.taskline.app.ACTION_SNOOZE_1H"
    }
}
