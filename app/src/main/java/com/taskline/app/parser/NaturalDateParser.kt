package com.taskline.app.parser

import com.taskline.app.model.RecurrenceRule
import com.taskline.app.model.RecurrenceType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class ParsedTaskInput(
    val rawInput: String,
    val cleanTitle: String,
    val dueDateTime: LocalDateTime?,
    val hasExplicitDate: Boolean,
    val hasExplicitTime: Boolean,
    val recurrence: RecurrenceRule,
    val matchedRanges: List<IntRange>
) {
    fun dueAtMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long? =
        dueDateTime?.atZone(zoneId)?.toInstant()?.toEpochMilli()
}

/**
 * Parses single-line natural language task strings such as:
 * - "buy gift for mum tomorrow 7am"
 * - "call dentist on Friday at 2:30pm"
 * - "take meds in 30 mins"
 * - "standup every weekday 9:30am"
 * - "flight check-in 25/12 14:30"
 */
object NaturalDateParser {

    private val monthMap = mapOf(
        "jan" to Month.JANUARY, "january" to Month.JANUARY,
        "feb" to Month.FEBRUARY, "february" to Month.FEBRUARY,
        "mar" to Month.MARCH, "march" to Month.MARCH,
        "apr" to Month.APRIL, "april" to Month.APRIL,
        "may" to Month.MAY,
        "jun" to Month.JUNE, "june" to Month.JUNE,
        "jul" to Month.JULY, "july" to Month.JULY,
        "aug" to Month.AUGUST, "august" to Month.AUGUST,
        "sep" to Month.SEPTEMBER, "sept" to Month.SEPTEMBER, "september" to Month.SEPTEMBER,
        "oct" to Month.OCTOBER, "october" to Month.OCTOBER,
        "nov" to Month.NOVEMBER, "november" to Month.NOVEMBER,
        "dec" to Month.DECEMBER, "december" to Month.DECEMBER
    )

    private val dayOfWeekMap = mapOf(
        "mon" to DayOfWeek.MONDAY, "monday" to DayOfWeek.MONDAY,
        "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY, "tuesday" to DayOfWeek.TUESDAY,
        "wed" to DayOfWeek.WEDNESDAY, "weds" to DayOfWeek.WEDNESDAY, "wednesday" to DayOfWeek.WEDNESDAY,
        "thu" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "thursday" to DayOfWeek.THURSDAY,
        "fri" to DayOfWeek.FRIDAY, "friday" to DayOfWeek.FRIDAY,
        "sat" to DayOfWeek.SATURDAY, "saturday" to DayOfWeek.SATURDAY,
        "sun" to DayOfWeek.SUNDAY, "sunday" to DayOfWeek.SUNDAY
    )

    private val monthNamesPattern =
        "january|jan|february|feb|march|mar|april|apr|may|june|jun|july|jul|august|aug|september|sept|sep|october|oct|november|nov|december|dec"
    private val weekdayNamesPattern =
        "monday|mon|tuesday|tues|tue|wednesday|weds|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat|sunday|sun"

    // 1. Recurrence patterns
    private val recurrenceEveryNRegex = Regex(
        """(?i)(?<!\w)every\s+(\d+)\s*(hours?|hrs?|h|days?|d|weeks?|wks?|w|months?|mos?|years?|yrs?)(?!\w)"""
    )
    private val recurrenceWeekdayRegex = Regex(
        """(?i)(?<!\w)every\s+($weekdayNamesPattern)(?!\w)"""
    )
    private val recurrenceKeywordRegex = Regex(
        """(?i)(?<!\w)(?:every\s+(?:day|weekday|weekdays|weekend|weekends|week|month|year|hour|morning|evening|night)|daily|weekdays|weekly|monthly|yearly|annually|hourly)(?!\w)"""
    )

    // 2. Relative duration ("in 30 mins", "in 1h 30m", "in 2 hours", "in 3 days", "in half an hour")
    private val relativeCompoundRegex = Regex(
        """(?i)(?<!\w)in\s+(\d+)\s*(?:hours?|hrs?|h)\s*(?:and\s+)?(\d+)\s*(?:minutes?|mins?|m)(?!\w)"""
    )
    private val relativeHalfHourRegex = Regex(
        """(?i)(?<!\w)in\s+(?:half\s+an?\s+hour|an?\s+hour)(?!\w)"""
    )
    private val relativeSingleRegex = Regex(
        """(?i)(?<!\w)in\s+(\d+(?:\.\d+)?)\s*(minutes?|mins?|min|m|hours?|hrs?|hr|h|days?|d|weeks?|wks?|wk|w|months?|mos?)(?!\w)"""
    )

