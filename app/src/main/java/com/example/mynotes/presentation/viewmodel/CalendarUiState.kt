package com.example.mynotes.presentation.viewmodel

import com.example.mynotes.presentation.ui.calendar.model.CalendarMonth
import java.time.YearMonth

/**
 * UI state for the monthly calendar screen.
 */
data class CalendarUiState(
    val currentYearMonth: YearMonth,
    val monthHeaderTitle: String,
    val weekdayHeaders: List<String>,
    val weekdayContentDescriptions: List<String> = emptyList(),
    val monthData: CalendarMonth,
    val canNavigatePrev: Boolean = true,
    val canNavigateNext: Boolean = true,
    val hasAnyHistory: Boolean = false
)
