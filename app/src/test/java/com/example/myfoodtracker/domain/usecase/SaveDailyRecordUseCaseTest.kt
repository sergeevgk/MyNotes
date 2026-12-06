package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class SaveDailyRecordUseCaseTest {

    private lateinit var repository: RecordingDailyEntryRepository
    private lateinit var useCase: SaveDailyRecordUseCase

    private val date = LocalDate.of(2026, 11, 3)

    @Before
    fun setUp() {
        repository = RecordingDailyEntryRepository()
        useCase = SaveDailyRecordUseCase(repository)
    }

    @Test
    fun `suppresses empty DailyEntry when all fields are null or blank`() {
        useCase(
            date = date,
            isPeriodActive = false,
            flowIntensity = FlowIntensity.MEDIUM,
            mood = null,
            sleepQuality = " ",
            energyLevel = "",
            symptoms = listOf("", "   "),
            freeformNote = "   \n\t  ",
            nowMillis = 1234L
        )

        assertEquals(date, repository.lastDate)
        assertNull(repository.lastEntry)
        assertNull(repository.lastPeriodLog)
    }

    @Test
    fun `clears existing entry when all fields are cleared`() {
        useCase(
            date = date,
            isPeriodActive = true,
            flowIntensity = FlowIntensity.LIGHT,
            mood = "pleasant",
            sleepQuality = "well_rested",
            energyLevel = "high",
            symptoms = listOf("cramps"),
            freeformNote = "Line 1\nLine 2",
            nowMillis = 1000L
        )
        assertNotNull(repository.lastEntry)
        assertNotNull(repository.lastPeriodLog)

        useCase(
            date = date,
            isPeriodActive = false,
            flowIntensity = FlowIntensity.MEDIUM,
            mood = null,
            sleepQuality = null,
            energyLevel = null,
            symptoms = emptyList(),
            freeformNote = "",
            nowMillis = 2000L
        )

        assertNull(repository.lastEntry)
        assertNull(repository.lastPeriodLog)
    }

    @Test
    fun `normalizes symptoms preserving order and preserves multi-line non-blank note`() {
        useCase(
            date = date,
            isPeriodActive = true,
            flowIntensity = FlowIntensity.HEAVY,
            mood = "neutral",
            sleepQuality = "poor",
            energyLevel = "low",
            symptoms = listOf("cramps", "", "headache", "cramps", " bloating "),
            freeformNote = "Line 1\nLine 2",
            nowMillis = 9999L
        )

        val savedEntry = repository.lastEntry!!
        assertEquals("neutral", savedEntry.mood)
        assertEquals("poor", savedEntry.sleepQuality)
        assertEquals("low", savedEntry.energyLevel)
        assertEquals(listOf("cramps", "headache", "bloating"), savedEntry.symptoms)
        assertEquals("Line 1\nLine 2", savedEntry.freeformNote)
        assertEquals(9999L, savedEntry.updatedAt)

        val savedLog = repository.lastPeriodLog!!
        assertEquals(date, savedLog.date)
        assertEquals(FlowIntensity.HEAVY, savedLog.flowIntensity)
        assertEquals(true, savedLog.isConfirmed)
    }

    @Test
    fun `trims chip tokens and deduplicates case-variant symptoms`() {
        useCase(
            date = date,
            isPeriodActive = false,
            flowIntensity = FlowIntensity.MEDIUM,
            mood = " pleasant ",
            sleepQuality = " well_rested ",
            energyLevel = " high ",
            symptoms = listOf("Cramps", "cramps", "HEADACHE", "headache"),
            freeformNote = null,
            nowMillis = 5555L
        )

        val savedEntry = repository.lastEntry!!
        assertEquals("pleasant", savedEntry.mood)
        assertEquals("well_rested", savedEntry.sleepQuality)
        assertEquals("high", savedEntry.energyLevel)
        assertEquals(listOf("Cramps", "HEADACHE"), savedEntry.symptoms)
    }

    private class RecordingDailyEntryRepository : DailyEntryRepository {
        var lastDate: LocalDate? = null
        var lastEntry: DailyEntry? = null
        var lastPeriodLog: PeriodLog? = null

        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate) = emptyList<DailyEntry>()
        override fun getEntryByDate(date: LocalDate): DailyEntry? = null
        override fun upsertEntry(entry: DailyEntry) {}
        override fun deleteEntryByDate(date: LocalDate) {}
        override fun hasAnyEntries(): Boolean = false
        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {
            lastDate = date
            lastEntry = entry
            lastPeriodLog = periodLog
        }

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {}
    }
}
