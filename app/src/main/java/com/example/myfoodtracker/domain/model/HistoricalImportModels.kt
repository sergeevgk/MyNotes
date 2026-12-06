package com.example.myfoodtracker.domain.model

/**
 * Pure domain models for the historical CSV/JSON import (story 5.1).
 *
 * Zero Android, Room or `org.json` imports (AD-1): this file is the contract
 * between the data-layer parser and the domain use cases / ViewModel.
 */

/** How imported dates that already exist on the device are handled. */
enum class ImportConflictStrategy {
    MERGE_NON_EMPTY,
    OVERWRITE_EXISTING
}

/** The validated, expanded result of a successful parse. */
data class ParsedHistoricalImport(
    val dailyEntries: List<DailyEntry>,
    val periodLogs: List<PeriodLog>
)

/** Tabular counts shown in the Historical Import Summary Dialog. */
data class HistoricalImportSummary(
    val cycleCount: Int,
    val noteCount: Int,
    val startYear: Int,
    val endYear: Int,
    val conflictingDateCount: Int
)

/** Everything the confirm dialog needs: file name, parsed rows and counts. */
data class HistoricalImportPreview(
    val fileName: String,
    val parsed: ParsedHistoricalImport,
    val summary: HistoricalImportSummary
)

/** Counts reported after a successful atomic commit. */
data class HistoricalImportResult(
    val importedCycles: Int,
    val importedNotes: Int
)

/**
 * Every reason an import can abort before a single row is written.
 * `lineNumber` is the exact 1-based line in the source file when applicable.
 */
sealed class HistoricalImportError {
    object EmptyFile : HistoricalImportError()
    object IoError : HistoricalImportError()
    data class InvalidHeader(val lineNumber: Int) : HistoricalImportError()
    data class InvalidDateFormat(val lineNumber: Int) : HistoricalImportError()
    data class InvalidRecordType(val lineNumber: Int, val rawValue: String) : HistoricalImportError()
    data class InvalidFlowIntensity(val lineNumber: Int, val rawValue: String) : HistoricalImportError()
    data class MalformedFile(val lineNumber: Int) : HistoricalImportError()
}

sealed class HistoricalImportParseResult {
    data class Success(val parsed: ParsedHistoricalImport) : HistoricalImportParseResult()
    data class Failure(val error: HistoricalImportError) : HistoricalImportParseResult()
}
