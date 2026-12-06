package com.example.myfoodtracker.domain.repository

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.PeriodLog
import java.time.LocalDate

interface DailyEntryRepository {
    fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry>
    fun getEntryByDate(date: LocalDate): DailyEntry?
    fun upsertEntry(entry: DailyEntry)
    fun deleteEntryByDate(date: LocalDate)
    fun hasAnyEntries(): Boolean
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
