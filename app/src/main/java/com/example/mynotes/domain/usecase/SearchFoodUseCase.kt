package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.model.FoodItem
import com.example.mynotes.domain.repository.FoodCatalogRepository
import com.example.mynotes.domain.repository.MealRepository

class SearchFoodUseCase(
    private val repository: FoodCatalogRepository,
    private val mealRepository: MealRepository
) {
    operator fun invoke(query: String, limit: Int = 30): List<FoodItem> {
        if (query.isBlank()) return emptyList()
        val results = repository.search(query, limit)
        if (results.isEmpty()) return results
        // FR-4 relevance boost: frequently logged custom items outrank pre-seeded
        // items. Seeded-only lists keep the DAO bm25()/name order untouched.
        // Stable sort preserves that order within equal (custom, frequency)
        // buckets. Meal names are free text with no catalog FK, so frequency is
        // counted by normalized name (accepted MVP behavior).
        if (results.none { it.isCustom }) return results
        val frequency = mealRepository.getFoodFrequencies()
        return results.sortedWith(
            compareByDescending<FoodItem> { it.isCustom }
                .thenByDescending { frequency[it.name.trim().lowercase()] ?: 0 }
        )
    }

    fun recentFoods(limit: Int = 10): List<FoodItem> {
        val clampedLimit = limit.coerceIn(1, 10)
        return mealRepository.getRecentFoods(clampedLimit)
            .filter { it.weight > 0 && it.name.isNotBlank() }
            .distinctBy { it.name.trim().lowercase() }
            .take(clampedLimit)
            .map { food ->
                val factor = 100.0 / food.weight
                FoodItem(
                    id = 0L,
                    name = food.name,
                    brand = null,
                    barcode = null,
                    isCustom = false,
                    calories = food.calories * factor,
                    proteinG = food.protein * factor,
                    carbsG = food.carbs * factor,
                    fatG = food.fat * factor,
                    fiberG = food.fiber * factor,
                    sugarG = 0.0,
                    sodiumMg = 0.0
                )
            }
    }
}
