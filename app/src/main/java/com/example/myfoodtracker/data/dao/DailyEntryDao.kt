package com.example.myfoodtracker.data.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import com.example.myfoodtracker.data.entity.DailyEntryEntity
import com.example.myfoodtracker.data.entity.PeriodLogEntity

@Dao
interface DailyEntryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entry: DailyEntryEntity)

    @Query("SELECT * FROM daily_entries WHERE date = :date")
    fun getByDate(date: String): DailyEntryEntity?

    @Query("SELECT * FROM daily_entries WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun getByDateRange(startDate: String, endDate: String): List<DailyEntryEntity>

    @Query("DELETE FROM daily_entries WHERE date = :date")
    fun deleteByDate(date: String)

    @Query("SELECT EXISTS(SELECT 1 FROM daily_entries)")
    fun hasAnyEntries(): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertPeriodLog(log: PeriodLogEntity): Long

    @Query("UPDATE period_logs SET flowIntensity = :flowIntensity, isConfirmed = :isConfirmed WHERE date = :date")
    fun updatePeriodLogByDate(date: String, flowIntensity: String, isConfirmed: Boolean): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertPeriodLogIgnore(log: PeriodLogEntity): Long

    @Query("DELETE FROM period_logs WHERE date = :date")
    fun deletePeriodLogByDate(date: String)

    /**
     * Commits a fully validated historical import (story 5.1) atomically: any
     * failure inside rolls back every row, so the database never ends up in a
     * partially imported state (AD-12).
     *
     * In `MERGE_NON_EMPTY` mode existing `period_logs` rows are kept untouched
     * on a date conflict via [insertPeriodLogIgnore] — `REPLACE` would wipe the
     * user's existing flow intensity. In `OVERWRITE_EXISTING` mode the row is
     * updated in place (or inserted when absent) instead.
     */
    @Transaction
    fun applyHistoricalImport(
        entriesToUpsert: List<DailyEntryEntity>,
        periodLogsToWrite: List<PeriodLogEntity>,
        overwriteExistingPeriodLogs: Boolean
    ) {
        entriesToUpsert.forEach { upsert(it) }
        periodLogsToWrite.forEach { log ->
            if (overwriteExistingPeriodLogs) {
                val updatedRows = updatePeriodLogByDate(
                    date = log.date,
                    flowIntensity = log.flowIntensity,
                    isConfirmed = log.isConfirmed
                )
                if (updatedRows == 0) {
                    insertPeriodLog(log)
                }
            } else {
                insertPeriodLogIgnore(log)
            }
        }
    }

    @Transaction
    fun saveDailyRecord(
        date: String,
        entry: DailyEntryEntity?,
        periodLog: PeriodLogEntity?
    ) {
        require(entry == null || entry.date == date) {
            "DailyEntryEntity date (${entry?.date}) must match target date ($date)"
        }
        require(periodLog == null || periodLog.date == date) {
            "PeriodLogEntity date (${periodLog?.date}) must match target date ($date)"
        }

        if (entry != null) {
            upsert(entry)
        } else {
            deleteByDate(date)
        }

        if (periodLog != null) {
            val updatedRows = updatePeriodLogByDate(
                date = periodLog.date,
                flowIntensity = periodLog.flowIntensity,
                isConfirmed = periodLog.isConfirmed
            )
            if (updatedRows == 0) {
                insertPeriodLog(periodLog)
            }
        } else {
            deletePeriodLogByDate(date)
        }
    }
}
