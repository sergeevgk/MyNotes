package com.example.myfoodtracker.domain.repository

import com.example.myfoodtracker.domain.model.FoodEntryInput
import com.example.myfoodtracker.domain.model.MealEntry

interface MealRepository {
    fun getMealEntries(): List<MealEntry>
    fun getMealEntriesByDate(date: String): List<MealEntry>
    fun getMealEntriesByDateRange(fromDate: String, toDate: String): List<MealEntry>
    fun getFoodFrequencies(): Map<String, Int>
    fun deleteMealEntry(id: String)
    fun logQuickAdd(
        name: String,
        calories: Double,
        proteinG: Double,
        carbsG: Double,
        fatG: Double,
        mealSlot: String,
        date: String
    )
    fun logFoodEntry(
        foodName: String,
        quantityGrams: Double,
        calories: Double,
        proteinG: Double,
        carbsG: Double,
        fatG: Double,
        fiberG: Double,
        mealSlot: String,
        date: String
    )
    fun logFoodEntries(
        entries: List<FoodEntryInput>,
        mealSlot: String,
        date: String
    )
    fun restoreMealEntry(entry: MealEntry)
}
