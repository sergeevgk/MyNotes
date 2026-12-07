package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.repository.PeriodRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Pure JVM tests for the post-restore stale anomaly override pruning (AD-11).
 *
 * The use case must derive the set of still-valid anomaly start dates from the
 * single source of truth ([PredictCyclesUseCase] — driven here with its real
 * engine over in-memory fakes) and hand exactly that set to
 * [CyclePreferencesStore.pruneStaleAnomalyOverrides] — never duplicating the
 * span/anomaly math.
 */
class PruneStaleAnomalyOverridesUseCaseTest {

    private lateinit var periodRepository: InMemoryPeriodRepository
    private lateinit var cyclePreferencesStore: RecordingCyclePreferencesStore
    private lateinit var useCase: PruneStaleAnomalyOverridesUseCase

    @Before
    fun setUp() {
        periodRepository = InMemoryPeriodRepository()
        cyclePreferencesStore = RecordingCyclePreferencesStore()
        useCase = PruneStaleAnomalyOverridesUseCase(
            predictCyclesUseCase = PredictCyclesUseCase(periodRepository, cyclePreferencesStore),
            cyclePreferencesStore = cyclePreferencesStore
        )
    }

    @Test
    fun prunesStaleAnomalyStartDates_missingFromRestoredPeriodLogs() {
        val validAnomalyStart = LocalDate.of(2026, 11, 1)
        // 2026-11-01 + 10 days apart -> a 10-day cycle, an anomaly.
        seedSpan(validAnomalyStart, 3)
        seedSpan(validAnomalyStart.plusDays(10), 3)
        cyclePreferencesStore.storedIncludedAnomalyStartDates =
            setOf(validAnomalyStart, LocalDate.of(2026, 5, 1))

        useCase()

        assertEquals(setOf(validAnomalyStart), cyclePreferencesStore.prunedWith)
        assertEquals(
            setOf(validAnomalyStart),
            cyclePreferencesStore.storedIncludedAnomalyStartDates
        )
    }

    @Test
    fun retainsAnomalyStartDates_stillPresentAsAnomalousCycles() {
        val first = LocalDate.of(2026, 10, 1)
        val second = first.plusDays(10)
        val third = second.plusDays(12)
        // Two consecutive short cycles -> both span starts are anomalous.
        seedSpan(first, 3)
        seedSpan(second, 3)
        seedSpan(third, 3)
        cyclePreferencesStore.storedIncludedAnomalyStartDates = setOf(first, second)

        useCase()

        assertEquals(setOf(first, second), cyclePreferencesStore.prunedWith)
        assertEquals(
            setOf(first, second),
            cyclePreferencesStore.storedIncludedAnomalyStartDates
        )
    }

    @Test
    fun prunesOverride_whenCycleStartDateExistsButIsNowNormalLength() {
        val previouslyAnomalousStart = LocalDate.of(2026, 10, 1)
        // In the restored logs this start date begins a regular 28-day cycle.
        seedSpan(previouslyAnomalousStart, 3)
        seedSpan(previouslyAnomalousStart.plusDays(28), 3)
        cyclePreferencesStore.storedIncludedAnomalyStartDates = setOf(previouslyAnomalousStart)

        useCase()

        assertEquals(emptySet<LocalDate>(), cyclePreferencesStore.prunedWith)
        assertTrue(cyclePreferencesStore.storedIncludedAnomalyStartDates.isEmpty())
    }

    @Test
    fun prunesAllOverrides_whenRestoredPeriodLogsHaveNoAnomalousCycles() {
        // 28-day gap -> a regular cycle, not an anomaly.
        seedSpan(LocalDate.of(2026, 10, 1), 3)
        seedSpan(LocalDate.of(2026, 10, 29), 3)
        cyclePreferencesStore.storedIncludedAnomalyStartDates =
            setOf(LocalDate.of(2026, 5, 1))

        useCase()

        assertEquals(emptySet<LocalDate>(), cyclePreferencesStore.prunedWith)
        assertTrue(cyclePreferencesStore.storedIncludedAnomalyStartDates.isEmpty())
    }

    @Test
    fun prunesAllOverrides_whenRestoredPeriodLogsAreEmpty() {
        cyclePreferencesStore.storedIncludedAnomalyStartDates =
            setOf(LocalDate.of(2026, 5, 1))

        useCase()

        assertEquals(emptySet<LocalDate>(), cyclePreferencesStore.prunedWith)
        assertTrue(cyclePreferencesStore.storedIncludedAnomalyStartDates.isEmpty())
        assertEquals(1, cyclePreferencesStore.pruneCallCount)
    }

    @Test
    fun preservesBaselinePreferences_untouched() {
        seedSpan(LocalDate.of(2026, 10, 1), 3)

        useCase()

        assertEquals(28, cyclePreferencesStore.storedBaselineCycleLength)
        assertEquals(5, cyclePreferencesStore.storedBaselinePeriodDuration)
        assertTrue(cyclePreferencesStore.baselineSetterCallCount == 0)
    }

    // --- Test doubles ----------------------------------------------------------------

    private class InMemoryPeriodRepository : PeriodRepository {
        private val logs = mutableListOf<PeriodLog>()

        fun seed(log: PeriodLog) {
            logs.add(log)
        }

        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> =
            logs.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
                .sortedBy { it.date }

        override fun getAllLogs(): List<PeriodLog> = logs.sortedBy { it.date }

        override fun getLogByDate(date: LocalDate): PeriodLog? =
            logs.firstOrNull { it.date == date }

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

    /** Records every prune call so assertions run on the exact handed-over set. */
    private class RecordingCyclePreferencesStore : CyclePreferencesStore {
        var storedBaselineCycleLength: Int = 28
        var storedBaselinePeriodDuration: Int = 5
        var storedIncludedAnomalyStartDates: Set<LocalDate> = emptySet()
        var prunedWith: Set<LocalDate>? = null
        var pruneCallCount: Int = 0
        var baselineSetterCallCount: Int = 0

        override fun getBaselineCycleLength(): Int = storedBaselineCycleLength

        override fun setBaselineCycleLength(days: Int) {
            baselineSetterCallCount++
            storedBaselineCycleLength = days
        }

        override fun getBaselinePeriodDuration(): Int = storedBaselinePeriodDuration

        override fun setBaselinePeriodDuration(days: Int) {
            baselineSetterCallCount++
            storedBaselinePeriodDuration = days
        }

        override fun getIncludedAnomalyStartDates(): Set<LocalDate> =
            storedIncludedAnomalyStartDates

        override fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean) {
            storedIncludedAnomalyStartDates = if (included) {
                storedIncludedAnomalyStartDates + cycleStartDate
            } else {
                storedIncludedAnomalyStartDates - cycleStartDate
            }
        }

        override fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<LocalDate>) {
            prunedWith = validCycleStartDates
            pruneCallCount++
            storedIncludedAnomalyStartDates =
                storedIncludedAnomalyStartDates intersect validCycleStartDates
        }
    }

    // --- Helpers ---------------------------------------------------------------------

    private fun seedSpan(start: LocalDate, lengthDays: Int) {
        (0 until lengthDays).forEach { offset ->
            periodRepository.seed(
                PeriodLog(
                    date = start.plusDays(offset.toLong()),
                    flowIntensity = FlowIntensity.MEDIUM
                )
            )
        }
    }
}
