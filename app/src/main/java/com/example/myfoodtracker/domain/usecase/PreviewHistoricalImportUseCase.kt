package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.HistoricalImportPreview
import com.example.myfoodtracker.domain.model.HistoricalImportParseResult
import com.example.myfoodtracker.domain.model.HistoricalImportSummary
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.HistoricalDataParser
import com.example.myfoodtracker.domain.repository.PeriodRepository

/**
 * Validates a picked history file and builds the confirm-dialog preview
 * (story 5.1, AC #2-#5). Runs entirely off the main thread (AD-2); on a
 * validation failure it returns [Outcome.Failed] immediately with zero DB
 * queries and zero DB writes.
 *
 * `PredictCyclesUseCase.reconstructPeriodSpans` is the single source of truth
 * for the cycle count (AD-11), so the preview matches the Calendar 1:1.
 */
class PreviewHistoricalImportUseCase(
    private val historicalDataParser: HistoricalDataParser,
    private val dailyEntryRepository: DailyEntryRepository,
    private val periodRepository: PeriodRepository,
    private val predictCyclesUseCase: PredictCyclesUseCase
) {

    sealed class Outcome {
        data class Ready(val preview: HistoricalImportPreview) : Outcome()
        data class Failed(val error: HistoricalImportError) : Outcome()
    }

    operator fun invoke(fileName: String, rawContent: String): Outcome {
        val parseResult = historicalDataParser.parse(rawContent, fileName)
        val parsed = when (parseResult) {
            is HistoricalImportParseResult.Success -> parseResult.parsed
            is HistoricalImportParseResult.Failure -> return Outcome.Failed(parseResult.error)
        }

        val cycleCount = predictCyclesUseCase.reconstructPeriodSpans(parsed.periodLogs).size
        val allDates = (parsed.dailyEntries.map { it.date } + parsed.periodLogs.map { it.date })
            .distinct()
        if (allDates.isEmpty()) {
            return Outcome.Failed(HistoricalImportError.EmptyFile)
        }
        val minDate = allDates.min()
        val maxDate = allDates.max()
        val existingEntryDates = dailyEntryRepository
            .getEntriesByDateRange(minDate, maxDate)
            .map { it.date }
            .toSet()
        val existingPeriodDates = periodRepository
            .getLogsByDateRange(minDate, maxDate)
            .map { it.date }
            .toSet()
        val entryDates = parsed.dailyEntries.map { it.date }.toSet()
        val periodDates = parsed.periodLogs.map { it.date }.toSet()
        val conflictingDateCount =
            ((entryDates intersect existingEntryDates) + (periodDates intersect existingPeriodDates)).size

        return Outcome.Ready(
            HistoricalImportPreview(
                fileName = fileName,
                parsed = parsed,
                summary = HistoricalImportSummary(
                    cycleCount = cycleCount,
                    noteCount = parsed.dailyEntries.size,
                    startYear = allDates.minOf { it.year },
                    endYear = allDates.maxOf { it.year },
                    conflictingDateCount = conflictingDateCount
                )
            )
        )
    }
}
