package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.model.Recipe
import com.example.mynotes.domain.repository.RecipeRepository

class GetRecipesUseCase(private val repository: RecipeRepository) {
    operator fun invoke(): List<Recipe> = repository.getRecipes()
}
