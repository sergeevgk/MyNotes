package com.example.myfoodtracker.domain.model

import java.time.LocalDate

object CycleDefaults {
    const val DEFAULT_CYCLE_LENGTH_DAYS = 28
    const val MIN_CYCLE_LENGTH_DAYS = 18
    const val MAX_CYCLE_LENGTH_DAYS = 60

    const val DEFAULT_PERIOD_DURATION_DAYS = 5
    const val MIN_PERIOD_DURATION_DAYS = 1
    const val MAX_PERIOD_DURATION_DAYS = 15

    const val ANOMALY_MIN_DAYS = 18
    const val ANOMALY_MAX_DAYS = 60

    const val MIN_CYCLES_FOR_ADAPTIVE = 3
    const val MAX_ROLLING_WINDOW_CYCLES = 6
}

/**
 * A completed cycle between two consecutive confirmed period spans.
 * [startDate] is the first day of bleeding and [endDate] is the inclusive last day
 * of the cycle (the day before the next confirmed period starts).
 * Reusable directly by Story 4.2 Settings anomaly list.
 */
data class CompletedCycle(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val cycleLengthDays: Int,
    val bleedingDurationDays: Int,
    val isAnomaly: Boolean,
    val isIncludedInPrediction: Boolean
)

/**
 * Pure domain result of the cycle prediction engine.
 */
data class CyclePrediction(
    val predictedCycleLengthDays: Int,
    val predictedBleedingDurationDays: Int,
    val usedAdaptiveAverage: Boolean,
    val validCyclesUsed: Int,
    val completedCycles: List<CompletedCycle>,
    val confirmedSpans: List<PeriodSpan>,
    val projectedSpans: List<PeriodSpan>
) {
    val nextProjectedSpan: PeriodSpan?
        get() = projectedSpans.firstOrNull()
}
