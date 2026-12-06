package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.HistoricalImportResult
import com.example.myfoodtracker.domain.model.ImportConflictStrategy
import com.example.myfoodtracker.domain.model.ParsedHistoricalImport
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import java.time.LocalDate
import java.util.Locale

/**
 * Commits a fully validated historical import in a single atomic Room
 * transaction (story 5.1, AC #6, AD-12). The conflict strategy decides how
 * imported dates that already exist on the device are resolved.
 */
class CommitHistoricalImportUseCase(
    private val dailyEntryRepository: DailyEntryRepository,
    private val predictCyclesUseCase: PredictCyclesUseCase
) {

    operator fun invoke(
        parsed: ParsedHistoricalImport,
        strategy: ImportConflictStrategy,
        nowMillis: Long = System.currentTimeMillis()
    ): HistoricalImportResult {
        if (parsed.dailyEntries.isEmpty() && parsed.periodLogs.isEmpty()) {
            return HistoricalImportResult(importedCycles = 0, importedNotes = 0)
        }

        val entriesToUpsert = when (strategy) {
            ImportConflictStrategy.OVERWRITE_EXISTING ->
                parsed.dailyEntries.map { it.copy(updatedAt = nowMillis) }

            ImportConflictStrategy.MERGE_NON_EMPTY -> {
                val minDate = parsed.dailyEntries.minOfOrNull { it.date } ?: LocalDate.MIN
                val maxDate = parsed.dailyEntries.maxOfOrNull { it.date } ?: LocalDate.MIN
                val existingByDate = if (parsed.dailyEntries.isEmpty()) {
                    emptyMap()
                } else {
                    dailyEntryRepository.getEntriesByDateRange(minDate, maxDate)
                        .associateBy { it.date }
                }
                parsed.dailyEntries.map { imported ->
                    val existing = existingByDate[imported.date]
                    if (existing == null) {
                        imported.copy(updatedAt = nowMillis)
                    } else {
                        DailyEntry(
                            date = existing.date,
                            mood = existing.mood?.takeIf { it.isNotBlank() } ?: imported.mood,
                            energyLevel = existing.energyLevel?.takeIf { it.isNotBlank() }
                                ?: imported.energyLevel,
                            sleepQuality = existing.sleepQuality?.takeIf { it.isNotBlank() }
                                ?: imported.sleepQuality,
                            symptoms = (existing.symptoms + imported.symptoms)
                                .distinctBy { it.lowercase(Locale.ROOT) },
                            freeformNote = mergeNotes(existing.freeformNote, imported.freeformNote),
                            updatedAt = nowMillis
                        )
                    }
                }
            }
        }

        dailyEntryRepository.applyHistoricalImport(
            entriesToUpsert = entriesToUpsert,
            periodLogsToWrite = parsed.periodLogs,
            overwriteExistingPeriodLogs = strategy == ImportConflictStrategy.OVERWRITE_EXISTING
        )

        return HistoricalImportResult(
            importedCycles = predictCyclesUseCase.reconstructPeriodSpans(parsed.periodLogs).size,
            importedNotes = parsed.dailyEntries.size
        )
    }

    /**
     * Appends a differing non-empty import note below the existing one;
     * identical, blank, or already-present note lines are never duplicated.
     */
    private fun mergeNotes(existing: String?, imported: String?): String? {
        val cleanExisting = existing?.takeIf { it.isNotBlank() }
        val cleanImported = imported?.takeIf { it.isNotBlank() }
        return when {
            cleanExisting == null -> cleanImported
            cleanImported == null -> cleanExisting
            cleanExisting == cleanImported -> cleanExisting
            cleanExisting.lines().any { it.trim() == cleanImported.trim() } -> cleanExisting
            else -> "$cleanExisting\n$cleanImported"
        }
    }
}
