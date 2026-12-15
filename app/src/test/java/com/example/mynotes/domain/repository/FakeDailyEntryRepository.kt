package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.PeriodLog
import java.time.LocalDate

class FakeDailyEntryRepository : DailyEntryRepository {

    val entries = mutableListOf<DailyEntry>()
    val logs = mutableListOf<PeriodLog>()

    var entriesRangeQueryCount: Int = 0
    var logsRangeQueryCount: Int = 0
    var allLogsQueryCount: Int = 0

    var saveCallCount: Int = 0
    var lastSavedDate: LocalDate? = null
    var lastSavedEntry: DailyEntry? = null
    var lastSavedPeriodLog: PeriodLog? = null

    var applyCallCount: Int = 0
    var appliedEntries: List<DailyEntry>? = null
    var appliedPeriodLogs: List<PeriodLog>? = null
    var appliedOverwrite: Boolean? = null
    var failureToThrow: RuntimeException? = null

    fun seed(entry: DailyEntry) {
        upsertEntry(entry)
    }

    fun seed(log: PeriodLog) {
        upsertLog(log)
    }

    fun upsertEntry(entry: DailyEntry) {
        entries.removeAll { it.date == entry.date }
        entries.add(entry)
    }

    fun upsertLog(log: PeriodLog) {
        logs.removeAll { it.date == log.date }
        logs.add(log)
    }

    override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> {
        entriesRangeQueryCount++
        return entries
            .filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
            .sortedBy { it.date }
    }

    override fun getEntryByDate(date: LocalDate): DailyEntry? =
        entries.firstOrNull { it.date == date }

    override fun hasAnyEntries(): Boolean = entries.isNotEmpty()

    override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> {
        logsRangeQueryCount++
        return logs
            .filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
            .sortedBy { it.date }
    }

    override fun getAllLogs(): List<PeriodLog> {
        allLogsQueryCount++
        return logs.sortedBy { it.date }
    }

    override fun getLogByDate(date: LocalDate): PeriodLog? =
        logs.firstOrNull { it.date == date }

    override fun hasAnyLogs(): Boolean = logs.isNotEmpty()

    override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {
        saveCallCount++
        lastSavedDate = date
        lastSavedEntry = entry
        lastSavedPeriodLog = periodLog
        if (entry != null) {
            upsertEntry(entry)
        } else {
            entries.removeAll { it.date == date }
        }
        if (periodLog != null) {
            upsertLog(periodLog)
        } else {
            logs.removeAll { it.date == date }
        }
    }

    override fun applyHistoricalImport(
        entriesToUpsert: List<DailyEntry>,
        periodLogsToWrite: List<PeriodLog>,
        overwriteExistingPeriodLogs: Boolean
    ) {
        failureToThrow?.let { throw it }
        applyCallCount++
        appliedEntries = entriesToUpsert
        appliedPeriodLogs = periodLogsToWrite
        appliedOverwrite = overwriteExistingPeriodLogs
        entriesToUpsert.forEach { upsertEntry(it) }
        periodLogsToWrite.forEach { log ->
            if (overwriteExistingPeriodLogs || getLogByDate(log.date) == null) {
                upsertLog(log)
            }
        }
    }
}
