package com.example.myfoodtracker.presentation.ui.calendar

import com.example.myfoodtracker.presentation.ui.calendar.model.CalendarDay
import com.example.myfoodtracker.presentation.ui.calendar.model.CalendarMonth
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Pure Kotlin helper for building 7-column localized monthly calendar grids.
 */
object CalendarMonthHelper {

    private const val HEADER_PATTERN = "LLLL yyyy"

    fun getFirstDayOfWeek(locale: Locale = Locale.getDefault()): DayOfWeek =
        WeekFields.of(locale).firstDayOfWeek

    fun getWeekdayHeaders(locale: Locale = Locale.getDefault()): List<String> {
        val firstDay = getFirstDayOfWeek(locale)
        return (0 until 7).map { offset ->
            firstDay.plus(offset.toLong()).getDisplayName(TextStyle.NARROW, locale)
        }
    }

    fun getWeekdayContentDescriptions(locale: Locale = Locale.getDefault()): List<String> {
        val firstDay = getFirstDayOfWeek(locale)
        return (0 until 7).map { offset ->
            firstDay.plus(offset.toLong()).getDisplayName(TextStyle.FULL, locale)
        }
    }

    fun formatMonthHeader(
        yearMonth: YearMonth,
        locale: Locale = Locale.getDefault()
    ): String {
        val formatted = yearMonth.format(DateTimeFormatter.ofPattern(HEADER_PATTERN, locale))
        return formatted.replaceFirstChar { char ->
            if (char.isLowerCase()) char.titlecase(locale) else char.toString()
        }
    }

    fun buildMonthDays(
        yearMonth: YearMonth,
        locale: Locale = Locale.getDefault(),
        today: LocalDate = LocalDate.now()
    ): List<CalendarDay> {
        val firstDayOfWeek = getFirstDayOfWeek(locale)
        val firstDayOfMonth = yearMonth.atDay(1)
        val leadingOffset = (firstDayOfMonth.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val daysInMonth = yearMonth.lengthOfMonth()
        val totalBeforeTrailing = leadingOffset + daysInMonth
        val trailingOffset = (7 - (totalBeforeTrailing % 7)) % 7
        val totalCells = totalBeforeTrailing + trailingOffset

        val descriptionFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
        val startDate = firstDayOfMonth.minusDays(leadingOffset.toLong())

        return (0 until totalCells).map { index ->
            val date = startDate.plusDays(index.toLong())
            val isCurrentMonth = date.year == yearMonth.year && date.month == yearMonth.month
            val isToday = isCurrentMonth && date == today
            val contentDescription = date.format(descriptionFormatter)

            CalendarDay(
                date = date,
                dayNumber = date.dayOfMonth.toString(),
                isCurrentMonth = isCurrentMonth,
                isToday = isToday,
                contentDescription = contentDescription
            )
        }
    }

    fun buildMonth(
        yearMonth: YearMonth,
        locale: Locale = Locale.getDefault(),
        today: LocalDate = LocalDate.now()
    ): CalendarMonth = CalendarMonth(
        yearMonth = yearMonth,
        headerTitle = formatMonthHeader(yearMonth, locale),
        weekdayHeaders = getWeekdayHeaders(locale),
        days = buildMonthDays(yearMonth, locale, today)
    )
}
