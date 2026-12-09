package com.example.myfoodtracker.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myfoodtracker.data.db.AppDatabase
import com.example.myfoodtracker.data.db.AppDatabaseMigrations
import com.example.myfoodtracker.data.entity.DailyEntryEntity
import com.example.myfoodtracker.data.entity.PeriodLogEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    private lateinit var context: Context
    private val dbName = "migration_test_db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun migrate4To5_preservesV4DataAndSupportsNewDaos() {
        // 1. Create a v4 SQLite database directly on disk with existing Nutrition & Profile data
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqliteDb ->
            sqliteDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `users` (`id` TEXT NOT NULL, `username` TEXT NOT NULL, `passcode_hash` TEXT NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            sqliteDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `user_daily_goals` (`profile_id` TEXT NOT NULL, `calories_goal` INTEGER NOT NULL, `protein_goal` INTEGER NOT NULL, `carbs_goal` INTEGER NOT NULL, `fat_goal` INTEGER NOT NULL, `water_goal_ml` INTEGER NOT NULL, PRIMARY KEY(`profile_id`), FOREIGN KEY(`profile_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            sqliteDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `meals` (`id` TEXT NOT NULL, `profile_id` TEXT NOT NULL, `title` TEXT NOT NULL, `date` TEXT NOT NULL, `time` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`profile_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            sqliteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_meals_profile_id` ON `meals` (`profile_id`)")
            sqliteDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `foods` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mealId` TEXT NOT NULL, `name` TEXT NOT NULL, `weight` REAL NOT NULL, `calories` REAL NOT NULL, `carbs` REAL NOT NULL, `fat` REAL NOT NULL, `protein` REAL NOT NULL, `fiber` REAL NOT NULL, FOREIGN KEY(`mealId`) REFERENCES `meals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            sqliteDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `water_logs` (`id` TEXT NOT NULL, `profile_id` TEXT NOT NULL, `date` TEXT NOT NULL, `amount_ml` INTEGER NOT NULL, `logged_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`profile_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            sqliteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_water_logs_profile_id` ON `water_logs` (`profile_id`)")
            sqliteDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `profile_id` TEXT NOT NULL, `name` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`profile_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            sqliteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_profile_id` ON `recipes` (`profile_id`)")
            sqliteDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `recipe_ingredients` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `recipe_id` TEXT NOT NULL, `catalog_food_id` INTEGER NOT NULL, `food_name` TEXT NOT NULL, `grams` REAL NOT NULL, `calories_per_100g` REAL NOT NULL, `protein_per_100g` REAL NOT NULL, `carbs_per_100g` REAL NOT NULL, `fat_per_100g` REAL NOT NULL, `fiber_per_100g` REAL NOT NULL, FOREIGN KEY(`recipe_id`) REFERENCES `recipes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            sqliteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_recipe_ingredients_recipe_id` ON `recipe_ingredients` (`recipe_id`)")

            sqliteDb.execSQL(
                "INSERT INTO users (id, username, passcode_hash, created_at) VALUES ('u1', 'tester', 'hash', 1000)"
            )
            sqliteDb.execSQL(
                "INSERT INTO meals (id, profile_id, title, date, time) VALUES ('m1', 'u1', 'Lunch', '2026-11-15', '12:00')"
            )
            sqliteDb.version = 4
        }

        // 2. Open with Room v5 + MIGRATION_4_5 (without fallbackToDestructiveMigration)
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabaseMigrations.ALL)
            .allowMainThreadQueries()
            .build()

        try {
            // Verify v4 data survived
            val users = roomDb.userProfileDao().getUsersWithGoals()
            assertEquals(1, users.size)
            assertEquals("tester", users[0].user.username)

            val meals = roomDb.mealDao().getMealsWithFoodsByProfileIdAndDate("u1", "2026-11-15")
            assertEquals(1, meals.size)
            assertEquals("Lunch", meals[0].meal.title)

            // Verify v5 DAOs and TypeConverter round-trip
            val entry = DailyEntryEntity(
                date = "2026-11-15",
                mood = "pleasant",
                energyLevel = "high",
                sleepQuality = "well_rested",
                symptoms = listOf("cramps", "headache"),
                freeformNote = "Migrated cleanly",
                updatedAt = 2000L
            )
            roomDb.dailyEntryDao().saveDailyRecord(
                date = "2026-11-15",
                entry = entry,
                periodLog = PeriodLogEntity(
                    date = "2026-11-15",
                    flowIntensity = "MEDIUM",
                    isConfirmed = true
                )
            )
            val loadedEntry = roomDb.dailyEntryDao().getByDate("2026-11-15")
            assertNotNull(loadedEntry)
            assertEquals(listOf("cramps", "headache"), loadedEntry?.symptoms)

            val loadedPeriod = roomDb.periodLogDao().getByDate("2026-11-15")
            assertNotNull(loadedPeriod)
            assertEquals("MEDIUM", loadedPeriod?.flowIntensity)
        } finally {
            roomDb.close()
        }
    }
}
