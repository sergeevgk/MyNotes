package com.example.myfoodtracker.domain.model

data class DailyGoal(
    val profileId: String = "",
    val targetCalories: Double? = null,
    val targetProteinG: Double? = null,
    val targetCarbsG: Double? = null,
    val targetFatG: Double? = null,
    val targetWaterMl: Int? = null
)