    // 3. Explicit calendar dates
    private val isoDateRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?(\d{4})-(\d{1,2})-(\d{1,2})(?!\w)"""
    )
    private val slashDateRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?(\d{1,2})[/-](\d{1,2})(?:[/-](\d{2,4}))?(?!\w)"""
    )
    private val monthDayRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?($monthNamesPattern)\.?\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(\d{4}))?(?!\w)"""
    )
    private val dayMonthRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+(?:of\s+)?($monthNamesPattern)\.?(?:,?\s+(\d{4}))?(?!\w)"""
    )
    private val ordinalNextMonthRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?(?:the\s+)?(\d{1,2})(?:st|nd|rd|th)\s+of\s+(this|next)\s+month(?!\w)"""
    )
    private val ordinalOnlyRegex = Regex(
        """(?i)(?<!\w)(?:on|by|for)\s+(?:the\s+)?(\d{1,2})(?:st|nd|rd|th)(?!\w)"""
    )

    // 4. Relative day keywords
    private val dayAfterTomorrowRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?day\s+after\s+tomorrow(?!\w)"""
    )
    private val relativeDayKeywordRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?(today|tomorrow|tmrw|tmr|tonight|next\s+week|next\s+month|this\s+weekend|next\s+weekend)(?!\w)"""
    )
    private val weekdayDateRegex = Regex(
        """(?i)(?<!\w)(?:(?:on|by|for|before|until)\s+)?(?:(this|next)\s+)?($weekdayNamesPattern)(?!\w)"""
    )

    // 5. Explicit times
    private val time12HourRegex = Regex(
        """(?i)(?<!\w)(?:(?:at|by|around)\s+|@\s*)?(\d{1,2})(?:[:.](\d{2}))?\s*(a\.?m\.?|p\.?m\.?)(?!\w)"""
    )
    private val time24HourRegex = Regex(
        """(?i)(?<!\w)(?:(?:at|by|around)\s+|@\s*)?([01]?\d|2[0-3]):([0-5]\d)(?!\s*(?:a\.?m\.?|p\.?m\.?))(?!\w)"""
    )
    private val timeOclockRegex = Regex(
        """(?i)(?<!\w)(?:(?:at|by|around)\s+|@\s*)?(\d{1,2})\s*o'?clock(?!\w)"""
    )
    private val timeAtBareHourRegex = Regex(
        """(?i)(?<!\w)(?:(?:at|around)\s+|@\s*)(\d{1,2})(?!\s*(?:am|pm|a\.m\.|p\.m\.|:|\.|/|-|st|nd|rd|th|%|mins?|minutes?|hrs?|hours?|days?|weeks?|months?))(?!\w)"""
    )
    private val namedTimeRegex = Regex(
        """(?i)(?<!\w)(?:(?:at|by|in\s+the|this)\s+)?(noon|midday|midnight|morning|afternoon|evening|night|eod|end\s+of\s+day)(?!\w)"""
    )

    fun parse(
        input: String,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        locale: Locale = Locale.getDefault()
    ): ParsedTaskInput {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ParsedTaskInput(
                rawInput = input,
                cleanTitle = "",
                dueDateTime = null,
                hasExplicitDate = false,
                hasExplicitTime = false,
                recurrence = RecurrenceRule(),
                matchedRanges = emptyList()
            )
        }

        val occupied = BooleanArray(input.length)
        val matchedRanges = mutableListOf<IntRange>()

        fun isAvailable(range: IntRange): Boolean {
            for (i in range) {
                if (i in occupied.indices && occupied[i]) return false
            }
            return true
        }

        fun claim(range: IntRange) {
            matchedRanges.add(range)
            for (i in range) {
                if (i in occupied.indices) occupied[i] = true
            }
        }

        var recurrence = RecurrenceRule()
        var parsedDate: LocalDate? = null
        var parsedTime: LocalTime? = null
        var relativeDateTime: LocalDateTime? = null
        var hasExplicitDate = false
        var hasExplicitTime = false

        // --- Step A: Recurrence ---
        recurrenceEveryNRegex.find(input)?.let { m ->
            if (isAvailable(m.range)) {
                val n = m.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val unit = m.groupValues[2].lowercase(Locale.ROOT)
                val type = when {
                    unit.startsWith("h") -> RecurrenceType.HOURLY
                    unit.startsWith("d") -> RecurrenceType.DAILY
                    unit.startsWith("w") -> RecurrenceType.WEEKLY
                    unit.startsWith("mo") -> RecurrenceType.MONTHLY
                    unit.startsWith("y") -> RecurrenceType.YEARLY
                    else -> RecurrenceType.DAILY
                }
                recurrence = RecurrenceRule(type, n)
                claim(m.range)
            }
        }

        if (!recurrence.isRecurring) {
            recurrenceWeekdayRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val dow = dayOfWeekMap[m.groupValues[1].lowercase(Locale.ROOT)]
                    if (dow != null) {
                        recurrence = RecurrenceRule(RecurrenceType.WEEKLY, 1)
                        parsedDate = resolveWeekday(now.toLocalDate(), dow, modifier = null)
                        hasExplicitDate = true
                        claim(m.range)
                    }
                }
            }
        }

        if (!recurrence.isRecurring) {
            recurrenceKeywordRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val text = m.value.lowercase(Locale.ROOT)
                    recurrence = when {
                        text.contains("weekday") -> RecurrenceRule(RecurrenceType.WEEKDAYS)
                        text.contains("weekend") -> RecurrenceRule(RecurrenceType.WEEKENDS)
                        text.contains("hour") -> RecurrenceRule(RecurrenceType.HOURLY)
                        text.contains("week") -> RecurrenceRule(RecurrenceType.WEEKLY)
                        text.contains("month") -> RecurrenceRule(RecurrenceType.MONTHLY)
                        text.contains("year") || text.contains("annual") -> RecurrenceRule(RecurrenceType.YEARLY)
                        else -> RecurrenceRule(RecurrenceType.DAILY)
                    }
                    when {
                        text.contains("morning") -> {
                            parsedTime = LocalTime.of(9, 0)
                            hasExplicitTime = true
                        }
                        text.contains("evening") -> {
                            parsedTime = LocalTime.of(18, 0)
                            hasExplicitTime = true
                        }
                        text.contains("night") -> {
                            parsedTime = LocalTime.of(21, 0)
                            hasExplicitTime = true
                        }
                    }
                    claim(m.range)
                }
            }
        }

        // --- Step B: Relative duration ("in 30 mins", "in 2 hours", "in 1h 30m") ---
        relativeCompoundRegex.find(input)?.let { m ->
            if (isAvailable(m.range)) {
                val hours = m.groupValues[1].toLongOrNull() ?: 0L
                val mins = m.groupValues[2].toLongOrNull() ?: 0L
                relativeDateTime = now.plusHours(hours).plusMinutes(mins).withSecond(0).withNano(0)
                hasExplicitDate = true
                hasExplicitTime = true
                claim(m.range)
            }
        }

        if (relativeDateTime == null) {
            relativeHalfHourRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val lower = m.value.lowercase(Locale.ROOT)
                    val mins = if (lower.contains("half")) 30L else 60L
                    relativeDateTime = now.plusMinutes(mins).withSecond(0).withNano(0)
                    hasExplicitDate = true
                    hasExplicitTime = true
                    claim(m.range)
                }
            }
        }

        if (relativeDateTime == null) {
            relativeSingleRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val amount = m.groupValues[1].toDoubleOrNull()
                    val unit = m.groupValues[2].lowercase(Locale.ROOT)
                    if (amount != null && amount > 0) {
                        val dt = when {
                            unit == "m" || unit.startsWith("min") -> {
                                hasExplicitTime = true
                                now.plusMinutes(Math.round(amount))
                            }
                            unit == "h" || unit.startsWith("hr") || unit.startsWith("hour") -> {
                                hasExplicitTime = true
                                now.plusMinutes(Math.round(amount * 60.0))
                            }
                            unit == "d" || unit.startsWith("day") -> {
                                parsedDate = now.toLocalDate().plusDays(Math.round(amount))
                                hasExplicitDate = true
                                null
                            }
                            unit == "w" || unit.startsWith("wk") || unit.startsWith("week") -> {
                                parsedDate = now.toLocalDate().plusWeeks(Math.round(amount))
                                hasExplicitDate = true
                                null
                            }
                            unit.startsWith("mo") -> {
                                parsedDate = now.toLocalDate().plusMonths(Math.round(amount))
                                hasExplicitDate = true
                                null
                            }
                            else -> null
                        }
                        if (dt != null) {
                            relativeDateTime = dt.withSecond(0).withNano(0)
                            hasExplicitDate = true
                            claim(m.range)
                        } else if (parsedDate != null) {
                            claim(m.range)
                        }
                    }
                }
            }
        }

        // --- Step C: Explicit Dates ---
        if (relativeDateTime == null && parsedDate == null) {
            isoDateRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val y = m.groupValues[1].toIntOrNull()
                    val mo = m.groupValues[2].toIntOrNull()
                    val d = m.groupValues[3].toIntOrNull()
                    val date = safeLocalDate(y, mo, d)
                    if (date != null) {
                        parsedDate = date
                        hasExplicitDate = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            monthDayRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val month = monthMap[m.groupValues[1].lowercase(Locale.ROOT)]
                    val day = m.groupValues[2].toIntOrNull()
                    val explicitYear = m.groupValues[3].toIntOrNull()
                    if (month != null && day != null) {
                        val date = resolveMonthDay(now.toLocalDate(), month, day, explicitYear)
                        if (date != null) {
                            parsedDate = date
                            hasExplicitDate = true
                            claim(m.range)
                        }
                    }
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            dayMonthRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val day = m.groupValues[1].toIntOrNull()
                    val month = monthMap[m.groupValues[2].lowercase(Locale.ROOT)]
                    val explicitYear = m.groupValues[3].toIntOrNull()
                    if (month != null && day != null) {
                        val date = resolveMonthDay(now.toLocalDate(), month, day, explicitYear)
                        if (date != null) {
                            parsedDate = date
                            hasExplicitDate = true
                            claim(m.range)
                        }
                    }
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            slashDateRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val first = m.groupValues[1].toIntOrNull()
                    val second = m.groupValues[2].toIntOrNull()
                    val yearRaw = m.groupValues[3].toIntOrNull()
                    val explicitYear = yearRaw?.let { if (it < 100) 2000 + it else it }
                    val date = resolveNumericSlashDate(now.toLocalDate(), first, second, explicitYear, locale)
                    if (date != null) {
                        parsedDate = date
                        hasExplicitDate = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            ordinalNextMonthRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val day = m.groupValues[1].toIntOrNull()
                    val which = m.groupValues[2].lowercase(Locale.ROOT)
                    if (day != null && day in 1..31) {
                        val baseMonth = if (which == "next") {
                            now.toLocalDate().plusMonths(1)
                        } else {
                            now.toLocalDate()
                        }
                        val clampedDay = day.coerceAtMost(baseMonth.lengthOfMonth())
                        parsedDate = baseMonth.withDayOfMonth(clampedDay)
                        hasExplicitDate = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            ordinalOnlyRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val day = m.groupValues[1].toIntOrNull()
                    if (day != null && day in 1..31) {
                        val today = now.toLocalDate()
                        val thisMonthCandidate = today.withDayOfMonth(day.coerceAtMost(today.lengthOfMonth()))
                        parsedDate = if (!thisMonthCandidate.isBefore(today)) {
                            thisMonthCandidate
                        } else {
                            val nextMonth = today.plusMonths(1)
                            nextMonth.withDayOfMonth(day.coerceAtMost(nextMonth.lengthOfMonth()))
                        }
                        hasExplicitDate = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            dayAfterTomorrowRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    parsedDate = now.toLocalDate().plusDays(2)
                    hasExplicitDate = true
                    claim(m.range)
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            relativeDayKeywordRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val kw = m.groupValues[1].lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
                    val today = now.toLocalDate()
                    when (kw) {
                        "today" -> {
                            parsedDate = today
                            hasExplicitDate = true
                        }
                        "tomorrow", "tmrw", "tmr" -> {
                            parsedDate = today.plusDays(1)
                            hasExplicitDate = true
                        }
                        "tonight" -> {
                            parsedDate = today
                            hasExplicitDate = true
                            if (parsedTime == null) {
                                parsedTime = LocalTime.of(20, 0)
                                hasExplicitTime = true
                            }
                        }
                        "next week" -> {
                            parsedDate = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                            hasExplicitDate = true
                        }
                        "next month" -> {
                            parsedDate = today.plusMonths(1).withDayOfMonth(1)
                            hasExplicitDate = true
                        }
                        "this weekend" -> {
                            parsedDate = if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) {
                                today
                            } else {
                                today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
                            }
                            hasExplicitDate = true
                        }
                        "next weekend" -> {
                            parsedDate = today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY)).plusWeeks(1)
                            hasExplicitDate = true
                        }
                    }
                    claim(m.range)
                }
            }
        }

        if (relativeDateTime == null && parsedDate == null) {
            weekdayDateRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val modifier = m.groupValues[1].lowercase(Locale.ROOT).ifBlank { null }
                    val dow = dayOfWeekMap[m.groupValues[2].lowercase(Locale.ROOT)]
                    if (dow != null) {
                        parsedDate = resolveWeekday(now.toLocalDate(), dow, modifier)
                        hasExplicitDate = true
                        claim(m.range)
                    }
                }
            }
        }

        // --- Step D: Explicit Times ---
        if (relativeDateTime == null) {
            time12HourRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val hRaw = m.groupValues[1].toIntOrNull()
                    val min = m.groupValues[2].toIntOrNull() ?: 0
                    val mer = m.groupValues[3].lowercase(Locale.ROOT).replace(".", "")
                    if (hRaw != null && hRaw in 1..12 && min in 0..59) {
                        val h24 = when {
                            mer == "am" && hRaw == 12 -> 0
                            mer == "am" -> hRaw
                            mer == "pm" && hRaw == 12 -> 12
                            else -> hRaw + 12
                        }
                        parsedTime = LocalTime.of(h24, min)
                        hasExplicitTime = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && !hasExplicitTime) {
            time24HourRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val h = m.groupValues[1].toIntOrNull()
                    val min = m.groupValues[2].toIntOrNull()
                    if (h != null && min != null && h in 0..23 && min in 0..59) {
                        parsedTime = LocalTime.of(h, min)
                        hasExplicitTime = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && !hasExplicitTime) {
            timeOclockRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val h = m.groupValues[1].toIntOrNull()
                    if (h != null && h in 1..12) {
                        parsedTime = resolveAmbiguousHour(h, parsedDate, now)
                        hasExplicitTime = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && !hasExplicitTime) {
            timeAtBareHourRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val h = m.groupValues[1].toIntOrNull()
                    if (h != null && h in 0..23) {
                        parsedTime = if (h in 13..23 || h == 0) {
                            LocalTime.of(h, 0)
                        } else {
                            resolveAmbiguousHour(h, parsedDate, now)
                        }
                        hasExplicitTime = true
                        claim(m.range)
                    }
                }
            }
        }

        if (relativeDateTime == null && !hasExplicitTime) {
            namedTimeRegex.find(input)?.let { m ->
                if (isAvailable(m.range)) {
                    val kw = m.groupValues[1].lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
                    parsedTime = when (kw) {
                        "noon", "midday" -> LocalTime.of(12, 0)
                        "midnight" -> LocalTime.of(0, 0)
                        "morning" -> LocalTime.of(9, 0)
                        "afternoon" -> LocalTime.of(14, 0)
                        "evening" -> LocalTime.of(18, 0)
                        "night" -> LocalTime.of(21, 0)
                        "eod", "end of day" -> LocalTime.of(17, 0)
                        else -> null
                    }
                    if (parsedTime != null) {
                        hasExplicitTime = true
                        claim(m.range)
                    }
                }
            }
        }

        // --- Step E: Assemble final LocalDateTime ---
        val finalDateTime: LocalDateTime? = when {
            relativeDateTime != null -> relativeDateTime
            parsedDate != null && parsedTime != null -> {
                var candidate = LocalDateTime.of(parsedDate, parsedTime)
                // If the user said a weekday without "this"/"next" and it resolved to today,
                // but the chosen time already passed today, move to next week's occurrence.
                if (candidate.isBefore(now) && parsedDate == now.toLocalDate()) {
                    // Keep today if they explicitly wrote "today", otherwise if only time or weekday collided:
                    val explicitlySaidToday = input.contains(Regex("(?i)\\btoday\\b"))
                    if (!explicitlySaidToday && !input.contains(Regex("(?i)\\btonight\\b"))) {
                        candidate = candidate.plusDays(1)
                    }
                }
                candidate
            }
            parsedDate != null -> {
                val defaultTime = LocalTime.of(defaultReminderHour.coerceIn(0, 23), 0)
                val candidate = LocalDateTime.of(parsedDate, defaultTime)
                if (parsedDate == now.toLocalDate() && candidate.isBefore(now)) {
                    // For "today" when default 9am already passed, schedule 1 hour from now (rounded up to next 5 min)
                    now.plusHours(1).withMinute((now.minute / 5) * 5).withSecond(0).withNano(0)
                } else {
                    candidate
                }
            }
            parsedTime != null -> {
                val todayCandidate = LocalDateTime.of(now.toLocalDate(), parsedTime)
                if (todayCandidate.isAfter(now)) {
                    todayCandidate
                } else {
                    todayCandidate.plusDays(1)
                }
            }
            recurrence.isRecurring -> {
                val defaultTime = LocalTime.of(defaultReminderHour.coerceIn(0, 23), 0)
                val baseDate = when (recurrence.type) {
                    RecurrenceType.WEEKDAYS -> {
                        var d = now.toLocalDate()
                        if (LocalDateTime.of(d, defaultTime).isBefore(now)) d = d.plusDays(1)
                        while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) {
                            d = d.plusDays(1)
                        }
                        d
                    }
                    RecurrenceType.WEEKENDS -> {
                        var d = now.toLocalDate()
                        if (LocalDateTime.of(d, defaultTime).isBefore(now)) d = d.plusDays(1)
                        while (d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY) {
                            d = d.plusDays(1)
                        }
                        d
                    }
                    else -> {
                        val todayCandidate = LocalDateTime.of(now.toLocalDate(), defaultTime)
                        if (todayCandidate.isAfter(now)) now.toLocalDate() else now.toLocalDate().plusDays(1)
                    }
                }
                LocalDateTime.of(baseDate, defaultTime)
            }
            else -> null
        }

        // If recurrence is WEEKDAYS / WEEKENDS and explicit time was set without explicit date, align date
        val adjustedDateTime = if (finalDateTime != null && !hasExplicitDate && recurrence.isRecurring) {
            when (recurrence.type) {
                RecurrenceType.WEEKDAYS -> {
                    var dt: LocalDateTime = finalDateTime
                    while (dt.dayOfWeek == DayOfWeek.SATURDAY || dt.dayOfWeek == DayOfWeek.SUNDAY) {
                        dt = dt.plusDays(1)
                    }
                    dt
                }
                RecurrenceType.WEEKENDS -> {
                    var dt: LocalDateTime = finalDateTime
                    while (dt.dayOfWeek != DayOfWeek.SATURDAY && dt.dayOfWeek != DayOfWeek.SUNDAY) {
                        dt = dt.plusDays(1)
                    }
                    dt
                }
                else -> finalDateTime
            }
        } else {
            finalDateTime
        }

        val sortedRanges = mergeRanges(matchedRanges)
        val cleanTitle = extractCleanTitle(input, sortedRanges)

        return ParsedTaskInput(
            rawInput = input,
            cleanTitle = cleanTitle,
            dueDateTime = adjustedDateTime,
            hasExplicitDate = hasExplicitDate,
            hasExplicitTime = hasExplicitTime,
            recurrence = recurrence,
            matchedRanges = sortedRanges
        )
    }

    private fun resolveWeekday(today: LocalDate, target: DayOfWeek, modifier: String?): LocalDate {
        return when (modifier) {
            "next" -> {
                val upcoming = today.with(TemporalAdjusters.next(target))
                // If target is already later this week (within 6 days), "next <day>" typically means +7 days
                // unless today is Saturday/Sunday looking at Monday. Keep upcoming + 7 if < 4 days away or same week.
                val daysUntil = java.time.temporal.ChronoUnit.DAYS.between(today, upcoming)
                if (daysUntil <= 6 && target.value > today.dayOfWeek.value) {
                    upcoming.plusWeeks(1)
                } else {
                    upcoming
                }
            }
            "this" -> today.with(TemporalAdjusters.nextOrSame(target))
            else -> {
                if (today.dayOfWeek == target) {
                    today.plusWeeks(1)
                } else {
                    today.with(TemporalAdjusters.next(target))
                }
            }
        }
    }

    private fun resolveMonthDay(
        today: LocalDate,
        month: Month,
        day: Int,
        explicitYear: Int?
    ): LocalDate? {
        if (explicitYear != null) {
            return safeLocalDate(explicitYear, month.value, day)
        }
        val thisYear = safeLocalDate(today.year, month.value, day)
        if (thisYear != null) {
            return if (!thisYear.isBefore(today)) {
                thisYear
            } else {
                safeLocalDate(today.year + 1, month.value, day)
            }
        }
        // Handle Feb 29 on a non-leap year by jumping to next valid leap year
        for (offset in 1..4) {
            safeLocalDate(today.year + offset, month.value, day)?.let { return it }
        }
        return null
    }

    private fun resolveNumericSlashDate(
        today: LocalDate,
        first: Int?,
        second: Int?,
        explicitYear: Int?,
        locale: Locale
    ): LocalDate? {
        if (first == null || second == null) return null
        val preferMonthFirst = locale.country.equals("US", ignoreCase = true)
        val (month, day) = when {
            first > 12 && second in 1..12 -> second to first
            second > 12 && first in 1..12 -> first to second
            preferMonthFirst -> first to second
            else -> second to first
        }
        if (month !in 1..12 || day !in 1..31) return null
        return resolveMonthDay(today, Month.of(month), day, explicitYear)
    }

    private fun resolveAmbiguousHour(hour: Int, parsedDate: LocalDate?, now: LocalDateTime): LocalTime {
        if (hour == 12) return LocalTime.of(12, 0)
        if (hour in 1..6) return LocalTime.of(hour + 12, 0) // 1..6 -> 1pm..6pm
        // 7..11: if no future date is set and AM already passed today while PM hasn't, pick PM
        if (parsedDate == null || parsedDate == now.toLocalDate()) {
            val am = LocalTime.of(hour, 0)
            val pm = LocalTime.of(hour + 12, 0)
            if (!am.isAfter(now.toLocalTime()) && pm.isAfter(now.toLocalTime())) {
                return pm
            }
        }
        return LocalTime.of(hour, 0)
    }

    private fun safeLocalDate(year: Int?, month: Int?, day: Int?): LocalDate? {
        if (year == null || month == null || day == null) return null
        return try {
            LocalDate.of(year, month, day)
        } catch (_: Exception) {
            null
        }
    }

    private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        var current = sorted[0]
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.first <= current.last + 1) {
                current = current.first..maxOf(current.last, next.last)
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    private fun extractCleanTitle(input: String, ranges: List<IntRange>): String {
        if (ranges.isEmpty()) return smartCapitalize(input.trim())
        val sb = StringBuilder()
        var cursor = 0
        for (range in ranges) {
            if (range.first > cursor) {
                sb.append(input.substring(cursor, range.first))
            }
            sb.append(' ')
            cursor = (range.last + 1).coerceAtMost(input.length)
        }
        if (cursor < input.length) {
            sb.append(input.substring(cursor))
        }
        var cleaned = sb.toString()
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim(',', '-', '–', '—', ':', ';', '@')
            .trim()

        // Strip trailing dangling connectors left behind when a time phrase was stripped
        cleaned = cleaned.replace(Regex("""(?i)\s+(?:at|on|by|@)$"""), "").trim()
        // Strip leading dangling connectors if date was at the start (e.g. "tomorrow at 7am - buy gift")
        cleaned = cleaned.replace(Regex("""^[-–—:,;]\s*"""), "").trim()

        return smartCapitalize(cleaned)
    }

    private fun smartCapitalize(text: String): String {
        if (text.isEmpty()) return text
        val first = text[0]
        if (!first.isLowerCase()) return text
        // Preserve camelCase brands like "iPhone" or "eBay"
        if (text.length >= 2 && text[1].isUpperCase()) return text
        return first.uppercaseChar() + text.substring(1)
    }
}
