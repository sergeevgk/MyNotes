package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.DailyEntryOptions
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.model.PeriodLog
import com.example.mynotes.domain.model.StatusDotTone
import com.example.mynotes.domain.repository.DailyEntryRepository
import com.example.mynotes.domain.repository.PeriodRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class GetCalendarMonthUseCaseTest {

    private lateinit var periodRepository: FakePeriodRepository
    private lateinit var dailyEntryRepository: FakeDailyEntryRepository
    private lateinit var cyclePreferencesStore: FakeCyclePreferencesStore
    private lateinit var useCase: GetCalendarMonthUseCase

    private val gridStart = LocalDate.of(2026, 11, 1)
    private val gridEnd = LocalDate.of(2026, 12, 5)

    @Before
    fun setUp() {
        periodRepository = FakePeriodRepository()
        dailyEntryRepository = FakeDailyEntryRepository()
        cyclePreferencesStore = FakeCyclePreferencesStore()
        useCase = GetCalendarMonthUseCase(
            periodRepository = periodRepository,
            dailyEntryRepository = dailyEntryRepository,
            predictCyclesUseCase = PredictCyclesUseCase(periodRepository, cyclePreferencesStore)
        )
    }

    @Test
    fun `1-day isolated period span has isPeriodStart true and isPeriodEnd true`() {
        val date = LocalDate.of(2026, 11, 10)
        periodRepository.seed(PeriodLog(date = date, flowIntensity = FlowIntensity.LIGHT))

        val summaries = useCase(gridStart, gridEnd)
        val day = summaries[date]

        assertNotNull(day)
        assertTrue(day!!.isPeriodActive)
        assertTrue(day.isPeriodStart)
        assertTrue(day.isPeriodEnd)
        assertTrue(day.isPeriodConfirmed)
        assertEquals(FlowIntensity.LIGHT, day.periodFlow)
    }

    @Test
    fun `multi-day contiguous span sets start, middle, and end flags accurately`() {
        (3..7).forEach { dayOfMonth ->
            periodRepository.seed(
                PeriodLog(date = LocalDate.of(2026, 11, dayOfMonth), flowIntensity = FlowIntensity.MEDIUM)
            )
        }

        val summaries = useCase(gridStart, gridEnd)

        val day3 = summaries[LocalDate.of(2026, 11, 3)]!!
        val day5 = summaries[LocalDate.of(2026, 11, 5)]!!
        val day7 = summaries[LocalDate.of(2026, 11, 7)]!!

        assertTrue(day3.isPeriodStart)
        assertFalse(day3.isPeriodEnd)

        assertFalse(day5.isPeriodStart)
        assertFalse(day5.isPeriodEnd)

        assertFalse(day7.isPeriodStart)
        assertTrue(day7.isPeriodEnd)
    }

    @Test
    fun `1-day gap between logs is bridged into a single continuous span`() {
        listOf(1, 2, 4, 5).forEach { dayOfMonth ->
            periodRepository.seed(
                PeriodLog(date = LocalDate.of(2026, 11, dayOfMonth), flowIntensity = FlowIntensity.MEDIUM)
            )
        }

        val summaries = useCase(gridStart, gridEnd)

        val day1 = summaries[LocalDate.of(2026, 11, 1)]!!
        val day3 = summaries[LocalDate.of(2026, 11, 3)]!!
        val day5 = summaries[LocalDate.of(2026, 11, 5)]!!

        assertTrue(day1.isPeriodStart)
        assertFalse(day1.isPeriodEnd)
        assertEquals(FlowIntensity.MEDIUM, day1.periodFlow)

        assertTrue(day3.isPeriodActive)
        assertFalse(day3.isPeriodStart)
        assertFalse(day3.isPeriodEnd)
        assertNull(day3.periodFlow)

        assertFalse(day5.isPeriodStart)
        assertTrue(day5.isPeriodEnd)
    }

    @Test
    fun `2-day gap produces two separate period spans`() {
        listOf(1, 2, 5, 6).forEach { dayOfMonth ->
            periodRepository.seed(
                PeriodLog(date = LocalDate.of(2026, 11, dayOfMonth), flowIntensity = FlowIntensity.HEAVY)
            )
        }

        val summaries = useCase(gridStart, gridEnd)

        val day2 = summaries[LocalDate.of(2026, 11, 2)]!!
        val day5 = summaries[LocalDate.of(2026, 11, 5)]!!

        assertFalse(day2.isPeriodStart)
        assertTrue(day2.isPeriodEnd)
        assertNull(summaries[LocalDate.of(2026, 11, 3)])
        assertNull(summaries[LocalDate.of(2026, 11, 4)])
        assertTrue(day5.isPeriodStart)
        assertFalse(day5.isPeriodEnd)
    }

    @Test
    fun `unconfirmed period logs are excluded from confirmed spans`() {
        val confirmedDate = LocalDate.of(2026, 11, 2)
        val unconfirmedDate = LocalDate.of(2026, 11, 3)
        periodRepository.seed(PeriodLog(date = confirmedDate, flowIntensity = FlowIntensity.MEDIUM, isConfirmed = true))
        periodRepository.seed(PeriodLog(date = unconfirmedDate, flowIntensity = FlowIntensity.LIGHT, isConfirmed = false))

        val summaries = useCase(gridStart, gridEnd)

        val confirmedDay = summaries[confirmedDate]
        assertNotNull(confirmedDay)
        assertTrue(confirmedDay!!.isPeriodStart)
        assertTrue(confirmedDay.isPeriodEnd)
        assertNull(summaries[unconfirmedDate])
    }

    @Test
    fun `status dots map mood 4-step energy 2-step and combined symptoms in fixed order`() {
        val pleasantHighDate = LocalDate.of(2026, 11, 12)
        val neutralLowDate = LocalDate.of(2026, 11, 13)
        val swingingDate = LocalDate.of(2026, 11, 14)
        val unpleasantDate = LocalDate.of(2026, 11, 15)

        dailyEntryRepository.seed(
            DailyEntry(
                date = pleasantHighDate,
                mood = DailyEntryOptions.MOOD_PLEASANT,
                energyLevel = DailyEntryOptions.ENERGY_HIGH,
                sleepQuality = DailyEntryOptions.SLEEP_WELL_RESTED,
                symptoms = listOf(DailyEntryOptions.SYMPTOM_CRAMPS),
                freeformNote = "Note text"
            )
        )
        dailyEntryRepository.seed(
            DailyEntry(
                date = neutralLowDate,
                mood = DailyEntryOptions.MOOD_NEUTRAL,
                energyLevel = DailyEntryOptions.ENERGY_LOW,
                symptoms = listOf(DailyEntryOptions.SYMPTOM_CRAMPS, DailyEntryOptions.SYMPTOM_BLOATING)
            )
        )
        dailyEntryRepository.seed(
            DailyEntry(
                date = swingingDate,
                mood = DailyEntryOptions.MOOD_SWINGING,
                symptoms = listOf(
                    DailyEntryOptions.SYMPTOM_CRAMPS,
                    DailyEntryOptions.SYMPTOM_HEADACHE,
                    DailyEntryOptions.SYMPTOM_NAUSEA
                )
            )
        )
        dailyEntryRepository.seed(
            DailyEntry(
                date = unpleasantDate,
                mood = DailyEntryOptions.MOOD_UNPLEASANT,
                energyLevel = DailyEntryOptions.ENERGY_LOW,
                symptoms = emptyList()
            )
        )

        val summaries = useCase(gridStart, gridEnd)

        val pleasantDay = summaries[pleasantHighDate]!!
        assertEquals(
            listOf(StatusDotTone.GREEN, StatusDotTone.GREEN, StatusDotTone.YELLOW),
            pleasantDay.statusDots
        )
        assertTrue(pleasantDay.hasSymptoms)
        assertTrue(pleasantDay.hasMood)
        assertTrue(pleasantDay.hasWellness)
        assertTrue(pleasantDay.hasFreeformNote)
        assertTrue(pleasantDay.hasLoggedData)
        assertEquals(DailyEntryOptions.MOOD_PLEASANT, pleasantDay.mood)
        assertEquals(DailyEntryOptions.ENERGY_HIGH, pleasantDay.energyLevel)
        assertEquals("Note text", pleasantDay.freeformNote)

        assertEquals(
            listOf(StatusDotTone.YELLOW, StatusDotTone.RED, StatusDotTone.YELLOW),
            summaries[neutralLowDate]!!.statusDots
        )
        assertEquals(
            listOf(StatusDotTone.ORANGE, StatusDotTone.RED),
            summaries[swingingDate]!!.statusDots
        )
        assertEquals(
            listOf(StatusDotTone.RED, StatusDotTone.RED, StatusDotTone.GREEN),
            summaries[unpleasantDate]!!.statusDots
        )
    }

    @Test
    fun `feel_good symptom is excluded from negative symptom count and empty days emit 0 dots`() {
        val feelGoodOnlyDate = LocalDate.of(2026, 11, 14)
        val feelGoodPlusTwoDate = LocalDate.of(2026, 11, 15)
        val periodOnlyDate = LocalDate.of(2026, 11, 16)
        val emptyDate = LocalDate.of(2026, 11, 17)

        dailyEntryRepository.seed(
            DailyEntry(date = feelGoodOnlyDate, symptoms = listOf(DailyEntryOptions.SYMPTOM_FEEL_GOOD))
        )
        dailyEntryRepository.seed(
            DailyEntry(
                date = feelGoodPlusTwoDate,
                symptoms = listOf(
                    DailyEntryOptions.SYMPTOM_FEEL_GOOD,
                    DailyEntryOptions.SYMPTOM_HEADACHE,
                    DailyEntryOptions.SYMPTOM_GAS
                )
            )
        )
        periodRepository.seed(PeriodLog(date = periodOnlyDate, flowIntensity = FlowIntensity.MEDIUM))

        val summaries = useCase(gridStart, gridEnd)

        assertEquals(listOf(StatusDotTone.GREEN), summaries[feelGoodOnlyDate]!!.statusDots)
        assertEquals(listOf(StatusDotTone.YELLOW), summaries[feelGoodPlusTwoDate]!!.statusDots)
        assertEquals(emptyList<StatusDotTone>(), summaries[periodOnlyDate]!!.statusDots)
        assertTrue(summaries[periodOnlyDate]!!.hasLoggedData)
        assertNull(summaries[emptyDate])
    }

    @Test
    fun `unrecognized mood energy and blank symptoms are ignored`() {
        val date = LocalDate.of(2026, 11, 16)
        dailyEntryRepository.seed(
            DailyEntry(
                date = date,
                mood = "unknown_mood",
                energyLevel = "   ",
                symptoms = listOf("", "   "),
                freeformNote = "Only a note"
            )
        )

        val summaries = useCase(gridStart, gridEnd)
        val day = summaries[date]!!

        assertFalse(day.hasSymptoms)
        assertEquals(listOf(StatusDotTone.GREEN), day.statusDots)
    }

    @Test
    fun `cycleDay computes 1-based offset from latest prior confirmed period and supports includeDates`() {
        val periodStart = LocalDate.of(2026, 11, 2)
        val dayTen = periodStart.plusDays(9) // Nov 11 (empty day)
        val beforePeriod = LocalDate.of(2026, 11, 1) // empty day before any confirmed period
        periodRepository.seed(PeriodLog(date = periodStart, flowIntensity = FlowIntensity.MEDIUM))
        periodRepository.seed(PeriodLog(date = periodStart.plusDays(1), flowIntensity = FlowIntensity.MEDIUM))

        val summaries = useCase(gridStart, gridEnd, includeDates = setOf(dayTen, beforePeriod))

        assertEquals(1, summaries[periodStart]!!.cycleDay)
        assertEquals(2, summaries[periodStart.plusDays(1)]!!.cycleDay)
        assertEquals(10, summaries[dayTen]!!.cycleDay)
        assertFalse(summaries[dayTen]!!.hasLoggedData)
        assertEquals(emptyList<StatusDotTone>(), summaries[dayTen]!!.statusDots)
        assertNull(summaries[beforePeriod]!!.cycleDay)
        assertFalse(summaries[beforePeriod]!!.hasLoggedData)
    }

    @Test
    fun `bridged gap day and projected day have hasLoggedData false`() {
        periodRepository.seed(PeriodLog(date = LocalDate.of(2026, 11, 1), flowIntensity = FlowIntensity.MEDIUM))
        periodRepository.seed(PeriodLog(date = LocalDate.of(2026, 11, 3), flowIntensity = FlowIntensity.MEDIUM))

        val summaries = useCase(gridStart, gridEnd)

        val bridgedGap = summaries[LocalDate.of(2026, 11, 2)]!!
        assertTrue(bridgedGap.isPeriodActive)
        assertFalse(bridgedGap.hasLoggedData)

        val projectedDay = summaries[LocalDate.of(2026, 11, 29)]!!
        assertTrue(projectedDay.isPeriodActive)
        assertFalse(projectedDay.isPeriodConfirmed)
        assertFalse(projectedDay.hasLoggedData)
        assertEquals(emptyList<StatusDotTone>(), projectedDay.statusDots)
    }

    @Test
    fun `projected future span renders as unconfirmed period pill with null flow`() {
        // Confirmed span 11/1..5; baseline 28d projects 11/29..12/3 (inside the grid).
        (1..5).forEach { dayOfMonth ->
            periodRepository.seed(
                PeriodLog(date = LocalDate.of(2026, 11, dayOfMonth), flowIntensity = FlowIntensity.MEDIUM)
            )
        }

        val summaries = useCase(gridStart, gridEnd)

        val projectedStart = summaries[LocalDate.of(2026, 11, 29)]!!
        assertTrue(projectedStart.isPeriodActive)
        assertTrue(projectedStart.isPeriodStart)
        assertFalse(projectedStart.isPeriodEnd)
        assertFalse(projectedStart.isPeriodConfirmed)
        assertNull(projectedStart.periodFlow)

        val projectedMiddle = summaries[LocalDate.of(2026, 12, 1)]!!
        assertTrue(projectedMiddle.isPeriodActive)
        assertFalse(projectedMiddle.isPeriodStart)
        assertFalse(projectedMiddle.isPeriodEnd)
        assertFalse(projectedMiddle.isPeriodConfirmed)
        assertNull(projectedMiddle.periodFlow)

        val projectedEnd = summaries[LocalDate.of(2026, 12, 3)]!!
        assertTrue(projectedEnd.isPeriodActive)
        assertFalse(projectedEnd.isPeriodStart)
        assertTrue(projectedEnd.isPeriodEnd)
        assertFalse(projectedEnd.isPeriodConfirmed)
    }

    @Test
    fun `confirmed days take precedence over overlapping projected days`() {
        // Long confirmed span 11/1..11/20 with a short custom baseline (18d cycle, 3d
        // duration) projects 11/19..11/21, overlapping confirmed days 11/19-20.
        cyclePreferencesStore.storedBaselineCycleLength = 18
        cyclePreferencesStore.storedBaselinePeriodDuration = 3
        (1..20).forEach { dayOfMonth ->
            periodRepository.seed(
                PeriodLog(date = LocalDate.of(2026, 11, dayOfMonth), flowIntensity = FlowIntensity.MEDIUM)
            )
        }

        val summaries = useCase(gridStart, gridEnd)

        val confirmedOverlap = summaries[LocalDate.of(2026, 11, 19)]!!
        assertTrue(confirmedOverlap.isPeriodActive)
        assertFalse(confirmedOverlap.isPeriodEnd)
        assertTrue(confirmedOverlap.isPeriodConfirmed)
        assertEquals(FlowIntensity.MEDIUM, confirmedOverlap.periodFlow)

        val confirmedOverlap2 = summaries[LocalDate.of(2026, 11, 20)]!!
        assertTrue(confirmedOverlap2.isPeriodConfirmed)
        assertEquals(FlowIntensity.MEDIUM, confirmedOverlap2.periodFlow)

        val projectedTail = summaries[LocalDate.of(2026, 11, 21)]!!
        assertTrue(projectedTail.isPeriodActive)
        assertTrue(projectedTail.isPeriodStart)
        assertTrue(projectedTail.isPeriodEnd)
        assertFalse(projectedTail.isPeriodConfirmed)
        assertNull(projectedTail.periodFlow)
    }

    @Test
    fun `no confirmed spans produce no projected days in the grid`() {
        val summaries = useCase(gridStart, gridEnd)

        assertTrue(summaries.isEmpty())
    }

    private class FakePeriodRepository : PeriodRepository {
        private val logs = mutableListOf<PeriodLog>()

        fun seed(log: PeriodLog) {
            logs.add(log)
        }

        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> =
            logs.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
                .sortedBy { it.date }

        override fun getAllLogs(): List<PeriodLog> = logs.sortedBy { it.date }

        override fun getLogByDate(date: LocalDate): PeriodLog? = logs.firstOrNull { it.date == date }

        override fun hasAnyLogs(): Boolean = logs.isNotEmpty()
    }

    private class FakeCyclePreferencesStore : com.example.mynotes.domain.repository.CyclePreferencesStore {
        var storedBaselineCycleLength: Int = 28
        var storedBaselinePeriodDuration: Int = 5
        var storedIncludedAnomalyStartDates: Set<java.time.LocalDate> = emptySet()

        override fun getBaselineCycleLength(): Int = storedBaselineCycleLength

        override fun setBaselineCycleLength(days: Int) {
            storedBaselineCycleLength = days
        }

        override fun getBaselinePeriodDuration(): Int = storedBaselinePeriodDuration

        override fun setBaselinePeriodDuration(days: Int) {
            storedBaselinePeriodDuration = days
        }

        override fun getIncludedAnomalyStartDates(): Set<java.time.LocalDate> = storedIncludedAnomalyStartDates

        override fun setAnomalyIncluded(cycleStartDate: java.time.LocalDate, included: Boolean) {
            storedIncludedAnomalyStartDates = if (included) {
                storedIncludedAnomalyStartDates + cycleStartDate
            } else {
                storedIncludedAnomalyStartDates - cycleStartDate
            }
        }

        override fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<java.time.LocalDate>) {
            storedIncludedAnomalyStartDates = storedIncludedAnomalyStartDates intersect validCycleStartDates
        }
    }

    private class FakeDailyEntryRepository : DailyEntryRepository {
        private val entries = mutableListOf<DailyEntry>()

        fun seed(entry: DailyEntry) {
            entries.add(entry)
        }

        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> =
            entries.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
                .sortedBy { it.date }

        override fun getEntryByDate(date: LocalDate): DailyEntry? = entries.firstOrNull { it.date == date }

        override fun hasAnyEntries(): Boolean = entries.isNotEmpty()

        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {
            entries.removeAll { it.date == date }
            if (entry != null) entries.add(entry)
        }

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {}
    }
}
