package com.taskline.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class DueSection(val label: String) {
    OVERDUE("Overdue"),
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    UPCOMING("Upcoming"),
    NO_DATE("No date")
}

object DateFormatters {

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val sameYearDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val otherYearDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun formatDue(
        millis: Long,
        hasExplicitTime: Boolean = true,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zoneId)
        return formatDueDateTime(dt, hasExplicitTime, now)
    }

    fun formatDueDateTime(
        dt: LocalDateTime,
        hasExplicitTime: Boolean = true,
        now: LocalDateTime = LocalDateTime.now()
    ): String {
        val today = now.toLocalDate()
        val date = dt.toLocalDate()
        val dayLabel = when (date) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            today.minusDays(1) -> "Yesterday"
            else -> if (date.year == today.year) {
                date.format(sameYearDateFormatter)
            } else {
                date.format(otherYearDateFormatter)
            }
        }
        return if (hasExplicitTime) {
            "$dayLabel, ${dt.format(timeFormatter)}"
        } else {
            "$dayLabel · ${dt.format(timeFormatter)}"
        }
    }

    fun isOverdue(millis: Long?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return millis != null && millis < nowMillis
    }

    fun isToday(millis: Long?, zoneId: ZoneId = ZoneId.systemDefault()): Boolean {
        if (millis == null) return false
        val date = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
        return date == LocalDate.now(zoneId)
    }

    fun sectionFor(
        dueAtMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DueSection {
        if (dueAtMillis == null) return DueSection.NO_DATE
        if (dueAtMillis < nowMillis) return DueSection.OVERDUE
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val dueDate = Instant.ofEpochMilli(dueAtMillis).atZone(zoneId).toLocalDate()
        return when {
            dueDate == today -> DueSection.TODAY
            dueDate == today.plusDays(1) -> DueSection.TOMORROW
            else -> DueSection.UPCOMING
        }
    }
}
