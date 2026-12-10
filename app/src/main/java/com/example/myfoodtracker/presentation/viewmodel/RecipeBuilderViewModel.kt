package com.example.myfoodtracker.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.myfoodtracker.domain.model.NewRecipeIngredient
import com.example.myfoodtracker.domain.usecase.SaveRecipeUseCase

/**
 * Backs the recipe builder screen. Holds the in-progress draft (recipe name
 * plus chosen ingredients) so it survives a configuration change — the
 * Fragment owns no draft state (story 8.2, AC #1).
 *
 * Saving reuses the factory-registered [SaveRecipeUseCase]; the Fragment
 * pre-validates name and drafts, so the use case's `IllegalArgumentException`
 * contract is the sole boundary. The ViewModel stays Context-free and
 * synchronous (no coroutines).
 */
class RecipeBuilderViewModel(
    private val saveRecipeUseCase: SaveRecipeUseCase
) : ViewModel() {

    private val _drafts = MutableLiveData<List<NewRecipeIngredient>>(emptyList())
    val drafts: LiveData<List<NewRecipeIngredient>> = _drafts

    private val _name = MutableLiveData("")
    val name: LiveData<String> = _name

    fun addIngredient(ingredient: NewRecipeIngredient) {
        _drafts.value = _drafts.value.orEmpty() + ingredient
    }

    fun removeIngredient(position: Int) {
        val current = _drafts.value.orEmpty()
        if (position !in current.indices) return
        _drafts.value = current.toMutableList().apply { removeAt(position) }
    }

    fun setName(name: String) {
        _name.value = name
    }

    /** Saves the draft held in [drafts] under the caller-supplied [name]. */
    fun saveRecipe(name: String) {
        saveRecipeUseCase(name, _drafts.value.orEmpty())
    }
}
