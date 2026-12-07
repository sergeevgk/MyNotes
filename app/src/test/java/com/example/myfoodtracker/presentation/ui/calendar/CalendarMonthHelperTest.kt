package com.example.myfoodtracker.presentation.ui.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class CalendarMonthHelperTest {

    @Test
    fun `getFirstDayOfWeek respects Germany Monday start and US Sunday start`() {
        assertEquals(DayOfWeek.MONDAY, CalendarMonthHelper.getFirstDayOfWeek(Locale.GERMANY))
        assertEquals(DayOfWeek.SUNDAY, CalendarMonthHelper.getFirstDayOfWeek(Locale.US))
    }

    @Test
    fun `getWeekdayHeaders returns 7 localized headers starting on firstDayOfWeek`() {
        val usHeaders = CalendarMonthHelper.getWeekdayHeaders(Locale.US)
        assertEquals(listOf("S", "M", "T", "W", "T", "F", "S"), usHeaders)

        val ukHeaders = CalendarMonthHelper.getWeekdayHeaders(Locale.UK)
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), ukHeaders)
    }

    @Test
    fun `getWeekdayContentDescriptions returns 7 full localized weekday names`() {
        val usDescriptions = CalendarMonthHelper.getWeekdayContentDescriptions(Locale.US)
        assertEquals(
            listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"),
            usDescriptions
        )

        val ukDescriptions = CalendarMonthHelper.getWeekdayContentDescriptions(Locale.UK)
        assertEquals(
            listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
            ukDescriptions
        )
    }

    @Test
    fun `buildMonthDays for 28-day February 2026 with Sunday start has exactly 4 rows (28 days)`() {
        // Feb 1, 2026 is Sunday; with US (Sunday start), 28 days fit in 4 rows (28 items).
        val feb2026 = YearMonth.of(2026, 2)
        val days = CalendarMonthHelper.buildMonthDays(
            yearMonth = feb2026,
            locale = Locale.US,
            today = LocalDate.of(2026, 2, 15)
        )
        assertEquals(28, days.size)
        assertTrue(days.all { it.isCurrentMonth })
        assertEquals("1", days.first().dayNumber)
        assertEquals("28", days.last().dayNumber)
    }

    @Test
    fun `buildMonthDays for 31-day month spanning 6 rows has 42 days`() {
        // August 2026: Aug 1 is Saturday. With Monday start (Locale.UK):
        // Leading offset = 5 (Mon..Fri of July 27..31), 31 days + 5 = 36, trailing = 6 (Sep 1..6) -> 42 days.
        val aug2026 = YearMonth.of(2026, 8)
        val days = CalendarMonthHelper.buildMonthDays(
            yearMonth = aug2026,
            locale = Locale.UK,
            today = LocalDate.of(2026, 8, 10)
        )
        assertEquals(42, days.size)
        assertEquals(0, days.size % 7)
        assertFalse(days.first().isCurrentMonth)
        assertEquals(LocalDate.of(2026, 7, 27), days.first().date)
        assertTrue(days[5].isCurrentMonth)
        assertEquals("1", days[5].dayNumber)
        assertFalse(days.last().isCurrentMonth)
        assertEquals(LocalDate.of(2026, 9, 6), days.last().date)
    }

    @Test
    fun `buildMonthDays handles leap year February 2024`() {
        val feb2024 = YearMonth.of(2024, 2)
        val days = CalendarMonthHelper.buildMonthDays(
            yearMonth = feb2024,
            locale = Locale.UK,
            today = LocalDate.of(2024, 2, 29)
        )
        val currentMonthDays = days.filter { it.isCurrentMonth }
        assertEquals(29, currentMonthDays.size)
        assertEquals("29", currentMonthDays.last().dayNumber)
        assertTrue(currentMonthDays.last().isToday)
    }

    @Test
    fun `buildMonthDays marks today only in current month and formats localized descriptions`() {
        val nov2026 = YearMonth.of(2026, 11)
        val today = LocalDate.of(2026, 11, 15)
        val days = CalendarMonthHelper.buildMonthDays(
            yearMonth = nov2026,
            locale = Locale.US,
            today = today
        )

        val todayItem = days.first { it.date == today }
        assertTrue(todayItem.isToday)
        assertEquals("Sunday, November 15, 2026", todayItem.contentDescription)

        val otherDay = days.first { it.date == LocalDate.of(2026, 11, 16) }
        assertFalse(otherDay.isToday)
        assertEquals("Monday, November 16, 2026", otherDay.contentDescription)
    }

    @Test
    fun `buildMonthDays does not mark out-of-month filler cell as today`() {
        // Dec 2026 starts on Tuesday; in Locale.US (Sunday start), leading days include Nov 29 & Nov 30.
        val dec2026 = YearMonth.of(2026, 12)
        val todayInPrevMonth = LocalDate.of(2026, 11, 30)
        val days = CalendarMonthHelper.buildMonthDays(
            yearMonth = dec2026,
            locale = Locale.US,
            today = todayInPrevMonth
        )

        val fillerCell = days.first { it.date == todayInPrevMonth }
        assertFalse(fillerCell.isCurrentMonth)
        assertFalse(fillerCell.isToday)
    }

    @Test
    fun `buildMonth formats header title with LLLL yyyy`() {
        val month = CalendarMonthHelper.buildMonth(
            yearMonth = YearMonth.of(2026, 11),
            locale = Locale.US,
            today = LocalDate.of(2026, 11, 15)
        )
        assertEquals("November 2026", month.headerTitle)
        assertEquals(YearMonth.of(2026, 11), month.yearMonth)
        assertEquals(7, month.weekdayHeaders.size)
    }
}
