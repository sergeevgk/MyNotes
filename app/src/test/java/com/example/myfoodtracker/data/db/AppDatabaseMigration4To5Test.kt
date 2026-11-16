package com.example.myfoodtracker.data.db

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import com.example.myfoodtracker.domain.usecase.BackupDatabaseUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests verifying [AppDatabaseMigrations.MIGRATION_4_5] DDL statements
 * and [BackupDatabaseUseCase] v5 lockstep invariants.
 *
 * Full on-device SQLite execution against pre-seeded v4 rows runs in `androidTest`
 * (`AppDatabaseMigrationTest`) because [androidx.sqlite.driver.bundled.BundledSQLiteDriver]
 * native JNI binaries are Android-only and throw UnsatisfiedLinkError on host Windows JVM.
 */
class AppDatabaseMigration4To5Test {

    @Test
    fun allMigrations_containsMigration4To5() {
        val migration = AppDatabaseMigrations.ALL.single()
        assertEquals(4, migration.startVersion)
        assertEquals(5, migration.endVersion)
    }

    @Test
    fun migrate4To5_createsNewTablesAndIndexWithoutDroppingOrAlteringV4Tables() = runTest {
        val executedSql = mutableListOf<String>()
        val recordingConnection = RecordingSQLiteConnection(executedSql)

        AppDatabaseMigrations.MIGRATION_4_5.migrate(recordingConnection)

        assertEquals(3, executedSql.size)
        assertTrue(executedSql[0].contains("CREATE TABLE IF NOT EXISTS `daily_entries`"))
        assertTrue(executedSql[0].contains("PRIMARY KEY(`date`)"))
        assertTrue(executedSql[1].contains("CREATE TABLE IF NOT EXISTS `period_logs`"))
        assertTrue(executedSql[1].contains("`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"))
        assertTrue(executedSql[2].contains("CREATE UNIQUE INDEX IF NOT EXISTS `index_period_logs_date` ON `period_logs` (`date`)"))

        // Non-destructive guarantee: no DROP or ALTER statements
        executedSql.forEach { sql ->
            assertFalse("Unexpected DROP in migration: $sql", sql.contains("DROP", ignoreCase = true))
            assertFalse("Unexpected ALTER in migration: $sql", sql.contains("ALTER", ignoreCase = true))
        }
    }

    @Test
    fun backupDatabaseUseCase_isInLockstepWithV5Schema() {
        assertEquals(5, BackupDatabaseUseCase.EXPECTED_USER_VERSION)
        assertTrue(BackupDatabaseUseCase.REQUIRED_TABLES.contains("daily_entries"))
        assertTrue(BackupDatabaseUseCase.REQUIRED_TABLES.contains("period_logs"))
        assertTrue(BackupDatabaseUseCase.REQUIRED_TABLES.containsAll(
            listOf("meals", "foods", "users", "user_daily_goals", "water_logs", "recipes", "recipe_ingredients")
        ))
    }

    private class RecordingSQLiteConnection(
        private val executedSql: MutableList<String>
    ) : SQLiteConnection {
        override fun prepare(sql: String): SQLiteStatement {
            executedSql.add(sql)
            return NoOpSQLiteStatement()
        }

        override fun close() {}
    }

    private class NoOpSQLiteStatement : SQLiteStatement {
        override fun bindBlob(index: Int, value: ByteArray) {}
        override fun bindDouble(index: Int, value: Double) {}
        override fun bindLong(index: Int, value: Long) {}
        override fun bindText(index: Int, value: String) {}
        override fun bindNull(index: Int) {}
        override fun getBlob(index: Int): ByteArray = ByteArray(0)
        override fun getDouble(index: Int): Double = 0.0
        override fun getLong(index: Int): Long = 0L
        override fun getText(index: Int): String = ""
        override fun isNull(index: Int): Boolean = true
        override fun getColumnCount(): Int = 0
        override fun getColumnName(index: Int): String = ""
        override fun getColumnType(index: Int): Int = 0
        override fun step(): Boolean = false
        override fun reset() {}
        override fun clearBindings() {}
        override fun close() {}
    }
}
