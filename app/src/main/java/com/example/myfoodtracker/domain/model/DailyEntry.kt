package com.example.myfoodtracker.domain.model

import java.time.LocalDate

data class DailyEntry(
    val date: LocalDate,
    val mood: String? = null,
    val energyLevel: String? = null,
    val sleepQuality: String? = null,
    val symptoms: List<String> = emptyList(),
    val freeformNote: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
