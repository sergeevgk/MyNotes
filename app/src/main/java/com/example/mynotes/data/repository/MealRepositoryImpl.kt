package com.example.mynotes.data.repository

import com.example.mynotes.data.db.FoodEntity
import com.example.mynotes.data.db.MealDao
import com.example.mynotes.data.db.MealEntryEntity
import com.example.mynotes.data.db.MealWithFoods
import com.example.mynotes.domain.model.Food
import com.example.mynotes.domain.model.FoodEntryInput
import com.example.mynotes.domain.model.MealEntry
import com.example.mynotes.domain.repository.MealRepository
import com.example.mynotes.domain.repository.SessionRepository
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

class MealRepositoryImpl(
    private val mealDao: MealDao,
    private val sessionRepository: SessionRepository
) : MealRepository {

    override fun getMealEntries(): List<MealEntry> {
        val profileId = sessionRepository.getActiveProfileId() ?: return emptyList()
        return mealDao.getMealsWithFoodsByProfileId(profileId).map { it.toDomain() }
    }

    override fun getMealEntriesByDate(date: String): List<MealEntry> {
        val profileId = sessionRepository.getActiveProfileId() ?: return emptyList()
        return mealDao.getMealsWithFoodsByProfileIdAndDate(profileId, date).map { it.toDomain() }
    }

    override fun getMealEntriesByDateRange(fromDate: String, toDate: String): List<MealEntry> {
        val profileId = sessionRepository.getActiveProfileId() ?: return emptyList()
        return mealDao.getMealsWithFoodsByProfileIdAndDateRange(profileId, fromDate, toDate)
            .map { it.toDomain() }
    }

    override fun getFoodFrequencies(): Map<String, Int> {
        val profileId = sessionRepository.getActiveProfileId() ?: return emptyMap()
        return mealDao.getFoodFrequencies(profileId).associate { it.foodName to it.count }
    }

    override fun getRecentFoods(limit: Int): List<Food> {
        val profileId = sessionRepository.getActiveProfileId() ?: return emptyList()
        return mealDao.getRecentFoods(profileId, limit.coerceIn(1, 10)).map { it.toDomain() }
    }

    override fun deleteMealEntry(id: String) {
        val profileId = sessionRepository.getActiveProfileId() ?: return
        mealDao.deleteMeal(id, profileId)
    }

    override fun logQuickAdd(
        name: String,
        calories: Double,
        proteinG: Double,
        carbsG: Double,
        fatG: Double,
        mealSlot: String,
        date: String
    ) {
        val profileId = sessionRepository.getActiveProfileId() ?: return
        val slot = mealSlot.uppercase()
        val currentTime = LocalTime.now().format(TIME_FORMATTER)
        val meal = MealEntryEntity(
            id = UUID.randomUUID().toString(),
            profileId = profileId,
            title = slot,
            date = date,
            time = currentTime
        )
        mealDao.insertMealWithFoods(
            meal,
            listOf(
                FoodEntity(
                    mealId = meal.id,
                    name = name.trim(),
                    weight = 0.0,
                    calories = calories,
                    carbs = carbsG,
                    fat = fatG,
                    protein = proteinG,
                    fiber = 0.0
                )
            )
        )
    }

    override fun logFoodEntry(
        foodName: String,
        quantityGrams: Double,
        calories: Double,
        proteinG: Double,
        carbsG: Double,
        fatG: Double,
        fiberG: Double,
        mealSlot: String,
        date: String
    ) {
        val profileId = sessionRepository.getActiveProfileId() ?: return
        val slot = mealSlot.uppercase()
        val currentTime = LocalTime.now().format(TIME_FORMATTER)
        val meal = MealEntryEntity(
            id = UUID.randomUUID().toString(),
            profileId = profileId,
            title = slot,
            date = date,
            time = currentTime
        )
        mealDao.insertMealWithFoods(
            meal,
            listOf(
                FoodEntity(
                    mealId = meal.id,
                    name = foodName.trim(),
                    weight = quantityGrams,
                    calories = calories,
                    carbs = carbsG,
                    fat = fatG,
                    protein = proteinG,
                    fiber = fiberG
                )
            )
        )
    }

    override fun logFoodEntries(
        entries: List<FoodEntryInput>,
        mealSlot: String,
        date: String
    ) {
        if (entries.isEmpty()) return
        val profileId = sessionRepository.getActiveProfileId() ?: return
        val slot = mealSlot.uppercase()
        val currentTime = LocalTime.now().format(TIME_FORMATTER)
        val meals = ArrayList<MealEntryEntity>(entries.size)
        val foods = ArrayList<FoodEntity>(entries.size)
        for (entry in entries) {
            val mealId = UUID.randomUUID().toString()
            meals.add(
                MealEntryEntity(
                    id = mealId,
                    profileId = profileId,
                    title = slot,
                    date = date,
                    time = currentTime
                )
            )
            foods.add(
                FoodEntity(
                    mealId = mealId,
                    name = entry.foodName.trim(),
                    weight = entry.quantityGrams,
                    calories = entry.calories,
                    carbs = entry.carbsG,
                    fat = entry.fatG,
                    protein = entry.proteinG,
                    fiber = entry.fiberG
                )
            )
        }
        mealDao.insertMealsWithFoods(meals, foods)
    }

    override fun restoreMealEntry(entry: MealEntry) {
        val profileId = sessionRepository.getActiveProfileId() ?: return
        // Parent first (FK order), same id so REPLACE re-inserts the deleted row exactly.
        val meal = MealEntryEntity(
            id = entry.id,
            profileId = profileId,
            title = entry.title,
            date = entry.date,
            time = entry.time
        )
        val foods = entry.foods.map {
            FoodEntity(
                mealId = entry.id,
                name = it.name,
                weight = it.weight,
                calories = it.calories,
                carbs = it.carbs,
                fat = it.fat,
                protein = it.protein,
                fiber = it.fiber
            )
        }
        mealDao.insertMealWithFoods(meal, foods)
    }

    // Mapping Helpers
    private fun MealWithFoods.toDomain(): MealEntry {
        return MealEntry(
            id = meal.id,
            title = meal.title,
            date = meal.date,
            time = meal.time,
            foods = foods.map { it.toDomain() }
        )
    }

    private fun FoodEntity.toDomain(): Food {
        return Food(
            name = name,
            weight = weight,
            calories = calories,
            carbs = carbs,
            fat = fat,
            protein = protein,
            fiber = fiber
        )
    }

    private companion object {
        val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
