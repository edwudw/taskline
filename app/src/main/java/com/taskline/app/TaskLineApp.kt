package com.taskline.app

import android.app.Application
import com.taskline.app.data.TaskRepository
import com.taskline.app.notifications.ReminderScheduler

class TaskLineApp : Application() {

    lateinit var repository: TaskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler(this).ensureChannel()
        repository = TaskRepository(this)
        repository.rescheduleAllUpcoming()
    }
}
