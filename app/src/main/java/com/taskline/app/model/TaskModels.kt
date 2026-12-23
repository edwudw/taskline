package com.taskline.app.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class RecurrenceType(val dbValue: String) {
    NONE("NONE"),
    HOURLY("HOURLY"),
    DAILY("DAILY"),
    WEEKDAYS("WEEKDAYS"),
    WEEKENDS("WEEKENDS"),
    WEEKLY("WEEKLY"),
    MONTHLY("MONTHLY"),
    YEARLY("YEARLY");

    companion object {
        fun fromDb(value: String?): RecurrenceType =
            entries.firstOrNull { it.dbValue == value } ?: NONE
    }
}

data class RecurrenceRule(
    val type: RecurrenceType = RecurrenceType.NONE,
    val interval: Int = 1
) {
    val isRecurring: Boolean get() = type != RecurrenceType.NONE

    fun displayLabel(): String {
        if (!isRecurring) return ""
        val n = interval.coerceAtLeast(1)
        return when (type) {
            RecurrenceType.NONE -> ""
            RecurrenceType.HOURLY -> if (n == 1) "Every hour" else "Every $n hours"
            RecurrenceType.DAILY -> if (n == 1) "Daily" else "Every $n days"
            RecurrenceType.WEEKDAYS -> "Weekdays"
            RecurrenceType.WEEKENDS -> "Weekends"
            RecurrenceType.WEEKLY -> if (n == 1) "Weekly" else "Every $n weeks"
            RecurrenceType.MONTHLY -> if (n == 1) "Monthly" else "Every $n months"
            RecurrenceType.YEARLY -> if (n == 1) "Yearly" else "Every $n years"
        }
    }

    fun nextOccurrenceMillis(fromMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long? {
        if (!isRecurring) return null
        val n = interval.coerceAtLeast(1).toLong()
        val current = LocalDateTime.ofInstant(Instant.ofEpochMilli(fromMillis), zoneId)
        val next = when (type) {
            RecurrenceType.NONE -> return null
            RecurrenceType.HOURLY -> current.plusHours(n)
            RecurrenceType.DAILY -> current.plusDays(n)
            RecurrenceType.WEEKDAYS -> {
                var candidate = current.plusDays(1)
                while (candidate.dayOfWeek == DayOfWeek.SATURDAY || candidate.dayOfWeek == DayOfWeek.SUNDAY) {
                    candidate = candidate.plusDays(1)
                }
                candidate
            }
            RecurrenceType.WEEKENDS -> {
                var candidate = current.plusDays(1)
                while (candidate.dayOfWeek != DayOfWeek.SATURDAY && candidate.dayOfWeek != DayOfWeek.SUNDAY) {
                    candidate = candidate.plusDays(1)
                }
                candidate
            }
            RecurrenceType.WEEKLY -> current.plusWeeks(n)
            RecurrenceType.MONTHLY -> current.plusMonths(n)
            RecurrenceType.YEARLY -> current.plusYears(n)
        }
        return next.atZone(zoneId).toInstant().toEpochMilli()
    }
}

data class TaskList(
    val id: Long = 0L,
    val name: String,
    val sortOrder: Int = 0
)

data class TaskItem(
    val id: Long = 0L,
    val listId: Long = 1L,
    val title: String,
    val notes: String = "",
    val dueAtMillis: Long? = null,
    val hasExplicitTime: Boolean = true,
    val recurrence: RecurrenceRule = RecurrenceRule(),
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val isStarred: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)
