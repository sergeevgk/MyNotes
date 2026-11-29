package com.example.myfoodtracker.domain.model

import java.time.LocalDate

data class PeriodSpan(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val isConfirmed: Boolean = true
) {
    fun contains(date: LocalDate): Boolean =
        !date.isBefore(startDate) && !date.isAfter(endDate)
}
