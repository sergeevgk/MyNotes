package com.example.myfoodtracker.domain.model

import java.time.LocalDate

/**
 * Pure domain summary of period span state and daily entry indicators for a single calendar date.
 */
data class CalendarDaySummary(
    val date: LocalDate,
    val isPeriodActive: Boolean = false,
    val isPeriodStart: Boolean = false,
    val isPeriodEnd: Boolean = false,
    val isPeriodConfirmed: Boolean = true,
    val periodFlow: FlowIntensity? = null,
    val statusDots: List<StatusDotCategory> = emptyList(),
    val hasWellness: Boolean = false,
    val hasMood: Boolean = false,
    val hasSymptoms: Boolean = false,
    val hasFreeformNote: Boolean = false
)
