package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.CompletedCycle
import com.example.myfoodtracker.domain.model.CycleDefaults
import com.example.myfoodtracker.domain.model.CyclePrediction
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.model.PeriodSpan
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.repository.PeriodRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Single source of truth (AD-11) for contiguous confirmed period span reconstruction
 * (bridging 1-day gaps) and adaptive cycle prediction (FR-8/FR-9/FR-10).
 */
class PredictCyclesUseCase(
    private val periodRepository: PeriodRepository,
    private val cyclePreferencesStore: CyclePreferencesStore
) {

    operator fun invoke(horizonEndDate: LocalDate? = null): CyclePrediction =
        computeFromLogs(periodRepository.getAllLogs().filter { it.isConfirmed }, horizonEndDate)

    /**
     * Computes confirmed and projected spans from already-fetched confirmed logs so callers
     * such as [GetCalendarMonthUseCase] can reuse a single repository read.
     */
    internal fun computeFromLogs(
        logs: List<PeriodLog>,
        horizonEndDate: LocalDate? = null
    ): CyclePrediction {
        val confirmedSpans = reconstructPeriodSpans(logs)
        val includedAnomalyDates = cyclePreferencesStore.getIncludedAnomalyStartDates()

        val completedCycles = computeCompletedCycles(confirmedSpans, includedAnomalyDates)
        val validWindow = completedCycles
            .filter { it.isIncludedInPrediction }
            .takeLast(CycleDefaults.MAX_ROLLING_WINDOW_CYCLES)

        val predictedCycleLength: Int
        val predictedDuration: Int
        var usedAdaptiveAverage = false
        if (validWindow.size >= CycleDefaults.MIN_CYCLES_FOR_ADAPTIVE) {
            predictedCycleLength = validWindow
                .map { it.cycleLengthDays }
                .average()
                .roundToInt().coerceAtLeast(1)
            predictedDuration = validWindow
                .map { it.bleedingDurationDays }
                .average()
                .roundToInt().coerceAtLeast(1)
            usedAdaptiveAverage = true
        } else {
            predictedCycleLength = cyclePreferencesStore.getBaselineCycleLength()
                .coerceIn(CycleDefaults.MIN_CYCLE_LENGTH_DAYS, CycleDefaults.MAX_CYCLE_LENGTH_DAYS)
            predictedDuration = cyclePreferencesStore.getBaselinePeriodDuration()
                .coerceIn(CycleDefaults.MIN_PERIOD_DURATION_DAYS, CycleDefaults.MAX_PERIOD_DURATION_DAYS)
        }

        val projectedSpans = projectSpans(
            confirmedSpans = confirmedSpans,
            predictedCycleLengthDays = predictedCycleLength,
            predictedBleedingDurationDays = predictedDuration,
            horizonEndDate = horizonEndDate
        )

        return CyclePrediction(
            predictedCycleLengthDays = predictedCycleLength,
            predictedBleedingDurationDays = predictedDuration,
            usedAdaptiveAverage = usedAdaptiveAverage,
            validCyclesUsed = validWindow.size,
            completedCycles = completedCycles,
            confirmedSpans = confirmedSpans,
            projectedSpans = projectedSpans
        )
    }

    /**
     * Groups confirmed period logs into contiguous spans, bridging gaps of up to
     * [MAX_BRIDGED_GAP_DAYS] day(s). Single source of truth shared with
     * [GetCalendarMonthUseCase] (AD-11).
     */
    internal fun reconstructPeriodSpans(logs: List<PeriodLog>): List<PeriodSpan> {
        val confirmed = logs.filter { it.isConfirmed }
        if (confirmed.isEmpty()) return emptyList()
        val sorted = confirmed.sortedBy { it.date }
        val spans = mutableListOf<PeriodSpan>()
        var groupStart = sorted.first()
        var groupEnd = sorted.first()

        for (index in 1 until sorted.size) {
            val current = sorted[index]
            val gapDays = ChronoUnit.DAYS.between(groupEnd.date, current.date) - 1
            if (gapDays <= MAX_BRIDGED_GAP_DAYS) {
                groupEnd = current
            } else {
                spans.add(
                    PeriodSpan(
                        startDate = groupStart.date,
                        endDate = groupEnd.date,
                        isConfirmed = true
                    )
                )
                groupStart = current
                groupEnd = current
            }
        }

        spans.add(
            PeriodSpan(
                startDate = groupStart.date,
                endDate = groupEnd.date,
                isConfirmed = true
            )
        )
        return spans
    }

    private fun computeCompletedCycles(
        confirmedSpans: List<PeriodSpan>,
        includedAnomalyDates: Set<LocalDate>
    ): List<CompletedCycle> {
        if (confirmedSpans.size < 2) return emptyList()
        val cycles = mutableListOf<CompletedCycle>()
        for (i in 0 until confirmedSpans.size - 1) {
            val currentSpan = confirmedSpans[i]
            val nextSpan = confirmedSpans[i + 1]
            val cycleLengthDays =
                ChronoUnit.DAYS.between(currentSpan.startDate, nextSpan.startDate).toInt()
            val isAnomaly =
                cycleLengthDays < CycleDefaults.ANOMALY_MIN_DAYS ||
                    cycleLengthDays > CycleDefaults.ANOMALY_MAX_DAYS
            cycles.add(
                CompletedCycle(
                    startDate = currentSpan.startDate,
                    endDate = nextSpan.startDate.minusDays(1),
                    cycleLengthDays = cycleLengthDays,
                    bleedingDurationDays = currentSpan.durationDays,
                    isAnomaly = isAnomaly,
                    isIncludedInPrediction = !isAnomaly || includedAnomalyDates.contains(currentSpan.startDate)
                )
            )
        }
        return cycles
    }

    private fun projectSpans(
        confirmedSpans: List<PeriodSpan>,
        predictedCycleLengthDays: Int,
        predictedBleedingDurationDays: Int,
        horizonEndDate: LocalDate?
    ): List<PeriodSpan> {
        if (confirmedSpans.isEmpty()) return emptyList()
        val lastStart = confirmedSpans.last().startDate
        val projected = mutableListOf<PeriodSpan>()
        var k = 1
        while (k <= MAX_PROJECTED_CYCLES) {
            val start = lastStart.plusDays(k.toLong() * predictedCycleLengthDays)
            if (k > 1 && (horizonEndDate == null || start.isAfter(horizonEndDate))) break
            val end = start.plusDays((predictedBleedingDurationDays - 1).toLong())
            projected.add(
                PeriodSpan(startDate = start, endDate = end, isConfirmed = false)
            )
            k++
        }
        return projected
    }

    private companion object {
        const val MAX_BRIDGED_GAP_DAYS = 1L
        const val MAX_PROJECTED_CYCLES = 120
    }
}
