package com.example.mynotes.presentation.viewmodel

import com.example.mynotes.presentation.ui.calendar.model.CalendarDay
import com.example.mynotes.presentation.ui.calendar.model.CalendarMonth
import java.time.LocalDate
import java.time.YearMonth

/**
 * Result of tapping a day cell on the monthly calendar grid.
 */
enum class DayTapAction {
    SELECT_INLINE,
    OPEN_SHEET
}

/**
 * UI state for the monthly calendar screen.
 */
data class CalendarUiState(
    val currentYearMonth: YearMonth,
    val monthHeaderTitle: String,
    val weekdayHeaders: List<String>,
    val weekdayContentDescriptions: List<String> = emptyList(),
    val monthData: CalendarMonth,
    val selectedDate: LocalDate,
    val selectedDaySummary: CalendarDay,
    val canNavigatePrev: Boolean = true,
    val canNavigateNext: Boolean = true,
    val hasAnyHistory: Boolean = false
)
