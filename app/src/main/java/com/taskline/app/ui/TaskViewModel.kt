package com.taskline.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.taskline.app.TaskLineApp
import com.taskline.app.model.RecurrenceRule
import com.taskline.app.model.TaskItem
import com.taskline.app.model.TaskList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SelectedTab {
    data object Starred : SelectedTab
    data class ListTab(val listId: Long) : SelectedTab
}

class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as TaskLineApp).repository

    val lists: StateFlow<List<TaskList>> = repository.lists
    val tasks: StateFlow<List<TaskItem>> = repository.tasks

    private val _selectedTab = MutableStateFlow<SelectedTab>(
        SelectedTab.ListTab(repository.lists.value.firstOrNull()?.id ?: 1L)
    )
    val selectedTab: StateFlow<SelectedTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchActive = MutableStateFlow(false)
    val isSearchActive: StateFlow<Boolean> = _isSearchActive.asStateFlow()

    private val _editingTask = MutableStateFlow<TaskItem?>(null)
    val editingTask: StateFlow<TaskItem?> = _editingTask.asStateFlow()

    fun selectTab(tab: SelectedTab) {
        _selectedTab.value = tab
    }

    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openEditor(task: TaskItem) {
        _editingTask.value = task
    }

    fun openTaskById(taskId: Long) {
        repository.getTaskById(taskId)?.let { _editingTask.value = it }
    }

    fun closeEditor() {
        _editingTask.value = null
    }

    fun activeListId(): Long {
        return when (val tab = _selectedTab.value) {
            is SelectedTab.ListTab -> tab.listId
            SelectedTab.Starred -> lists.value.firstOrNull()?.id ?: 1L
        }
    }

    fun addTask(
        title: String,
        notes: String,
        dueAtMillis: Long?,
        hasExplicitTime: Boolean,
        recurrence: RecurrenceRule,
        isStarred: Boolean
    ): TaskItem? {
        val clean = title.trim()
        if (clean.isEmpty()) return null
        val targetListId = activeListId()
        val starred = isStarred || _selectedTab.value is SelectedTab.Starred
        return repository.addTask(
            TaskItem(
                listId = targetListId,
                title = clean,
                notes = notes.trim(),
                dueAtMillis = dueAtMillis,
                hasExplicitTime = hasExplicitTime,
                recurrence = recurrence,
                isStarred = starred
            )
        )
    }

    fun saveEditedTask(task: TaskItem) {
        if (task.title.isBlank()) return
        repository.updateTask(task)
        _editingTask.value = null
    }

    fun toggleComplete(taskId: Long): Long? = repository.toggleComplete(taskId)

    fun toggleStar(taskId: Long) = repository.toggleStar(taskId)

    fun snoozeTask(taskId: Long, minutes: Long): TaskItem? = repository.snoozeTask(taskId, minutes)

    fun deleteTask(taskId: Long) = repository.deleteTask(taskId)

    fun restoreTask(task: TaskItem) {
        repository.addTask(task.copy(id = 0L))
    }

    fun clearCompletedInCurrentTab() {
        val listId = when (val tab = _selectedTab.value) {
            is SelectedTab.ListTab -> tab.listId
            SelectedTab.Starred -> null
        }
        repository.clearCompleted(listId)
    }

    fun createList(name: String) {
        if (name.isBlank()) return
        val created = repository.addList(name)
        _selectedTab.value = SelectedTab.ListTab(created.id)
    }

    fun renameCurrentList(newName: String) {
        val tab = _selectedTab.value as? SelectedTab.ListTab ?: return
        if (newName.isBlank()) return
        repository.renameList(tab.listId, newName)
    }

    fun deleteCurrentList() {
        val tab = _selectedTab.value as? SelectedTab.ListTab ?: return
        if (lists.value.size <= 1) return
        repository.deleteList(tab.listId)
        val fallbackId = lists.value.firstOrNull()?.id ?: 1L
        _selectedTab.value = SelectedTab.ListTab(fallbackId)
    }
}
