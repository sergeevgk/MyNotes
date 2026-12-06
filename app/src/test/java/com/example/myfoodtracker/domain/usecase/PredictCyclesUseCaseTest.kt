package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.repository.PeriodRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class PredictCyclesUseCaseTest {

    private lateinit var periodRepository: FakePeriodRepository
    private lateinit var cyclePreferencesStore: FakeCyclePreferencesStore
    private lateinit var useCase: PredictCyclesUseCase

    @Before
    fun setUp() {
        periodRepository = FakePeriodRepository()
        cyclePreferencesStore = FakeCyclePreferencesStore()
        useCase = PredictCyclesUseCase(periodRepository, cyclePreferencesStore)
    }

    private fun seedSpan(start: LocalDate, lengthDays: Int, flow: FlowIntensity = FlowIntensity.MEDIUM) {
        (0 until lengthDays).forEach { offset ->
            periodRepository.seed(
                PeriodLog(date = start.plusDays(offset.toLong()), flowIntensity = flow)
            )
        }
    }

    // ---------- Cold start & zero confirmed spans ----------

    @Test
    fun `0 confirmed spans emits empty projections and cold-start defaults`() {
        val prediction = useCase()

        assertTrue(prediction.confirmedSpans.isEmpty())
        assertTrue(prediction.projectedSpans.isEmpty())
        assertTrue(prediction.completedCycles.isEmpty())
        assertFalse(prediction.usedAdaptiveAverage)
        assertEquals(0, prediction.validCyclesUsed)
        assertEquals(28, prediction.predictedCycleLengthDays)
        assertEquals(5, prediction.predictedBleedingDurationDays)
        assertNull(prediction.nextProjectedSpan)
    }

    @Test
    fun `1 confirmed span cold-start projects first span at startDate + 28 with 5-day duration`() {
        val start = LocalDate.of(2026, 11, 1)
        seedSpan(start, 5)

        val prediction = useCase()

        assertEquals(1, prediction.confirmedSpans.size)
        assertEquals(0, prediction.validCyclesUsed)
        assertFalse(prediction.usedAdaptiveAverage)
        assertEquals(28, prediction.predictedCycleLengthDays)
        assertEquals(5, prediction.predictedBleedingDurationDays)

        assertEquals(1, prediction.projectedSpans.size)
        val projected = prediction.nextProjectedSpan!!
        assertFalse(projected.isConfirmed)
        assertEquals(LocalDate.of(2026, 11, 29), projected.startDate)
        assertEquals(LocalDate.of(2026, 12, 3), projected.endDate)
    }

    @Test
    fun `2 confirmed spans (1 completed cycle) still uses cold-start baseline`() {
        seedSpan(LocalDate.of(2026, 10, 1), 5)
        seedSpan(LocalDate.of(2026, 10, 29), 4)

        val prediction = useCase()

        assertEquals(1, prediction.completedCycles.size)
        assertEquals(1, prediction.validCyclesUsed)
        assertFalse(prediction.usedAdaptiveAverage)
        assertEquals(28, prediction.predictedCycleLengthDays)
    }

    @Test
    fun `3 confirmed spans (2 completed cycles) still uses cold-start baseline`() {
        seedSpan(LocalDate.of(2026, 10, 1), 5)
        seedSpan(LocalDate.of(2026, 10, 29), 4)
        seedSpan(LocalDate.of(2026, 11, 26), 5)

        val prediction = useCase()

        assertEquals(2, prediction.validCyclesUsed)
        assertFalse(prediction.usedAdaptiveAverage)
        assertEquals(28, prediction.predictedCycleLengthDays)
    }

    @Test
    fun `custom baseline in store is used for cold-start projection`() {
        cyclePreferencesStore.storedBaselineCycleLength = 30
        cyclePreferencesStore.storedBaselinePeriodDuration = 4
        seedSpan(LocalDate.of(2026, 11, 1), 5)

        val prediction = useCase()

        assertFalse(prediction.usedAdaptiveAverage)
        assertEquals(30, prediction.predictedCycleLengthDays)
        assertEquals(4, prediction.predictedBleedingDurationDays)

        val projected = prediction.nextProjectedSpan!!
        assertEquals(LocalDate.of(2026, 12, 1), projected.startDate)
        assertEquals(LocalDate.of(2026, 12, 4), projected.endDate)
    }

    // ---------- Adaptive rolling average ----------

    @Test
    fun `3 valid completed cycles switch to adaptive rolling average`() {
        // Cycle lengths 27, 28, 30 (mean 28.33 -> 28); bleeding 4, 5, 6 (mean 5.0 -> 5)
        seedSpan(LocalDate.of(2026, 9, 1), 4)
        seedSpan(LocalDate.of(2026, 9, 28), 5)
        seedSpan(LocalDate.of(2026, 10, 26), 6)
        seedSpan(LocalDate.of(2026, 11, 25), 3)

        val prediction = useCase()

        assertEquals(3, prediction.validCyclesUsed)
        assertTrue(prediction.usedAdaptiveAverage)
        assertEquals(28, prediction.predictedCycleLengthDays)
        assertEquals(5, prediction.predictedBleedingDurationDays)
        assertEquals(3, prediction.completedCycles.size)
        assertEquals(listOf(27, 28, 30), prediction.completedCycles.map { it.cycleLengthDays })
        assertEquals(listOf(4, 5, 6), prediction.completedCycles.map { it.bleedingDurationDays })
        assertEquals(
            listOf(
                LocalDate.of(2026, 9, 27),
                LocalDate.of(2026, 10, 25),
                LocalDate.of(2026, 11, 24)
            ),
            prediction.completedCycles.map { it.endDate }
        )
    }

    @Test
    fun `5 valid completed cycles use all 5 in rolling average`() {
        // Cycle lengths 26, 28, 29, 30, 32 (mean 29.0); bleeding 4, 5, 5, 6, 5 (mean 5.0)
        seedSpan(LocalDate.of(2026, 6, 1), 4)
        seedSpan(LocalDate.of(2026, 6, 27), 5)  // +26
        seedSpan(LocalDate.of(2026, 7, 25), 5)  // +28
        seedSpan(LocalDate.of(2026, 8, 23), 6)  // +29
        seedSpan(LocalDate.of(2026, 9, 22), 5)  // +30
        seedSpan(LocalDate.of(2026, 10, 24), 4) // +32 (ongoing last span excluded from bleeding avg)

        val prediction = useCase()

        assertEquals(5, prediction.completedCycles.size)
        assertEquals(5, prediction.validCyclesUsed)
        assertTrue(prediction.usedAdaptiveAverage)
        assertEquals(29, prediction.predictedCycleLengthDays)
        assertEquals(5, prediction.predictedBleedingDurationDays)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `PeriodSpan rejects endDate before startDate`() {
        com.example.myfoodtracker.domain.model.PeriodSpan(
            startDate = LocalDate.of(2026, 11, 10),
            endDate = LocalDate.of(2026, 11, 5)
        )
    }

    @Test
    fun `rounding is half-up for means ending in 0_5`() {
        // Cycle lengths 28, 28, 29, 29 -> mean 28.5 -> 29; bleeding 4, 4, 5, 5 -> 4.5 -> 5
        seedSpan(LocalDate.of(2026, 8, 1), 4)
        seedSpan(LocalDate.of(2026, 8, 29), 4)
        seedSpan(LocalDate.of(2026, 9, 26), 5)
        seedSpan(LocalDate.of(2026, 10, 25), 5)
        seedSpan(LocalDate.of(2026, 11, 23), 3)

        val prediction = useCase()

        assertEquals(4, prediction.validCyclesUsed)
        assertTrue(prediction.usedAdaptiveAverage)
        assertEquals(29, prediction.predictedCycleLengthDays)
        assertEquals(5, prediction.predictedBleedingDurationDays)
    }

    @Test
    fun `6 completed cycles use the full rolling window`() {
        var start = LocalDate.of(2026, 6, 1)
        repeat(7) { index ->
            seedSpan(start, 4)
            start = start.plusDays(28)
        }

        val prediction = useCase()

        assertEquals(6, prediction.completedCycles.size)
        assertEquals(6, prediction.validCyclesUsed)
        assertTrue(prediction.usedAdaptiveAverage)
        assertEquals(28, prediction.predictedCycleLengthDays)
    }

    @Test
    fun `8 completed cycles use ONLY the most recent 6 window entries`() {
        // First two cycles have 40-day lengths, the rest 28-day lengths.
        var start = LocalDate.of(2026, 1, 1)
        repeat(2) {
            seedSpan(start, 4)
            start = start.plusDays(40)
        }
        repeat(7) {
            seedSpan(start, 4)
            start = start.plusDays(28)
        }

        val prediction = useCase()

        assertEquals(8, prediction.completedCycles.size)
        assertEquals(6, prediction.validCyclesUsed)
        // Oldest 2 (40d) are truncated from the window; mean of six 28d cycles is exactly 28.
        assertEquals(28, prediction.predictedCycleLengthDays)
        assertTrue(prediction.completedCycles.take(2).all { it.cycleLengthDays == 40 })
        assertEquals(
            listOf(28, 28, 28, 28, 28, 28),
            prediction.completedCycles.takeLast(6).map { it.cycleLengthDays }
        )
    }

    // ---------- Anomaly boundaries ----------

    @Test
    fun `cycle of 17 days is an anomaly and cycle of 18 days is valid`() {
        seedSpan(LocalDate.of(2026, 8, 1), 4)
        seedSpan(LocalDate.of(2026, 8, 18), 4) // cycle 1: 17 days -> anomaly
        seedSpan(LocalDate.of(2026, 9, 5), 4)  // cycle 2: 18 days -> valid

        val prediction = useCase()

        assertEquals(2, prediction.completedCycles.size)
        assertTrue(prediction.completedCycles[0].isAnomaly)
        assertFalse(prediction.completedCycles[0].isIncludedInPrediction)
        assertFalse(prediction.completedCycles[1].isAnomaly)
        assertTrue(prediction.completedCycles[1].isIncludedInPrediction)
        assertEquals(1, prediction.validCyclesUsed)
        assertFalse(prediction.usedAdaptiveAverage)
    }

    @Test
    fun `cycle of 60 days is valid and cycle of 61 days is an anomaly`() {
        seedSpan(LocalDate.of(2026, 6, 1), 4)
        seedSpan(LocalDate.of(2026, 7, 31), 4)  // cycle 1: 60 days -> valid
        seedSpan(LocalDate.of(2026, 9, 30), 4)  // cycle 2: 61 days -> anomaly

        val prediction = useCase()

        assertEquals(2, prediction.completedCycles.size)
        assertFalse(prediction.completedCycles[0].isAnomaly)
        assertTrue(prediction.completedCycles[1].isAnomaly)
        assertEquals(1, prediction.validCyclesUsed)
    }

    @Test
    fun `3 total completed cycles with 1 anomaly fall back to cold-start baseline`() {
        // Cycle lengths 28, 65, 29 -> one anomaly (65d) leaves only 2 valid cycles.
        seedSpan(LocalDate.of(2026, 8, 1), 4)
        seedSpan(LocalDate.of(2026, 8, 29), 4)
        seedSpan(LocalDate.of(2026, 11, 2), 4) // 65 days after previous start
        seedSpan(LocalDate.of(2026, 12, 1), 4) // 29 days after previous start

        val prediction = useCase()

        assertEquals(3, prediction.completedCycles.size)
        assertTrue(prediction.completedCycles[1].isAnomaly)
        assertEquals(2, prediction.validCyclesUsed)
        assertFalse(prediction.usedAdaptiveAverage)
        assertEquals(28, prediction.predictedCycleLengthDays)
    }

    @Test
    fun `explicit anomaly inclusion override restores adaptive average`() {
        // Same data as the previous test, but the 65d cycle is explicitly included.
        val anomalousStart = LocalDate.of(2026, 8, 29)
        cyclePreferencesStore.storedIncludedAnomalyStartDates = setOf(anomalousStart)
        seedSpan(LocalDate.of(2026, 8, 1), 4)
        seedSpan(LocalDate.of(2026, 8, 29), 4)
        seedSpan(LocalDate.of(2026, 11, 2), 4)
        seedSpan(LocalDate.of(2026, 12, 1), 4)

        val prediction = useCase()

        assertTrue(prediction.completedCycles[1].isAnomaly)
        assertTrue(prediction.completedCycles[1].isIncludedInPrediction)
        assertEquals(3, prediction.validCyclesUsed)
        assertTrue(prediction.usedAdaptiveAverage)
        // mean(28, 65, 29) = 40.67 -> 41
        assertEquals(41, prediction.predictedCycleLengthDays)
    }

    // ---------- Span reconstruction & log filtering ----------

    @Test
    fun `1-day bridged gap within bleeding does not split into two bogus short cycles`() {
        // Logs on 1, 2, 4, 5 bridge the 1-day gap (day 3) into a single 5-day span.
        listOf(1, 2, 4, 5).forEach { dayOfMonth ->
            periodRepository.seed(
                PeriodLog(date = LocalDate.of(2026, 11, dayOfMonth), flowIntensity = FlowIntensity.MEDIUM)
            )
        }

        val prediction = useCase()

        assertEquals(1, prediction.confirmedSpans.size)
        assertEquals(5, prediction.confirmedSpans[0].durationDays)
        assertTrue(prediction.completedCycles.isEmpty())
    }

    @Test
    fun `unconfirmed period logs are ignored in cycle math`() {
        periodRepository.seed(
            PeriodLog(date = LocalDate.of(2026, 11, 1), flowIntensity = FlowIntensity.LIGHT, isConfirmed = false)
        )
        periodRepository.seed(
            PeriodLog(date = LocalDate.of(2026, 11, 29), flowIntensity = FlowIntensity.LIGHT, isConfirmed = false)
        )
        seedSpan(LocalDate.of(2026, 12, 1), 4)

        val prediction = useCase()

        // Only the December span is confirmed; unconfirmed November logs are excluded.
        assertEquals(1, prediction.confirmedSpans.size)
        assertTrue(prediction.confirmedSpans[0].contains(LocalDate.of(2026, 12, 1)))
        assertTrue(prediction.completedCycles.isEmpty())
    }

    @Test
    fun `unconfirmed log inside confirmed span does not extend duration`() {
        seedSpan(LocalDate.of(2026, 11, 1), 3)
        periodRepository.seed(
            PeriodLog(date = LocalDate.of(2026, 11, 4), flowIntensity = FlowIntensity.LIGHT, isConfirmed = false)
        )
        periodRepository.seed(
            PeriodLog(date = LocalDate.of(2026, 11, 5), flowIntensity = FlowIntensity.MEDIUM)
        )

        val prediction = useCase()

        // Confirmed logs on 1, 2, 3, 5 -> 1-day gap bridged into one span 1..5.
        assertEquals(1, prediction.confirmedSpans.size)
        assertEquals(LocalDate.of(2026, 11, 1), prediction.confirmedSpans[0].startDate)
        assertEquals(LocalDate.of(2026, 11, 5), prediction.confirmedSpans[0].endDate)
        assertEquals(5, prediction.confirmedSpans[0].durationDays)
    }

    // ---------- Horizon & projected spans ----------

    @Test
    fun `multi-month horizon projects repeating spans across the entire horizon`() {
        seedSpan(LocalDate.of(2026, 11, 1), 5)
        val horizonEnd = LocalDate.of(2027, 1, 31)

        val prediction = useCase(horizonEndDate = horizonEnd)

        assertTrue(prediction.projectedSpans.size >= 3)
        // Anchored at 2026-11-01 with 28d cycle: 2026-11-29, 2026-12-27, 2027-01-24, ...
        assertEquals(LocalDate.of(2026, 11, 29), prediction.projectedSpans[0].startDate)
        assertEquals(LocalDate.of(2026, 12, 27), prediction.projectedSpans[1].startDate)
        assertEquals(LocalDate.of(2027, 1, 24), prediction.projectedSpans[2].startDate)
        assertTrue(prediction.projectedSpans.all { !it.isConfirmed })
        assertTrue(prediction.projectedSpans.last().startDate.isBefore(horizonEnd))
        // Every projected span covers 5 bleeding days.
        assertTrue(prediction.projectedSpans.all { it.durationDays == 5 })
    }

    @Test
    fun `null horizon still emits at least the next projected span`() {
        seedSpan(LocalDate.of(2026, 11, 1), 5)

        val prediction = useCase(horizonEndDate = null)

        assertEquals(1, prediction.projectedSpans.size)
        assertEquals(LocalDate.of(2026, 11, 29), prediction.nextProjectedSpan!!.startDate)
    }

    @Test
    fun `operator invoke reads logs from repository without explicit computeFromLogs call`() {
        seedSpan(LocalDate.of(2026, 11, 1), 5)

        val viaOperator = useCase()
        val viaCompute = useCase.computeFromLogs(
            periodRepository.getAllLogs().filter { it.isConfirmed },
            horizonEndDate = null
        )

        assertEquals(viaOperator.projectedSpans, viaCompute.projectedSpans)
        assertEquals(viaOperator.predictedCycleLengthDays, viaCompute.predictedCycleLengthDays)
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
            storedIncludedAnomalyStartDates = storedIncludedAnomalyStartDates intersect validCycleStartDates
        }
    }
}
