package com.example.myfoodtracker.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Explicit non-destructive Room migrations for [AppDatabase] (`meals_database`).
 *
 * All schema upgrades MUST provide a migration registered in [ALL];
 * `fallbackToDestructiveMigration()` is prohibited (AD-9).
 */
object AppDatabaseMigrations {

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_entries` (
                    `date` TEXT NOT NULL,
                    `mood` TEXT,
                    `energyLevel` TEXT,
                    `sleepQuality` TEXT,
                    `symptoms` TEXT NOT NULL,
                    `freeformNote` TEXT,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`date`)
                )
                """.trimIndent()
            )
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `period_logs` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `date` TEXT NOT NULL,
                    `flowIntensity` TEXT NOT NULL,
                    `isConfirmed` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            connection.execSQL(
                """
                CREATE UNIQUE INDEX IF NOT EXISTS `index_period_logs_date` ON `period_logs` (`date`)
                """.trimIndent()
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_4_5)
}
