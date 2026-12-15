package com.example.mynotes.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.mynotes.domain.model.FoodItem
import com.example.mynotes.domain.usecase.CreateCustomFoodUseCase
import com.example.mynotes.domain.usecase.SearchFoodUseCase

class FoodSearchViewModel(
    private val searchFoodUseCase: SearchFoodUseCase,
    private val createCustomFoodUseCase: CreateCustomFoodUseCase
) : ViewModel() {

    private val _results = MutableLiveData<List<FoodItem>>(emptyList())
    val results: LiveData<List<FoodItem>> = _results

    fun search(query: String, activeDate: String = "") {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            _results.value = searchFoodUseCase.recentFoods()
        } else {
            _results.value = searchFoodUseCase(trimmed)
        }
    }

    fun loadInitial(activeDate: String = "") {
        _results.value = searchFoodUseCase.recentFoods()
    }

    fun createCustomFood(
        name: String,
        brand: String?,
        baseServingSize: Double,
        baseServingUnit: String,
        calories: Double,
        proteinG: Double,
        carbsG: Double,
        fatG: Double,
        fiberG: Double = 0.0,
        sugarG: Double = 0.0,
        sodiumMg: Double = 0.0
    ): FoodItem? {
        return try {
            createCustomFoodUseCase(
                name, brand, baseServingSize, baseServingUnit,
                calories, proteinG, carbsG, fatG, fiberG, sugarG, sodiumMg
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun recentFoods(limit: Int = 10): List<FoodItem> = searchFoodUseCase.recentFoods(limit)
}
