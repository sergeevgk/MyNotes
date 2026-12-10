package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.model.Recipe
import com.example.mynotes.domain.repository.RecipeRepository

class DeleteRecipeUseCase(private val repository: RecipeRepository) {
    operator fun invoke(recipeId: String): List<Recipe> = repository.deleteRecipe(recipeId)
}
