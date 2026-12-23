package com.taskline.app.data

import android.content.Context
import com.taskline.app.model.RecurrenceRule
import com.taskline.app.model.TaskItem
import com.taskline.app.model.TaskList
import com.taskline.app.notifications.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TaskRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = TaskDatabaseHelper(appContext)
    private val scheduler = ReminderScheduler(appContext)

    private val _lists = MutableStateFlow<List<TaskList>>(emptyList())
    val lists: StateFlow<List<TaskList>> = _lists.asStateFlow()

    private val _tasks = MutableStateFlow<List<TaskItem>>(emptyList())
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    init {
        refresh()
    }

    @Synchronized
    fun refresh() {
        _lists.value = db.getAllLists()
        _tasks.value = db.getAllTasks()
    }

    @Synchronized
    fun getTaskById(id: Long): TaskItem? = db.getTaskById(id)

    @Synchronized
    fun addTask(task: TaskItem): TaskItem {
        val id = db.insertTask(task)
        val saved = task.copy(id = id)
        scheduler.schedule(saved)
        refresh()
        return saved
    }

    @Synchronized
    fun updateTask(task: TaskItem) {
        db.updateTask(task)
        if (task.isCompleted || task.dueAtMillis == null) {
            scheduler.cancel(task.id)
        } else {
            scheduler.schedule(task)
        }
        refresh()
    }

    /**
     * Toggles task completion. When completing a recurring task, logs a completed copy
     * and advances the recurring task to its next scheduled occurrence.
     * Returns the next due timestamp if it rolled over as recurring, otherwise null.
     */
    @Synchronized
    fun toggleComplete(taskId: Long): Long? {
        val task = db.getTaskById(taskId) ?: return null
        val now = System.currentTimeMillis()
        if (!task.isCompleted) {
            if (task.recurrence.isRecurring && task.dueAtMillis != null) {
                var nextDue = task.recurrence.nextOccurrenceMillis(task.dueAtMillis)
                while (nextDue != null && nextDue <= now) {
                    nextDue = task.recurrence.nextOccurrenceMillis(nextDue)
                }
                if (nextDue != null) {
                    // Save a completed history item for this occurrence
                    db.insertTask(
                        task.copy(
                            id = 0L,
                            recurrence = RecurrenceRule(),
                            isCompleted = true,
                            completedAtMillis = now
                        )
                    )
                    val advanced = task.copy(dueAtMillis = nextDue)
                    db.updateTask(advanced)
                    scheduler.dismissNotification(task.id)
                    scheduler.schedule(advanced)
                    refresh()
                    return nextDue
                }
            }
            val completed = task.copy(isCompleted = true, completedAtMillis = now)
            db.updateTask(completed)
            scheduler.cancel(task.id)
            scheduler.dismissNotification(task.id)
            refresh()
            return null
        } else {
            val restored = task.copy(isCompleted = false, completedAtMillis = null)
            db.updateTask(restored)
            scheduler.schedule(restored)
            refresh()
            return null
        }
    }

    @Synchronized
    fun toggleStar(taskId: Long) {
        val task = db.getTaskById(taskId) ?: return
        db.updateTask(task.copy(isStarred = !task.isStarred))
        refresh()
    }

    @Synchronized
    fun snoozeTask(taskId: Long, minutes: Long): TaskItem? {
        val task = db.getTaskById(taskId) ?: return null
        val newDue = System.currentTimeMillis() + minutes * 60_000L
        val updated = task.copy(
            dueAtMillis = newDue,
            hasExplicitTime = true,
            isCompleted = false,
            completedAtMillis = null
        )
        db.updateTask(updated)
        scheduler.dismissNotification(task.id)
        scheduler.schedule(updated)
        refresh()
        return updated
    }

    @Synchronized
    fun deleteTask(taskId: Long) {
        db.deleteTask(taskId)
        scheduler.cancel(taskId)
        scheduler.dismissNotification(taskId)
        refresh()
    }

    @Synchronized
    fun clearCompleted(listId: Long?) {
        val targets = db.getAllTasks().filter { it.isCompleted && (listId == null || it.listId == listId) }
        targets.forEach {
            scheduler.cancel(it.id)
            scheduler.dismissNotification(it.id)
        }
        db.deleteCompletedInList(listId)
        refresh()
    }

    @Synchronized
    fun addList(name: String): TaskList {
        val order = (_lists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val id = db.insertList(name, order)
        refresh()
        return TaskList(id = id, name = name.trim(), sortOrder = order)
    }

    @Synchronized
    fun renameList(listId: Long, newName: String) {
        db.renameList(listId, newName)
        refresh()
    }

    @Synchronized
    fun deleteList(listId: Long) {
        if (_lists.value.size <= 1) return
        val tasksInList = db.getAllTasks().filter { it.listId == listId }
        tasksInList.forEach {
            scheduler.cancel(it.id)
            scheduler.dismissNotification(it.id)
        }
        db.deleteList(listId)
        refresh()
    }

    fun rescheduleAllUpcoming() {
        val activeTasks = db.getAllTasks().filter { !it.isCompleted && it.dueAtMillis != null }
        scheduler.rescheduleAll(activeTasks)
    }
}
