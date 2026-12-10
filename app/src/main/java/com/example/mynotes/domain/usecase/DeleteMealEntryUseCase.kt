package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.repository.MealRepository

class DeleteMealEntryUseCase(private val repository: MealRepository) {
    operator fun invoke(id: String) = repository.deleteMealEntry(id)
}
