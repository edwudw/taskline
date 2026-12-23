package com.taskline.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.taskline.app.model.RecurrenceRule
import com.taskline.app.model.RecurrenceType
import com.taskline.app.model.TaskItem
import com.taskline.app.model.TaskList

class TaskDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_LISTS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_NAME TEXT NOT NULL,
                $COL_SORT_ORDER INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_TASKS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_LIST_ID INTEGER NOT NULL DEFAULT 1,
                $COL_TITLE TEXT NOT NULL,
                $COL_NOTES TEXT NOT NULL DEFAULT '',
                $COL_DUE_AT INTEGER,
                $COL_HAS_EXPLICIT_TIME INTEGER NOT NULL DEFAULT 1,
                $COL_RECURRENCE_TYPE TEXT NOT NULL DEFAULT 'NONE',
                $COL_RECURRENCE_INTERVAL INTEGER NOT NULL DEFAULT 1,
                $COL_IS_COMPLETED INTEGER NOT NULL DEFAULT 0,
                $COL_COMPLETED_AT INTEGER,
                $COL_IS_STARRED INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
        val defaultList = ContentValues().apply {
            put(COL_NAME, "My Tasks")
            put(COL_SORT_ORDER, 0)
        }
        db.insert(TABLE_LISTS, null, defaultList)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial version 1
    }

    fun getAllLists(): List<TaskList> {
        val result = mutableListOf<TaskList>()
        readableDatabase.query(
            TABLE_LISTS,
            null,
            null,
            null,
            null,
            null,
            "$COL_SORT_ORDER ASC, $COL_ID ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    TaskList(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        name = cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                        sortOrder = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SORT_ORDER))
                    )
                )
            }
        }
        return result
    }

    fun insertList(name: String, sortOrder: Int): Long {
        val cv = ContentValues().apply {
            put(COL_NAME, name.trim())
            put(COL_SORT_ORDER, sortOrder)
        }
        return writableDatabase.insert(TABLE_LISTS, null, cv)
    }

    fun renameList(listId: Long, newName: String) {
        val cv = ContentValues().apply { put(COL_NAME, newName.trim()) }
        writableDatabase.update(TABLE_LISTS, cv, "$COL_ID = ?", arrayOf(listId.toString()))
    }

    fun deleteList(listId: Long) {
        writableDatabase.delete(TABLE_TASKS, "$COL_LIST_ID = ?", arrayOf(listId.toString()))
        writableDatabase.delete(TABLE_LISTS, "$COL_ID = ?", arrayOf(listId.toString()))
    }

    fun getAllTasks(): List<TaskItem> {
        val result = mutableListOf<TaskItem>()
        readableDatabase.query(
            TABLE_TASKS,
            null,
            null,
            null,
            null,
            null,
            "$COL_IS_COMPLETED ASC, CASE WHEN $COL_DUE_AT IS NULL THEN 1 ELSE 0 END ASC, $COL_DUE_AT ASC, $COL_CREATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursorToTask(cursor))
            }
        }
        return result
    }

    fun getTaskById(id: Long): TaskItem? {
        readableDatabase.query(
            TABLE_TASKS,
            null,
            "$COL_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursorToTask(cursor) else null
        }
    }

    fun insertTask(task: TaskItem): Long {
        return writableDatabase.insert(TABLE_TASKS, null, taskToContentValues(task))
    }

    fun updateTask(task: TaskItem) {
        writableDatabase.update(
            TABLE_TASKS,
            taskToContentValues(task),
            "$COL_ID = ?",
            arrayOf(task.id.toString())
        )
    }

    fun deleteTask(taskId: Long) {
        writableDatabase.delete(TABLE_TASKS, "$COL_ID = ?", arrayOf(taskId.toString()))
    }

    fun deleteCompletedInList(listId: Long?) {
        if (listId == null) {
            writableDatabase.delete(TABLE_TASKS, "$COL_IS_COMPLETED = 1", null)
        } else {
            writableDatabase.delete(
                TABLE_TASKS,
                "$COL_IS_COMPLETED = 1 AND $COL_LIST_ID = ?",
                arrayOf(listId.toString())
            )
        }
    }

    private fun taskToContentValues(task: TaskItem): ContentValues = ContentValues().apply {
        put(COL_LIST_ID, task.listId)
        put(COL_TITLE, task.title)
        put(COL_NOTES, task.notes)
        if (task.dueAtMillis != null) put(COL_DUE_AT, task.dueAtMillis) else putNull(COL_DUE_AT)
        put(COL_HAS_EXPLICIT_TIME, if (task.hasExplicitTime) 1 else 0)
        put(COL_RECURRENCE_TYPE, task.recurrence.type.dbValue)
        put(COL_RECURRENCE_INTERVAL, task.recurrence.interval)
        put(COL_IS_COMPLETED, if (task.isCompleted) 1 else 0)
        if (task.completedAtMillis != null) put(COL_COMPLETED_AT, task.completedAtMillis) else putNull(COL_COMPLETED_AT)
        put(COL_IS_STARRED, if (task.isStarred) 1 else 0)
        put(COL_CREATED_AT, task.createdAtMillis)
    }

    private fun cursorToTask(cursor: Cursor): TaskItem {
        val dueIdx = cursor.getColumnIndexOrThrow(COL_DUE_AT)
        val completedAtIdx = cursor.getColumnIndexOrThrow(COL_COMPLETED_AT)
        return TaskItem(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
            listId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_LIST_ID)),
            title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
            notes = cursor.getString(cursor.getColumnIndexOrThrow(COL_NOTES)),
            dueAtMillis = if (cursor.isNull(dueIdx)) null else cursor.getLong(dueIdx),
            hasExplicitTime = cursor.getInt(cursor.getColumnIndexOrThrow(COL_HAS_EXPLICIT_TIME)) == 1,
            recurrence = RecurrenceRule(
                type = RecurrenceType.fromDb(cursor.getString(cursor.getColumnIndexOrThrow(COL_RECURRENCE_TYPE))),
                interval = cursor.getInt(cursor.getColumnIndexOrThrow(COL_RECURRENCE_INTERVAL))
            ),
            isCompleted = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_COMPLETED)) == 1,
            completedAtMillis = if (cursor.isNull(completedAtIdx)) null else cursor.getLong(completedAtIdx),
            isStarred = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_STARRED)) == 1,
            createdAtMillis = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_AT))
        )
    }

    companion object {
        private const val DATABASE_NAME = "taskline.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_LISTS = "task_lists"
        private const val TABLE_TASKS = "tasks"

        private const val COL_ID = "id"
        private const val COL_NAME = "name"
        private const val COL_SORT_ORDER = "sort_order"

        private const val COL_LIST_ID = "list_id"
        private const val COL_TITLE = "title"
        private const val COL_NOTES = "notes"
        private const val COL_DUE_AT = "due_at_millis"
        private const val COL_HAS_EXPLICIT_TIME = "has_explicit_time"
        private const val COL_RECURRENCE_TYPE = "recurrence_type"
        private const val COL_RECURRENCE_INTERVAL = "recurrence_interval"
        private const val COL_IS_COMPLETED = "is_completed"
        private const val COL_COMPLETED_AT = "completed_at_millis"
        private const val COL_IS_STARRED = "is_starred"
        private const val COL_CREATED_AT = "created_at_millis"
    }
}
