package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.DailyRecord
import com.example.mynotes.domain.model.PeriodLog
import java.time.LocalDate

interface DailyEntryRepository {
    fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry>
    fun getEntryByDate(date: LocalDate): DailyEntry?
    fun hasAnyEntries(): Boolean
    fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog>
    fun getAllLogs(): List<PeriodLog>
    fun getLogByDate(date: LocalDate): PeriodLog?
    fun hasAnyLogs(): Boolean

    fun getDailyRecord(date: LocalDate): DailyRecord = DailyRecord(
        date = date,
        dailyEntry = getEntryByDate(date),
        periodLog = getLogByDate(date)
    )

    fun hasAnyHistory(): Boolean = hasAnyLogs() || hasAnyEntries()

    fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?)

    /**
     * Commits a fully validated historical import in a single atomic Room
     * transaction (story 5.1, AD-12).
     */
    fun applyHistoricalImport(
        entriesToUpsert: List<DailyEntry>,
        periodLogsToWrite: List<PeriodLog>,
        overwriteExistingPeriodLogs: Boolean
    )
}
