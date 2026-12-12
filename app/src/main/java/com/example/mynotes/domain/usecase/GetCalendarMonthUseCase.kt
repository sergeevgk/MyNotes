package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.model.CalendarDaySummary
import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.DailyEntryOptions
import com.example.mynotes.domain.model.PeriodLog
import com.example.mynotes.domain.model.PeriodSpan
import com.example.mynotes.domain.model.StatusDotTone
import com.example.mynotes.domain.repository.DailyEntryRepository
import com.example.mynotes.domain.repository.PeriodRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit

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
        gridEndDate: LocalDate,
        includeDates: Set<LocalDate> = emptySet()
    ): Map<LocalDate, CalendarDaySummary> {
        val allLogs = periodRepository.getAllLogs()
        val maxExtraDate = includeDates.maxOrNull()
        val horizonEndDate = if (maxExtraDate != null && maxExtraDate.isAfter(gridEndDate)) {
            maxExtraDate
        } else {
            gridEndDate
        }
        val prediction =
            predictCyclesUseCase.computeFromLogs(allLogs, horizonEndDate = horizonEndDate)
        val confirmedSpans = prediction.confirmedSpans
        val projectedSpans = prediction.projectedSpans
        val logsByDate = allLogs.filter { it.isConfirmed }.associateBy { it.date }

        val entriesByDate = dailyEntryRepository
            .getEntriesByDateRange(gridStartDate, gridEndDate)
            .associateBy { it.date }

        val summaries = LinkedHashMap<LocalDate, CalendarDaySummary>()
        var cursor = gridStartDate
        while (!cursor.isAfter(gridEndDate)) {
            val entry = entriesByDate[cursor]
            val summary = buildDaySummary(
                date = cursor,
                entry = entry,
                confirmedSpans = confirmedSpans,
                projectedSpans = projectedSpans,
                logsByDate = logsByDate,
                forceInclude = cursor in includeDates
            )
            if (summary != null) {
                summaries[cursor] = summary
            }
            cursor = cursor.plusDays(1)
        }

        for (extraDate in includeDates) {
            if (extraDate !in summaries) {
                val entry = dailyEntryRepository.getEntryByDate(extraDate)
                val summary = buildDaySummary(
                    date = extraDate,
                    entry = entry,
                    confirmedSpans = confirmedSpans,
                    projectedSpans = projectedSpans,
                    logsByDate = logsByDate,
                    forceInclude = true
                )
                if (summary != null) {
                    summaries[extraDate] = summary
                }
            }
        }

        return summaries
    }

    private fun buildDaySummary(
        date: LocalDate,
        entry: DailyEntry?,
        confirmedSpans: List<PeriodSpan>,
        projectedSpans: List<PeriodSpan>,
        logsByDate: Map<LocalDate, PeriodLog>,
        forceInclude: Boolean
    ): CalendarDaySummary? {
        // Confirmed spans always take precedence over projected spans.
        val confirmedSpan = confirmedSpans.firstOrNull { it.contains(date) }
        val span = confirmedSpan ?: projectedSpans.firstOrNull { it.contains(date) }
        if (span == null && entry == null && !forceInclude) {
            return null
        }

        val hasWellness = entry != null &&
            (!entry.energyLevel.isNullOrBlank() || !entry.sleepQuality.isNullOrBlank())
        val hasMood = entry != null && !entry.mood.isNullOrBlank()
        val hasSymptoms = entry != null && entry.symptoms.any { it.isNotBlank() }
        val hasFreeformNote = entry != null && !entry.freeformNote.isNullOrBlank()
        val hasLoggedData = logsByDate[date] != null || entry != null

        val isPeriodStart = when {
            span == null -> false
            span.isConfirmed -> date == span.startDate
            else -> date == span.startDate || confirmedSpans.any { it.contains(date.minusDays(1)) }
        }
        val isPeriodEnd = when {
            span == null -> false
            span.isConfirmed -> date == span.endDate
            else -> date == span.endDate || confirmedSpans.any { it.contains(date.plusDays(1)) }
        }

        return CalendarDaySummary(
            date = date,
            isPeriodActive = span != null,
            isPeriodStart = isPeriodStart,
            isPeriodEnd = isPeriodEnd,
            isPeriodConfirmed = span?.isConfirmed ?: true,
            periodFlow = if (span != null && span.isConfirmed) logsByDate[date]?.flowIntensity else null,
            hasLoggedData = hasLoggedData,
            cycleDay = computeCycleDay(date, confirmedSpans),
            statusDots = computeStatusDots(entry),
            mood = entry?.mood?.trim()?.takeIf { it.isNotEmpty() },
            energyLevel = entry?.energyLevel?.trim()?.takeIf { it.isNotEmpty() },
            sleepQuality = entry?.sleepQuality?.trim()?.takeIf { it.isNotEmpty() },
            symptoms = entry?.symptoms?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList(),
            freeformNote = entry?.freeformNote?.trim()?.takeIf { it.isNotEmpty() },
            hasWellness = hasWellness,
            hasMood = hasMood,
            hasSymptoms = hasSymptoms,
            hasFreeformNote = hasFreeformNote
        )
    }

    internal fun computeCycleDay(date: LocalDate, confirmedSpans: List<PeriodSpan>): Int? {
        val latestPriorSpan = confirmedSpans.lastOrNull { !it.startDate.isAfter(date) } ?: return null
        return ChronoUnit.DAYS.between(latestPriorSpan.startDate, date).toInt() + 1
    }

    internal fun computeStatusDots(entry: DailyEntry?): List<StatusDotTone> {
        if (entry == null) return emptyList()
        val dots = mutableListOf<StatusDotTone>()

        when (entry.mood?.trim()?.lowercase()) {
            DailyEntryOptions.MOOD_PLEASANT -> dots.add(StatusDotTone.GREEN)
            DailyEntryOptions.MOOD_NEUTRAL -> dots.add(StatusDotTone.YELLOW)
            DailyEntryOptions.MOOD_SWINGING -> dots.add(StatusDotTone.ORANGE)
            DailyEntryOptions.MOOD_UNPLEASANT -> dots.add(StatusDotTone.RED)
        }

        when (entry.energyLevel?.trim()?.lowercase()) {
            DailyEntryOptions.ENERGY_HIGH -> dots.add(StatusDotTone.GREEN)
            DailyEntryOptions.ENERGY_LOW -> dots.add(StatusDotTone.RED)
        }

        val negativeSymptomCount = entry.symptoms.count { symptom ->
            val normalized = symptom.trim()
            normalized.isNotEmpty() && !normalized.equals(DailyEntryOptions.SYMPTOM_FEEL_GOOD, ignoreCase = true)
        }
        val symptomTone = when {
            negativeSymptomCount == 0 -> StatusDotTone.GREEN
            negativeSymptomCount <= 2 -> StatusDotTone.YELLOW
            else -> StatusDotTone.RED
        }
        dots.add(symptomTone)

        return dots
    }
}
