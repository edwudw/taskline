package com.taskline.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskline.app.TaskLineApp

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
        if (intent.action in validActions) {
            val app = context.applicationContext as? TaskLineApp ?: return
            app.repository.rescheduleAllUpcoming()
        }
    }
}
