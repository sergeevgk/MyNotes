package com.example.mynotes.data.db

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.example.mynotes.data.dao.DailyEntryDao
import com.example.mynotes.data.dao.PeriodLogDao
import com.example.mynotes.data.dao.UserProfileDao
import com.example.mynotes.data.db.converters.StringListConverter
import com.example.mynotes.data.entity.DailyEntryEntity
import com.example.mynotes.data.entity.PeriodLogEntity
import com.example.mynotes.data.entity.UserDailyGoalEntity
import com.example.mynotes.data.entity.UserProfileEntity

@Database(
    entities = [
        MealEntryEntity::class,
        FoodEntity::class,
        UserProfileEntity::class,
        UserDailyGoalEntity::class,
        WaterLogEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        DailyEntryEntity::class,
        PeriodLogEntity::class
    ],
    version = 5,
    exportSchema = true
)
@ColumnTypeConverters(StringListConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mealDao(): MealDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun waterLogDao(): WaterLogDao
    abstract fun recipeDao(): RecipeDao
    abstract fun dailyEntryDao(): DailyEntryDao
    abstract fun periodLogDao(): PeriodLogDao
}
