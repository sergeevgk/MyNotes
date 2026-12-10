package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.Recipe
import com.example.mynotes.domain.model.RecipeIngredient

interface RecipeRepository {
    fun saveRecipe(name: String, ingredients: List<RecipeIngredient>): List<Recipe>
    fun getRecipes(): List<Recipe>
    fun getRecipeById(recipeId: String): Recipe?
    fun deleteRecipe(recipeId: String): List<Recipe>
}
