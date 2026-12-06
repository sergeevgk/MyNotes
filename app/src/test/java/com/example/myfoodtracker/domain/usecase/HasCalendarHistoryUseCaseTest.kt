package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HasCalendarHistoryUseCaseTest {

    @Test
    fun `returns false when both repositories are empty`() {
        val useCase = HasCalendarHistoryUseCase(
            FakePeriodRepository(hasLogs = false),
            FakeDailyEntryRepository(hasEntries = false)
        )
        assertFalse(useCase())
    }

    @Test
    fun `returns true when period logs exist`() {
        val useCase = HasCalendarHistoryUseCase(
            FakePeriodRepository(hasLogs = true),
            FakeDailyEntryRepository(hasEntries = false)
        )
        assertTrue(useCase())
    }

    @Test
    fun `returns true when daily entries exist`() {
        val useCase = HasCalendarHistoryUseCase(
            FakePeriodRepository(hasLogs = false),
            FakeDailyEntryRepository(hasEntries = true)
        )
        assertTrue(useCase())
    }

    private class FakePeriodRepository(private val hasLogs: Boolean) : PeriodRepository {
        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate) = emptyList<PeriodLog>()
        override fun getAllLogs() = emptyList<PeriodLog>()
        override fun getLogByDate(date: LocalDate): PeriodLog? = null
        override fun upsertLog(log: PeriodLog) = 0L
        override fun deleteLogByDate(date: LocalDate) {}
        override fun hasAnyLogs() = hasLogs
    }

    private class FakeDailyEntryRepository(private val hasEntries: Boolean) : DailyEntryRepository {
        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate) = emptyList<DailyEntry>()
        override fun getEntryByDate(date: LocalDate): DailyEntry? = null
        override fun upsertEntry(entry: DailyEntry) {}
        override fun deleteEntryByDate(date: LocalDate) {}
        override fun hasAnyEntries() = hasEntries
        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {}

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {}
    }
}
