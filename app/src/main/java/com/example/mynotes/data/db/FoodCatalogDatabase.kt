package com.example.mynotes.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.example.mynotes.data.dao.FoodCatalogDao
import com.example.mynotes.data.entity.CatalogFoodEntity
import com.example.mynotes.data.entity.CatalogFoodFtsEntity
import com.example.mynotes.data.entity.CatalogFoodNutrientEntity
import com.example.mynotes.data.entity.CatalogFoodServingUnitEntity

@Database(
    entities = [
        CatalogFoodEntity::class,
        CatalogFoodNutrientEntity::class,
        CatalogFoodServingUnitEntity::class,
        CatalogFoodFtsEntity::class,
    ],
    version = 1,
    exportSchema = true
)
abstract class FoodCatalogDatabase : RoomDatabase() {
    abstract fun foodCatalogDao(): FoodCatalogDao
}
