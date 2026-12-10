package com.example.myfoodtracker.presentation.ui.search

import android.app.Dialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import com.example.myfoodtracker.R
import com.example.myfoodtracker.databinding.DialogLogFoodQuantityBinding
import com.example.myfoodtracker.domain.model.FoodItem
import com.example.myfoodtracker.domain.model.ServingUnit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

class LogFoodQuantityDialogFragment : DialogFragment() {

    interface Listener {
        fun onFoodQuantityConfirmed(
            food: FoodItem,
            quantity: Double,
            unit: ServingUnit,
            slot: String?
        )
    }

    private var _binding: DialogLogFoodQuantityBinding? = null
    private val binding get() = _binding!!

    private lateinit var food: FoodItem
    private var showMealSlot: Boolean = true
    @StringRes
    private var titleRes: Int = R.string.log_food_quantity_title
    private val units = listOf("g", "ml", "servings")
    private val slots = listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val args = requireArguments()
        food = args.toFoodItem()
        showMealSlot = args.getBoolean(KEY_SHOW_MEAL_SLOT, true)
        titleRes = args.getInt(KEY_TITLE_RES, R.string.log_food_quantity_title)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogLogFoodQuantityBinding.inflate(layoutInflater)

        binding.tvLogFoodTitle.text = food.name
        binding.tvLogFoodBrand.text = food.brand?.trim().orEmpty()
        binding.tvLogFoodBrand.visibility =
            if (food.brand?.trim().isNullOrEmpty()) View.GONE
            else View.VISIBLE

