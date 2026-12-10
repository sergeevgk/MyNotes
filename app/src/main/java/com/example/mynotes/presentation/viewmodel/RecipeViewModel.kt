package com.example.mynotes.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.mynotes.domain.model.Recipe
import com.example.mynotes.domain.usecase.DeleteRecipeUseCase
import com.example.mynotes.domain.usecase.GetRecipesUseCase
import com.example.mynotes.domain.usecase.LogRecipeUseCase

class RecipeViewModel(
    private val getRecipesUseCase: GetRecipesUseCase,
    private val deleteRecipeUseCase: DeleteRecipeUseCase,
    private val logRecipeUseCase: LogRecipeUseCase
) : ViewModel() {

    private val _recipes = MutableLiveData<List<Recipe>>(emptyList())
    val recipes: LiveData<List<Recipe>> = _recipes

    private val _logError = MutableLiveData<String?>(null)
    val logError: LiveData<String?> = _logError

    init {
        refresh()
    }

    fun refresh() {
        _recipes.value = getRecipesUseCase()
    }

    fun deleteRecipe(recipeId: String) {
        _recipes.value = deleteRecipeUseCase(recipeId)
    }

    /**
     * Writes every constituent of [recipeId] to [date] via the use case.
     * No `refresh()` and no `LocalDate.now()` here - the dashboard reload is
     * driven by the fragment result the calling fragment emits on success.
     */
    fun logRecipe(recipeId: String, mealSlot: String, date: String): Boolean {
        return try {
            logRecipeUseCase(recipeId, mealSlot, date)
            _logError.value = null
            true
        } catch (e: IllegalArgumentException) {
            _logError.value = e.message
            false
        }
    }
}
