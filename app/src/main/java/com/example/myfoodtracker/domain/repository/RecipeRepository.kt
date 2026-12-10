package com.example.myfoodtracker.domain.repository

import com.example.myfoodtracker.domain.model.Recipe
import com.example.myfoodtracker.domain.model.RecipeIngredient

interface RecipeRepository {
    fun saveRecipe(name: String, ingredients: List<RecipeIngredient>): List<Recipe>
    fun getRecipes(): List<Recipe>
    fun getRecipeById(recipeId: String): Recipe?
    fun deleteRecipe(recipeId: String): List<Recipe>
}
