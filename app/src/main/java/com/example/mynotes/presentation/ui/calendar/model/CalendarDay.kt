package com.example.mynotes.presentation.ui.calendar.model

import com.example.mynotes.domain.model.FlowIntensity
import java.time.LocalDate

/**
 * UI representation of a single cell in the 7-column monthly calendar grid.
 */
data class CalendarDay(
    val date: LocalDate,
    val dayNumber: String,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean = false,
    val contentDescription: String,
    val periodPill: PeriodPillUiModel? = null,
    val periodFlow: FlowIntensity? = null,
    val hasLoggedData: Boolean = false,
    val cycleDay: Int? = null,
    val statusDots: List<StatusDotType> = emptyList(),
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
