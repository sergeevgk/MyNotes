package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.HistoricalImportParseResult
import com.example.myfoodtracker.domain.model.ImportConflictStrategy
import com.example.myfoodtracker.domain.model.ParsedHistoricalImport
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.HistoricalDataParser
import com.example.myfoodtracker.domain.repository.PeriodRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoricalImportUseCasesTest {

    private val fakeDailyRepository = FakeDailyEntryRepository()
    private val fakePeriodRepository = FakePeriodRepository()
    private val fakeCyclePreferencesStore = FakeCyclePreferencesStore()
    private val predictCyclesUseCase =
        PredictCyclesUseCase(fakePeriodRepository, fakeCyclePreferencesStore)
    private val parser = ParserStub()
    private val previewUseCase = PreviewHistoricalImportUseCase(
        parser, fakeDailyRepository, fakePeriodRepository, predictCyclesUseCase
    )
    private val commitUseCase = CommitHistoricalImportUseCase(
        fakeDailyRepository, predictCyclesUseCase
    )

    // --- Preview ----------------------------------------------------------------------

    @Test
    fun preview_countsCyclesNotesYearRangeAndConflicts() {
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(
                DailyEntry(date = LocalDate.of(2023, 1, 10), freeformNote = "a"),
                DailyEntry(date = LocalDate.of(2026, 3, 5), freeformNote = "b")
            ),
            periodLogs = listOf(
                log(2023, 1, 1), log(2023, 1, 2),
                log(2023, 2, 1), log(2023, 2, 2),
                log(2023, 3, 1), log(2023, 3, 2)
            )
        )
        parser.nextResult = HistoricalImportParseResult.Success(parsed)
        fakeDailyRepository.entries.add(
            DailyEntry(date = LocalDate.of(2023, 1, 10), freeformNote = "existing")
        )
        fakePeriodRepository.seed(log(2023, 2, 1))

        val outcome = previewUseCase("history.csv", "raw")

        val preview = (outcome as PreviewHistoricalImportUseCase.Outcome.Ready).preview
        // 3 contiguous spans → cycle count per AD-11 formula (spans.size).
        assertEquals(3, preview.summary.cycleCount)
        assertEquals(2, preview.summary.noteCount)
        assertEquals(2023, preview.summary.startYear)
        assertEquals(2026, preview.summary.endYear)
        assertEquals(2, preview.summary.conflictingDateCount)
        assertEquals("history.csv", preview.fileName)
    }

    @Test
    fun preview_doesNotCountCrossTableSameDateAsConflict() {
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(DailyEntry(date = LocalDate.of(2023, 5, 1), freeformNote = "a")),
            periodLogs = emptyList()
        )
        parser.nextResult = HistoricalImportParseResult.Success(parsed)
        fakePeriodRepository.seed(log(2023, 5, 1))

        val outcome = previewUseCase("history.csv", "raw")

        val preview = (outcome as PreviewHistoricalImportUseCase.Outcome.Ready).preview
        assertEquals(0, preview.summary.conflictingDateCount)
    }

    @Test
    fun preview_emptyParsedResultReturnsEmptyFileWithoutThrowing() {
        parser.nextResult = HistoricalImportParseResult.Success(
            ParsedHistoricalImport(emptyList(), emptyList())
        )

        val outcome = previewUseCase("history.csv", "raw")

        assertEquals(
            HistoricalImportError.EmptyFile,
            (outcome as PreviewHistoricalImportUseCase.Outcome.Failed).error
        )
    }

    @Test
    fun preview_singleYearRangeUsesSameStartAndEndYear() {
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(DailyEntry(date = LocalDate.of(2024, 5, 1), freeformNote = "a")),
            periodLogs = emptyList()
        )
        parser.nextResult = HistoricalImportParseResult.Success(parsed)

        val outcome = previewUseCase("history.csv", "raw")

        val preview = (outcome as PreviewHistoricalImportUseCase.Outcome.Ready).preview
        assertEquals(2024, preview.summary.startYear)
        assertEquals(2024, preview.summary.endYear)
        assertEquals(0, preview.summary.conflictingDateCount)
    }

    @Test
    fun preview_validationFailureReturnsImmediatelyWithoutDbAccess() {
        parser.nextResult =
            HistoricalImportParseResult.Failure(HistoricalImportError.InvalidDateFormat(7))

        val outcome = previewUseCase("history.csv", "raw")

        val error = (outcome as PreviewHistoricalImportUseCase.Outcome.Failed).error
        assertEquals(HistoricalImportError.InvalidDateFormat(7), error)
        assertEquals(0, fakeDailyRepository.getRangeCallCount)
        assertEquals(0, fakePeriodRepository.getRangeCallCount)
        assertEquals(0, fakeDailyRepository.applyCallCount)
    }

    // --- Commit: MERGE_NON_EMPTY ------------------------------------------------------

    @Test
    fun commit_mergeAppendsNotesUnionsSymptomsAndKeepsExistingChips() {
        val importDate = LocalDate.of(2023, 1, 10)
        fakeDailyRepository.entries.add(
            DailyEntry(
                date = importDate,
                mood = "pleasant",
                energyLevel = null,
                sleepQuality = null,
                symptoms = listOf("cramps"),
                freeformNote = "existing note"
            )
        )
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(
                DailyEntry(
                    date = importDate,
                    mood = "unpleasant",
                    energyLevel = "high",
                    sleepQuality = "poor",
                    symptoms = listOf("CRAMPS", "headache"),
                    freeformNote = "imported note"
                )
            ),
            periodLogs = listOf(log(2023, 1, 10))
        )

        val result = commitUseCase(parsed, ImportConflictStrategy.MERGE_NON_EMPTY, nowMillis = 5L)

        assertEquals(1, result.importedNotes)
        assertEquals(1, fakeDailyRepository.applyCallCount)
        assertFalse(fakeDailyRepository.appliedOverwrite!!)
        val merged = fakeDailyRepository.appliedEntries!!.single()
        assertEquals("pleasant", merged.mood)
        assertEquals("high", merged.energyLevel)
        assertEquals("poor", merged.sleepQuality)
        assertEquals(listOf("cramps", "headache"), merged.symptoms)
        assertEquals("existing note\nimported note", merged.freeformNote)
        assertEquals(5L, merged.updatedAt)
    }

    @Test
    fun commit_mergeDoesNotDuplicateIdenticalNotes() {
        val importDate = LocalDate.of(2023, 1, 10)
        fakeDailyRepository.entries.add(
            DailyEntry(date = importDate, freeformNote = "same note")
        )
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(
                DailyEntry(date = importDate, freeformNote = "same note")
            ),
            periodLogs = emptyList()
        )

        commitUseCase(parsed, ImportConflictStrategy.MERGE_NON_EMPTY)

        assertEquals("same note", fakeDailyRepository.appliedEntries!!.single().freeformNote)
    }

    @Test
    fun commit_mergeDoesNotDuplicateAlreadyAppendedNoteAndFillsBlankChips() {
        val importDate = LocalDate.of(2023, 1, 10)
        fakeDailyRepository.entries.add(
            DailyEntry(
                date = importDate,
                mood = "   ",
                freeformNote = "local note\nimported note"
            )
        )
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(
                DailyEntry(
                    date = importDate,
                    mood = "pleasant",
                    freeformNote = "imported note"
                )
            ),
            periodLogs = emptyList()
        )

        commitUseCase(parsed, ImportConflictStrategy.MERGE_NON_EMPTY)

        val merged = fakeDailyRepository.appliedEntries!!.single()
        assertEquals("pleasant", merged.mood)
        assertEquals("local note\nimported note", merged.freeformNote)
    }

    @Test
    fun commit_mergeFillsNullFieldsFromImportForNewDates() {
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(
                DailyEntry(
                    date = LocalDate.of(2023, 2, 1),
                    mood = "neutral",
                    symptoms = listOf("bloating")
                )
            ),
            periodLogs = emptyList()
        )

        commitUseCase(parsed, ImportConflictStrategy.MERGE_NON_EMPTY, nowMillis = 9L)

        val entry = fakeDailyRepository.appliedEntries!!.single()
        assertEquals("neutral", entry.mood)
        assertEquals(listOf("bloating"), entry.symptoms)
        assertEquals(9L, entry.updatedAt)
    }

    // --- Commit: OVERWRITE_EXISTING ---------------------------------------------------

    @Test
    fun commit_overwriteReplacesConflictingEntriesAndPeriodLogs() {
        val importDate = LocalDate.of(2023, 1, 10)
        fakeDailyRepository.entries.add(
            DailyEntry(date = importDate, mood = "pleasant", freeformNote = "old")
        )
        fakePeriodRepository.seed(log(2023, 1, 10))
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(
                DailyEntry(date = importDate, mood = "neutral", freeformNote = "new")
            ),
            periodLogs = listOf(
                PeriodLog(date = importDate, flowIntensity = FlowIntensity.HEAVY, isConfirmed = true)
            )
        )

        val result = commitUseCase(parsed, ImportConflictStrategy.OVERWRITE_EXISTING, nowMillis = 3L)

        assertTrue(fakeDailyRepository.appliedOverwrite!!)
        val entry = fakeDailyRepository.appliedEntries!!.single()
        assertEquals("neutral", entry.mood)
        assertEquals("new", entry.freeformNote)
        val periodLog = fakeDailyRepository.appliedPeriodLogs!!.single()
        assertEquals(FlowIntensity.HEAVY, periodLog.flowIntensity)
        assertEquals(1, result.importedNotes)
    }

    @Test
    fun commit_overwriteLeavesNonImportedDatesUntouched() {
        val outsideDate = LocalDate.of(2020, 6, 1)
        fakeDailyRepository.entries.add(
            DailyEntry(date = outsideDate, freeformNote = "outside")
        )
        val parsed = ParsedHistoricalImport(
            dailyEntries = listOf(
                DailyEntry(date = LocalDate.of(2023, 1, 10), freeformNote = "imported")
            ),
            periodLogs = emptyList()
        )

        commitUseCase(parsed, ImportConflictStrategy.OVERWRITE_EXISTING)

        // Only the imported entry is in the write set; the 2020 row is never touched.
        assertEquals(1, fakeDailyRepository.appliedEntries!!.size)
        assertEquals(LocalDate.of(2023, 1, 10), fakeDailyRepository.appliedEntries!!.single().date)
        assertTrue(
            fakeDailyRepository.entries.any {
                it.date == outsideDate && it.freeformNote == "outside"
            }
        )
    }

    // --- Commit: degenerate input -----------------------------------------------------

    @Test
    fun commit_emptyParsedImportWritesNothing() {
        val result = commitUseCase(
            ParsedHistoricalImport(emptyList(), emptyList()),
            ImportConflictStrategy.MERGE_NON_EMPTY
        )

        assertEquals(0, result.importedCycles)
        assertEquals(0, result.importedNotes)
        assertEquals(0, fakeDailyRepository.applyCallCount)
    }

    // --- Fakes ------------------------------------------------------------------------

    private fun log(year: Int, month: Int, day: Int) = PeriodLog(
        date = LocalDate.of(year, month, day),
        flowIntensity = FlowIntensity.MEDIUM,
        isConfirmed = true
    )

    /** Parser stub so the use cases are tested without coupling to the CSV/JSON parser. */
    private class ParserStub : HistoricalDataParser {
        var nextResult: HistoricalImportParseResult =
            HistoricalImportParseResult.Failure(HistoricalImportError.EmptyFile)

        override fun parse(rawContent: String, fileName: String?): HistoricalImportParseResult =
            nextResult
    }

    private class FakeDailyEntryRepository : DailyEntryRepository {
        val entries = mutableListOf<DailyEntry>()
        var appliedEntries: List<DailyEntry>? = null
        var appliedPeriodLogs: List<PeriodLog>? = null
        var appliedOverwrite: Boolean? = null
        var applyCallCount = 0
        var getRangeCallCount = 0

        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> {
            getRangeCallCount++
            return entries.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
        }

        override fun getEntryByDate(date: LocalDate): DailyEntry? =
            entries.firstOrNull { it.date == date }

        override fun upsertEntry(entry: DailyEntry) {
            entries.removeAll { it.date == entry.date }
            entries.add(entry)
        }

        override fun deleteEntryByDate(date: LocalDate) {
            entries.removeAll { it.date == date }
        }

        override fun hasAnyEntries(): Boolean = entries.isNotEmpty()

        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) =
            throw UnsupportedOperationException("Not used by the import path")

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {
            applyCallCount++
            appliedEntries = entriesToUpsert
            appliedPeriodLogs = periodLogsToWrite
            appliedOverwrite = overwriteExistingPeriodLogs
        }
    }

    private class FakePeriodRepository : PeriodRepository {
        private val logs = mutableListOf<PeriodLog>()
        var getRangeCallCount = 0

        fun seed(log: PeriodLog) {
            logs.add(log)
        }

        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> {
            getRangeCallCount++
            return logs.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
                .sortedBy { it.date }
        }

        override fun getAllLogs(): List<PeriodLog> = logs.sortedBy { it.date }

        override fun getLogByDate(date: LocalDate): PeriodLog? = logs.firstOrNull { it.date == date }

        override fun upsertLog(log: PeriodLog): Long {
            logs.removeAll { it.date == log.date }
            logs.add(log)
            return log.id
        }

        override fun deleteLogByDate(date: LocalDate) {
            logs.removeAll { it.date == date }
        }

        override fun hasAnyLogs(): Boolean = logs.isNotEmpty()
    }

    private class FakeCyclePreferencesStore : CyclePreferencesStore {
        var storedBaselineCycleLength: Int = 28
        var storedBaselinePeriodDuration: Int = 5
        var storedIncludedAnomalyStartDates: Set<LocalDate> = emptySet()

        override fun getBaselineCycleLength(): Int = storedBaselineCycleLength

        override fun setBaselineCycleLength(days: Int) {
            storedBaselineCycleLength = days
        }

        override fun getBaselinePeriodDuration(): Int = storedBaselinePeriodDuration

        override fun setBaselinePeriodDuration(days: Int) {
            storedBaselinePeriodDuration = days
        }

        override fun getIncludedAnomalyStartDates(): Set<LocalDate> = storedIncludedAnomalyStartDates

        override fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean) {
            storedIncludedAnomalyStartDates = if (included) {
                storedIncludedAnomalyStartDates + cycleStartDate
            } else {
                storedIncludedAnomalyStartDates - cycleStartDate
            }
        }

        override fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<LocalDate>) {
            storedIncludedAnomalyStartDates =
                storedIncludedAnomalyStartDates intersect validCycleStartDates
        }
    }
}
