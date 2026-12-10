package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.model.MealEntry
import com.example.mynotes.domain.repository.MealRepository

class RestoreMealEntryUseCase(private val repository: MealRepository) {
    operator fun invoke(entry: MealEntry) = repository.restoreMealEntry(entry)
}
