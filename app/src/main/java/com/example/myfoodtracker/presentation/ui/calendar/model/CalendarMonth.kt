package com.example.myfoodtracker.presentation.ui.calendar.model

import java.time.YearMonth

/**
 * UI representation of a single month page in the calendar pager.
 */
data class CalendarMonth(
    val yearMonth: YearMonth,
    val headerTitle: String,
    val weekdayHeaders: List<String>,
    val days: List<CalendarDay>
)
