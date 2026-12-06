package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class GetDailyRecordUseCaseTest {

    private lateinit var periodRepository: FakePeriodRepository
    private lateinit var dailyEntryRepository: FakeDailyEntryRepository
    private lateinit var useCase: GetDailyRecordUseCase

    @Before
    fun setUp() {
        periodRepository = FakePeriodRepository()
        dailyEntryRepository = FakeDailyEntryRepository()
        useCase = GetDailyRecordUseCase(periodRepository, dailyEntryRepository)
    }

    @Test
    fun `returns actual stored daily entry and period log for date`() {
        val date = LocalDate.of(2026, 11, 3)
        val entry = DailyEntry(date = date, mood = "pleasant", freeformNote = "Feeling great")
        val log = PeriodLog(id = 7L, date = date, flowIntensity = FlowIntensity.MEDIUM, isConfirmed = true)
        dailyEntryRepository.seed(entry)
        periodRepository.seed(log)

        val record = useCase(date)

        assertEquals(date, record.date)
        assertEquals(entry, record.dailyEntry)
        assertEquals(log, record.periodLog)
    }

    @Test
    fun `returns null periodLog for bridged gap day that has no actual DB row`() {
        val day1 = LocalDate.of(2026, 11, 1)
        val gapDay = LocalDate.of(2026, 11, 2)
        val day3 = LocalDate.of(2026, 11, 3)
        periodRepository.seed(PeriodLog(date = day1, flowIntensity = FlowIntensity.MEDIUM))
        periodRepository.seed(PeriodLog(date = day3, flowIntensity = FlowIntensity.MEDIUM))

        val record = useCase(gapDay)

        assertNull(record.periodLog)
        assertNull(record.dailyEntry)
    }

    private class FakePeriodRepository : PeriodRepository {
        private val logs = mutableListOf<PeriodLog>()
        fun seed(log: PeriodLog) { logs.add(log) }
        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate) = emptyList<PeriodLog>()
        override fun getAllLogs() = logs.toList()
        override fun getLogByDate(date: LocalDate) = logs.firstOrNull { it.date == date }
        override fun upsertLog(log: PeriodLog) = log.id
        override fun deleteLogByDate(date: LocalDate) { logs.removeAll { it.date == date } }
        override fun hasAnyLogs() = logs.isNotEmpty()
    }

    private class FakeDailyEntryRepository : DailyEntryRepository {
        private val entries = mutableListOf<DailyEntry>()
        fun seed(entry: DailyEntry) { entries.add(entry) }
        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate) = emptyList<DailyEntry>()
        override fun getEntryByDate(date: LocalDate) = entries.firstOrNull { it.date == date }
        override fun upsertEntry(entry: DailyEntry) { entries.add(entry) }
        override fun deleteEntryByDate(date: LocalDate) { entries.removeAll { it.date == date } }
        override fun hasAnyEntries() = entries.isNotEmpty()
        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {}

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {}
    }
}
