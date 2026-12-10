package com.example.myfoodtracker.domain.model

data class FoodEntryInput(
    val foodName: String,
    val quantityGrams: Double,
    val calories: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double
)
