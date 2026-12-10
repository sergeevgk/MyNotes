package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.repository.MealRepository

class DeleteMealEntryUseCase(private val repository: MealRepository) {
    operator fun invoke(id: String) = repository.deleteMealEntry(id)
}
