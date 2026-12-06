package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.CalendarDaySummary
import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.StatusDotCategory
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import java.time.LocalDate

/**
 * Pure domain use case that computes per-day calendar summaries, delegating confirmed period
 * span reconstruction and projected span computation to [PredictCyclesUseCase] (AD-11).
 */
class GetCalendarMonthUseCase(
    private val periodRepository: PeriodRepository,
    private val dailyEntryRepository: DailyEntryRepository,
    private val predictCyclesUseCase: PredictCyclesUseCase
) {

    operator fun invoke(
        gridStartDate: LocalDate,
        gridEndDate: LocalDate
    ): Map<LocalDate, CalendarDaySummary> {
        if (gridStartDate.isAfter(gridEndDate)) return emptyMap()

        val confirmedLogs = periodRepository.getAllLogs().filter { it.isConfirmed }
        val prediction =
            predictCyclesUseCase.computeFromLogs(confirmedLogs, horizonEndDate = gridEndDate)
        val confirmedSpans = prediction.confirmedSpans
        val projectedSpans = prediction.projectedSpans
        val logsByDate = confirmedLogs.associateBy { it.date }

        val entriesByDate = dailyEntryRepository
            .getEntriesByDateRange(gridStartDate, gridEndDate)
            .associateBy { it.date }

        val summaries = LinkedHashMap<LocalDate, CalendarDaySummary>()
        var cursor = gridStartDate
        while (!cursor.isAfter(gridEndDate)) {
            // Confirmed spans always take precedence over projected spans.
            val confirmedSpan = confirmedSpans.firstOrNull { it.contains(cursor) }
            val span = confirmedSpan ?: projectedSpans.firstOrNull { it.contains(cursor) }
            val entry = entriesByDate[cursor]
            if (span != null || entry != null) {
                val hasWellness = entry != null &&
                    (!entry.energyLevel.isNullOrBlank() || !entry.sleepQuality.isNullOrBlank())
                val hasMood = entry != null && !entry.mood.isNullOrBlank()
                val hasSymptoms = entry != null && entry.symptoms.any { it.isNotBlank() }
                val hasFreeformNote = entry != null && !entry.freeformNote.isNullOrBlank()

                val isPeriodStart = when {
                    span == null -> false
                    span.isConfirmed -> cursor == span.startDate
                    else -> cursor == span.startDate || confirmedSpans.any { it.contains(cursor.minusDays(1)) }
                }
                val isPeriodEnd = when {
                    span == null -> false
                    span.isConfirmed -> cursor == span.endDate
                    else -> cursor == span.endDate || confirmedSpans.any { it.contains(cursor.plusDays(1)) }
                }

                summaries[cursor] = CalendarDaySummary(
                    date = cursor,
                    isPeriodActive = span != null,
                    isPeriodStart = isPeriodStart,
                    isPeriodEnd = isPeriodEnd,
                    isPeriodConfirmed = span?.isConfirmed ?: true,
                    periodFlow = if (span != null && span.isConfirmed) logsByDate[cursor]?.flowIntensity else null,
                    statusDots = computeStatusDots(entry),
                    hasWellness = hasWellness,
                    hasMood = hasMood,
                    hasSymptoms = hasSymptoms,
                    hasFreeformNote = hasFreeformNote
                )
            }
            cursor = cursor.plusDays(1)
        }
        return summaries
    }

    internal fun computeStatusDots(entry: DailyEntry?): List<StatusDotCategory> {
        if (entry == null) return emptyList()
        val dots = mutableListOf<StatusDotCategory>()
        if (entry.symptoms.any { it.isNotBlank() }) {
            dots.add(StatusDotCategory.SYMPTOM)
        }
        if (!entry.mood.isNullOrBlank()) {
            dots.add(StatusDotCategory.MOOD)
        }
        if (!entry.energyLevel.isNullOrBlank() || !entry.sleepQuality.isNullOrBlank()) {
            dots.add(StatusDotCategory.WELLNESS)
        }
        if (dots.isEmpty() && !entry.freeformNote.isNullOrBlank()) {
            dots.add(StatusDotCategory.NOTE)
        }
        return dots.take(MAX_STATUS_DOTS)
    }

    private companion object {
        const val MAX_STATUS_DOTS = 3
    }
}
