package com.taskline.app.parser

import com.taskline.app.model.RecurrenceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

class NaturalDateParserTest {

    // Fixed reference point: Tuesday, Dec 22, 2026 at 14:00 (2:00 PM)
    private val now = LocalDateTime.of(2026, 12, 22, 14, 0)
    private val auLocale = Locale("en", "AU")
    private val usLocale = Locale.US

    @Test
    fun parsesExamplePromptTomorrow7am() {
        val res = NaturalDateParser.parse("buy gift for mum tomorrow 7am", now, locale = auLocale)
        assertEquals("Buy gift for mum", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 23, 7, 0), res.dueDateTime)
        assertTrue(res.hasExplicitDate)
        assertTrue(res.hasExplicitTime)
        assertFalse(res.recurrence.isRecurring)
    }

    @Test
    fun parsesDateAtStartOfLine() {
        val res = NaturalDateParser.parse("tomorrow at 7am buy gift for mum", now, locale = auLocale)
        assertEquals("Buy gift for mum", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 23, 7, 0), res.dueDateTime)
    }

    @Test
    fun parsesWeekdayAnd12HourTime() {
        val res = NaturalDateParser.parse("call dentist on Friday at 2:30pm", now, locale = auLocale)
        assertEquals("Call dentist", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 25, 14, 30), res.dueDateTime)
    }

    @Test
    fun parsesRelativeMinutes() {
        val res = NaturalDateParser.parse("take meds in 30 mins", now, locale = auLocale)
        assertEquals("Take meds", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 22, 14, 30), res.dueDateTime)
    }

    @Test
    fun parsesRelativeCompoundHoursAndMinutes() {
        val res = NaturalDateParser.parse("check oven in 1 hour 30 mins", now, locale = auLocale)
        assertEquals("Check oven", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 22, 15, 30), res.dueDateTime)
    }

    @Test
    fun parsesRelativeHalfAnHour() {
        val res = NaturalDateParser.parse("call taxi in half an hour", now, locale = auLocale)
        assertEquals("Call taxi", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 22, 14, 30), res.dueDateTime)
    }

    @Test
    fun doesNotConfuseDurationInTitleWithoutIn() {
        val res = NaturalDateParser.parse("30 min run tomorrow 6:30am", now, locale = auLocale)
        assertEquals("30 min run", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 23, 6, 30), res.dueDateTime)
    }

    @Test
    fun rollsOverPastTimeToTomorrow() {
        // now is 14:00, so "9am" with no date rolls over to tomorrow 09:00
        val res = NaturalDateParser.parse("send invoice 9am", now, locale = auLocale)
        assertEquals("Send invoice", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 23, 9, 0), res.dueDateTime)
    }

    @Test
    fun keepsFutureTimeToday() {
        // now is 14:00, so "5pm" stays today 17:00
        val res = NaturalDateParser.parse("pick up groceries 5pm", now, locale = auLocale)
        assertEquals("Pick up groceries", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 22, 17, 0), res.dueDateTime)
    }

    @Test
    fun parsesSlashDateInAuLocaleAnd24HourTime() {
        val res = NaturalDateParser.parse("flight check-in 25/12 14:30", now, locale = auLocale)
        assertEquals("Flight check-in", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 25, 14, 30), res.dueDateTime)
    }

    @Test
    fun parsesAmbiguousSlashDateByLocale() {
        val au = NaturalDateParser.parse("meeting 05/01 10am", now, locale = auLocale)
        assertEquals(LocalDateTime.of(2027, 1, 5, 10, 0), au.dueDateTime)

        val us = NaturalDateParser.parse("meeting 05/01 10am", now, locale = usLocale)
        assertEquals(LocalDateTime.of(2027, 5, 1, 10, 0), us.dueDateTime)
    }

    @Test
    fun parsesMonthNameAndDay() {
        val res = NaturalDateParser.parse("dinner with Alex Jan 15 at 7pm", now, locale = auLocale)
        assertEquals("Dinner with Alex", res.cleanTitle)
        assertEquals(LocalDateTime.of(2027, 1, 15, 19, 0), res.dueDateTime)
    }

    @Test
    fun parsesDayBeforeMonthName() {
        val res = NaturalDateParser.parse("submit tax return 15th Jan 9am", now, locale = auLocale)
        assertEquals("Submit tax return", res.cleanTitle)
        assertEquals(LocalDateTime.of(2027, 1, 15, 9, 0), res.dueDateTime)
    }

    @Test
    fun parsesIsoDate() {
        val res = NaturalDateParser.parse("renew passport on 2027-03-10", now, locale = auLocale)
        assertEquals("Renew passport", res.cleanTitle)
        assertEquals(LocalDateTime.of(2027, 3, 10, 9, 0), res.dueDateTime)
    }

    @Test
    fun parsesOrdinalNextMonth() {
        val res = NaturalDateParser.parse("pay rent 1st of next month 10am", now, locale = auLocale)
        assertEquals("Pay rent", res.cleanTitle)
        assertEquals(LocalDateTime.of(2027, 1, 1, 10, 0), res.dueDateTime)
    }

    @Test
    fun parsesTonight() {
        val res = NaturalDateParser.parse("walk the dog tonight", now, locale = auLocale)
        assertEquals("Walk the dog", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 22, 20, 0), res.dueDateTime)
    }

    @Test
    fun parsesEndOfDay() {
        val res = NaturalDateParser.parse("email Sarah eod", now, locale = auLocale)
        assertEquals("Email Sarah", res.cleanTitle)
        assertEquals(LocalDateTime.of(2026, 12, 22, 17, 0), res.dueDateTime)
    }

    @Test
    fun parsesRecurringWeekdays() {
        val res = NaturalDateParser.parse("standup every weekday 9:30am", now, locale = auLocale)
        assertEquals("Standup", res.cleanTitle)
        assertEquals(RecurrenceType.WEEKDAYS, res.recurrence.type)
        assertEquals(LocalDateTime.of(2026, 12, 23, 9, 30), res.dueDateTime)
    }

    @Test
    fun parsesRecurringEveryNDays() {
        val res = NaturalDateParser.parse("water plants every 3 days at 8am", now, locale = auLocale)
        assertEquals("Water plants", res.cleanTitle)
        assertEquals(RecurrenceType.DAILY, res.recurrence.type)
        assertEquals(3, res.recurrence.interval)
        assertEquals(LocalDateTime.of(2026, 12, 23, 8, 0), res.dueDateTime)
    }

    @Test
    fun parsesRecurringSpecificWeekday() {
        val res = NaturalDateParser.parse("gym every monday 6pm", now, locale = auLocale)
        assertEquals("Gym", res.cleanTitle)
        assertEquals(RecurrenceType.WEEKLY, res.recurrence.type)
        assertEquals(LocalDateTime.of(2026, 12, 28, 18, 0), res.dueDateTime)
    }

    @Test
    fun preservesPlainTaskWithoutDate() {
        val res = NaturalDateParser.parse("buy milk and eggs", now, locale = auLocale)
        assertEquals("Buy milk and eggs", res.cleanTitle)
        assertNull(res.dueDateTime)
        assertFalse(res.hasExplicitDate)
        assertFalse(res.hasExplicitTime)
        assertTrue(res.matchedRanges.isEmpty())
    }

    @Test
    fun preservesCamelCaseBrandName() {
        val res = NaturalDateParser.parse("iPhone backup tomorrow 8pm", now, locale = auLocale)
        assertEquals("iPhone backup", res.cleanTitle)
        assertNotNull(res.dueDateTime)
    }
}