        binding.spinnerLogFoodUnit.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, units)
        )
        binding.spinnerLogFoodUnit.setText("g", false)

        binding.tilLogFoodSlot.isVisible = showMealSlot
        if (showMealSlot) {
            binding.spinnerLogFoodSlot.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, slots)
            )
            binding.spinnerLogFoodSlot.setText("BREAKFAST", false)
        }

        val previewWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = updatePreview()
        }
        binding.etLogFoodQuantity.addTextChangedListener(previewWatcher)
        binding.spinnerLogFoodUnit.setOnItemClickListener { _, _, _, _ -> updatePreview() }
        binding.etLogFoodQuantity.requestFocus()
        updatePreview()

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(titleRes))
            .setView(binding.root)
            .setNegativeButton(getString(R.string.action_cancel), null)
            .setPositiveButton(getString(R.string.action_save), null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val quantity = binding.etLogFoodQuantity.text?.toString()?.trim()
                    ?.replace(',', '.')
                    ?.toDoubleOrNull()
                if (quantity == null || !quantity.isFinite() || quantity <= 0) {
                    binding.tilLogFoodQuantity.error = getString(R.string.log_food_error_quantity)
                    return@setOnClickListener
                }
                binding.tilLogFoodQuantity.error = null
                val slot = if (showMealSlot) {
                    binding.spinnerLogFoodSlot.text?.toString()?.trim()?.uppercase() ?: "BREAKFAST"
                } else {
                    null
                }
                val listener = parentFragment as? Listener ?: activity as? Listener
                listener?.onFoodQuantityConfirmed(
                    food,
                    quantity,
                    binding.spinnerLogFoodUnit.text?.toString()?.trim()?.lowercase()
                        .toServingUnit(),
                    slot
                )
                dialog.dismiss()
            }
        }
        return dialog
    }

    private fun updatePreview() {
        if (_binding == null) return
        val quantity = binding.etLogFoodQuantity.text?.toString()?.trim()
            ?.replace(',', '.')
            ?.toDoubleOrNull()
        val unit = binding.spinnerLogFoodUnit.text?.toString()?.trim()?.lowercase().toServingUnit()
        if (quantity == null || !quantity.isFinite() || quantity <= 0) {
            binding.tvLogFoodPreview.text = getString(
                R.string.log_food_preview_format, 0.0, 0.0, 0.0, 0.0
            )
            return
        }
        val grams = when (unit) {
            ServingUnit.G -> quantity
            ServingUnit.ML -> quantity
            ServingUnit.SERVINGS -> quantity * food.baseServingSize
        }
        if (!grams.isFinite() || grams <= 0) {
            binding.tvLogFoodPreview.text = getString(
                R.string.log_food_preview_format, 0.0, 0.0, 0.0, 0.0
            )
            return
        }
        val factor = grams / 100.0
        val calories = food.calories * factor
        val protein = food.proteinG * factor
        val carbs = food.carbsG * factor
        val fat = food.fatG * factor
        if (!calories.isFinite() || !protein.isFinite() || !carbs.isFinite() || !fat.isFinite()) {
            binding.tvLogFoodPreview.text = getString(
                R.string.log_food_preview_format, 0.0, 0.0, 0.0, 0.0
            )
            return
        }
        binding.tvLogFoodPreview.text = getString(
            R.string.log_food_preview_format, calories, protein, carbs, fat
        )
        binding.tvLogFoodPreview.contentDescription = getString(
            R.string.a11y_log_food_preview,
            String.format(Locale.getDefault(), "%.0f", calories),
            String.format(Locale.getDefault(), "%.0f", protein),
            String.format(Locale.getDefault(), "%.0f", carbs),
            String.format(Locale.getDefault(), "%.0f", fat)
        )
    }

    private fun String?.toServingUnit(): ServingUnit = when (this) {
        "ml" -> ServingUnit.ML
        "servings" -> ServingUnit.SERVINGS
        else -> ServingUnit.G
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val KEY_ID = "id"
        private const val KEY_NAME = "name"
        private const val KEY_BRAND = "brand"
        private const val KEY_BARCODE = "barcode"
        private const val KEY_CUSTOM = "custom"
        private const val KEY_CAL = "cal"
        private const val KEY_PROTEIN = "protein"
        private const val KEY_CARBS = "carbs"
        private const val KEY_FAT = "fat"
        private const val KEY_FIBER = "fiber"
        private const val KEY_SUGAR = "sugar"
        private const val KEY_SODIUM = "sodium"
        private const val KEY_SERVING_SIZE = "serving_size"
        private const val KEY_SERVING_UNIT = "serving_unit"
        private const val KEY_SHOW_MEAL_SLOT = "show_meal_slot"
        private const val KEY_TITLE_RES = "title_res"

        fun newInstance(
            food: FoodItem,
            showMealSlot: Boolean = true,
            @StringRes titleRes: Int = R.string.log_food_quantity_title
        ): LogFoodQuantityDialogFragment {
            return LogFoodQuantityDialogFragment().apply {
                arguments = Bundle().apply {
                    putLong(KEY_ID, food.id)
                    putString(KEY_NAME, food.name)
                    putString(KEY_BRAND, food.brand)
                    putString(KEY_BARCODE, food.barcode)
                    putBoolean(KEY_CUSTOM, food.isCustom)
                    putDouble(KEY_CAL, food.calories)
                    putDouble(KEY_PROTEIN, food.proteinG)
                    putDouble(KEY_CARBS, food.carbsG)
                    putDouble(KEY_FAT, food.fatG)
                    putDouble(KEY_FIBER, food.fiberG)
                    putDouble(KEY_SUGAR, food.sugarG)
                    putDouble(KEY_SODIUM, food.sodiumMg)
                    putDouble(KEY_SERVING_SIZE, food.baseServingSize)
                    putString(KEY_SERVING_UNIT, food.baseServingUnit)
                    putBoolean(KEY_SHOW_MEAL_SLOT, showMealSlot)
                    putInt(KEY_TITLE_RES, titleRes)
                }
            }
        }

        private fun Bundle.toFoodItem(): FoodItem = FoodItem(
            id = getLong(KEY_ID),
            name = getString(KEY_NAME).orEmpty(),
            brand = getString(KEY_BRAND),
            barcode = getString(KEY_BARCODE),
            isCustom = getBoolean(KEY_CUSTOM),
            calories = getDouble(KEY_CAL),
            proteinG = getDouble(KEY_PROTEIN),
            carbsG = getDouble(KEY_CARBS),
            fatG = getDouble(KEY_FAT),
            fiberG = getDouble(KEY_FIBER),
            sugarG = getDouble(KEY_SUGAR),
            sodiumMg = getDouble(KEY_SODIUM),
            baseServingSize = getDouble(KEY_SERVING_SIZE, 100.0),
            baseServingUnit = getString(KEY_SERVING_UNIT) ?: "g"
        )
    }
}
