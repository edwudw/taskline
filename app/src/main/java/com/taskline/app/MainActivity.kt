package com.taskline.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.taskline.app.notifications.ReminderScheduler
import com.taskline.app.ui.TaskLineScreen
import com.taskline.app.ui.TaskViewModel
import com.taskline.app.ui.theme.TaskLineTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleNotificationIntent(intent)

        setContent {
            TaskLineTheme {
                TaskLineScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val taskId = intent?.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L) ?: -1L
        if (taskId > 0L) {
            viewModel.openTaskById(taskId)
        }
    }
}
