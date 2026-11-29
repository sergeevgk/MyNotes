package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.CalendarDaySummary
import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.model.PeriodSpan
import com.example.myfoodtracker.domain.model.StatusDotCategory
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Pure domain use case that reconstructs confirmed period spans (bridging 1-day gaps without
 * mutating underlying records) and computes deterministic status dot categories for a date range.
 */
class GetCalendarMonthUseCase(
    private val periodRepository: PeriodRepository,
    private val dailyEntryRepository: DailyEntryRepository
) {

    operator fun invoke(
        gridStartDate: LocalDate,
        gridEndDate: LocalDate
    ): Map<LocalDate, CalendarDaySummary> {
        if (gridStartDate.isAfter(gridEndDate)) return emptyMap()

        val confirmedLogs = periodRepository
            .getLogsByDateRange(
                startDate = gridStartDate.minusDays(SPAN_LOOKAHEAD_DAYS),
                endDate = gridEndDate.plusDays(SPAN_LOOKAHEAD_DAYS)
            )
            .filter { it.isConfirmed }

        val spans = reconstructPeriodSpans(confirmedLogs)
        val logsByDate = confirmedLogs.associateBy { it.date }

        val entriesByDate = dailyEntryRepository
            .getEntriesByDateRange(gridStartDate, gridEndDate)
            .associateBy { it.date }

        val summaries = LinkedHashMap<LocalDate, CalendarDaySummary>()
        var cursor = gridStartDate
        while (!cursor.isAfter(gridEndDate)) {
            val span = spans.firstOrNull { it.contains(cursor) }
            val entry = entriesByDate[cursor]
            if (span != null || entry != null) {
                val hasWellness = entry != null &&
                    (!entry.energyLevel.isNullOrBlank() || !entry.sleepQuality.isNullOrBlank())
                val hasMood = entry != null && !entry.mood.isNullOrBlank()
                val hasSymptoms = entry != null && entry.symptoms.any { it.isNotBlank() }
                val hasFreeformNote = entry != null && !entry.freeformNote.isNullOrBlank()

                summaries[cursor] = CalendarDaySummary(
                    date = cursor,
                    isPeriodActive = span != null,
                    isPeriodStart = span != null && cursor == span.startDate,
                    isPeriodEnd = span != null && cursor == span.endDate,
                    isPeriodConfirmed = span?.isConfirmed ?: true,
                    periodFlow = if (span != null) logsByDate[cursor]?.flowIntensity else null,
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
        const val SPAN_LOOKAHEAD_DAYS = 14L
        const val MAX_BRIDGED_GAP_DAYS = 1L
        const val MAX_STATUS_DOTS = 3
    }
}
