package com.example.myfoodtracker.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class PeriodSpan(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val isConfirmed: Boolean = true
) {
    init {
        require(!endDate.isBefore(startDate)) {
            "PeriodSpan endDate ($endDate) must not be before startDate ($startDate)"
        }
    }

    /** Inclusive day count of this span (e.g. start == end -> 1 day). */
    val durationDays: Int
        get() = ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1

    fun contains(date: LocalDate): Boolean =
        !date.isBefore(startDate) && !date.isAfter(endDate)
}
