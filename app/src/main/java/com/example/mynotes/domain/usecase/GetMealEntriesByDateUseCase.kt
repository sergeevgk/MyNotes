package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.model.MealEntry
import com.example.mynotes.domain.repository.MealRepository

class GetMealEntriesByDateUseCase(private val repository: MealRepository) {
    operator fun invoke(date: String): List<MealEntry> = repository.getMealEntriesByDate(date)
}
