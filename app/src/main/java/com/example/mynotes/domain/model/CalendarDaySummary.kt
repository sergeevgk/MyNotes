package com.example.mynotes.domain.model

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
    val hasLoggedData: Boolean = false,
    val cycleDay: Int? = null,
    val statusDots: List<StatusDotTone> = emptyList(),
    val mood: String? = null,
    val energyLevel: String? = null,
    val sleepQuality: String? = null,
    val symptoms: List<String> = emptyList(),
    val freeformNote: String? = null,
    val hasWellness: Boolean = false,
    val hasMood: Boolean = false,
    val hasSymptoms: Boolean = false,
    val hasFreeformNote: Boolean = false
)
