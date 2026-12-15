package com.example.mynotes.data.db

import androidx.room3.*

data class FoodFrequencyRow(
    val foodName: String,
    val count: Int
)

@Dao
interface MealDao {
    @Transaction
    @Query("SELECT * FROM meals WHERE profile_id = :profileId AND date = :date")
    fun getMealsWithFoodsByProfileIdAndDate(profileId: String, date: String): List<MealWithFoods>

    @Transaction
    @Query("SELECT * FROM meals WHERE profile_id = :profileId")
    fun getMealsWithFoodsByProfileId(profileId: String): List<MealWithFoods>

    @Transaction
    @Query("SELECT * FROM meals WHERE profile_id = :profileId AND date BETWEEN :fromDate AND :toDate")
    fun getMealsWithFoodsByProfileIdAndDateRange(
        profileId: String,
        fromDate: String,
        toDate: String
    ): List<MealWithFoods>

    @Query(
        """
        SELECT LOWER(TRIM(f.name)) AS foodName, COUNT(*) AS count
        FROM foods f
        INNER JOIN meals m ON f.mealId = m.id
        WHERE m.profile_id = :profileId AND TRIM(f.name) != ''
        GROUP BY LOWER(TRIM(f.name))
        """
    )
    fun getFoodFrequencies(profileId: String): List<FoodFrequencyRow>

    @Query(
        """
        WITH ranked AS (
            SELECT f.id, f.mealId, f.name, f.weight, f.calories, f.carbs, f.fat, f.protein, f.fiber,
                   m.date AS meal_date, m.time AS meal_time,
                   ROW_NUMBER() OVER (
                       PARTITION BY LOWER(TRIM(f.name))
                       ORDER BY m.date DESC, m.time DESC, f.id DESC
                   ) AS rn
            FROM foods f
            INNER JOIN meals m ON f.mealId = m.id
            WHERE m.profile_id = :profileId AND f.weight > 0 AND TRIM(f.name) != ''
        )
        SELECT id, mealId, name, weight, calories, carbs, fat, protein, fiber
        FROM ranked WHERE rn = 1
        ORDER BY meal_date DESC, meal_time DESC, id DESC
        LIMIT :limit
        """
    )
    fun getRecentFoods(profileId: String, limit: Int): List<FoodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertMeal(meal: MealEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertMeals(meals: List<MealEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertFoods(foods: List<FoodEntity>)

    /**
     * Atomic parent+child write: both rows commit together or neither does.
     * Delegates to the REPLACE-annotated primitives, so the same id re-insert
     * semantics (restore path) are inherited unchanged.
     */
    @Transaction
    fun insertMealWithFoods(meal: MealEntryEntity, foods: List<FoodEntity>) {
        insertMeal(meal)
        insertFoods(foods)
    }

    /**
     * Atomic batch parent+child write for logging multi-ingredient recipes in a
     * single SQLite transaction.
     */
    @Transaction
    fun insertMealsWithFoods(meals: List<MealEntryEntity>, foods: List<FoodEntity>) {
        insertMeals(meals)
        insertFoods(foods)
    }

    @Query("DELETE FROM meals WHERE id = :id AND profile_id = :profileId")
    fun deleteMeal(id: String, profileId: String)
}

