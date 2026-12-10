package com.example.myfoodtracker.data.db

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

