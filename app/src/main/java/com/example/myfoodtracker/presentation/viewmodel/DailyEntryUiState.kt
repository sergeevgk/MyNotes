package com.example.myfoodtracker.presentation.viewmodel

import com.example.myfoodtracker.domain.model.FlowIntensity
import java.time.LocalDate

data class DailyEntryUiState(
    val date: LocalDate,
    val isPeriodActive: Boolean = false,
    val flowIntensity: FlowIntensity = FlowIntensity.MEDIUM,
    val mood: String? = null,
    val sleepQuality: String? = null,
    val energyLevel: String? = null,
    val symptoms: Set<String> = emptySet(),
    val freeformNote: String = "",
    val isDirty: Boolean = false
)
