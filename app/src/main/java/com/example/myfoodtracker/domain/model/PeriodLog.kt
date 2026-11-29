package com.example.myfoodtracker.domain.model

import java.time.LocalDate

data class PeriodLog(
    val id: Long = 0,
    val date: LocalDate,
    val flowIntensity: FlowIntensity,
    val isConfirmed: Boolean = true
)
