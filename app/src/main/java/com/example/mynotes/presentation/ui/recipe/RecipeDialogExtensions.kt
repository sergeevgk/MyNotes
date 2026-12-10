package com.example.mynotes.presentation.ui.recipe

import android.widget.ScrollView
import androidx.fragment.app.DialogFragment
import com.example.mynotes.R

/**
 * Caps an ingredient ScrollView to the dialog max height after its first
 * measurement (`android:maxHeight` is not honoured by ScrollView).
 */
internal fun DialogFragment.capIngredientScrollHeight(scroll: ScrollView) {
    scroll.post {
        if (!isAdded || !scroll.isAttachedToWindow) return@post
        val maxHeight = resources.getDimensionPixelSize(
            R.dimen.dialog_log_recipe_ingredients_max_height
        )
        if (scroll.height > maxHeight) {
            val params = scroll.layoutParams
            params.height = maxHeight
            scroll.layoutParams = params
        }
    }
}
