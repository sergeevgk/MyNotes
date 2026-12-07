package com.example.myfoodtracker.presentation.ui.settings.model

import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.HistoricalImportPreview
import com.example.myfoodtracker.domain.model.HistoricalImportResult
import com.example.myfoodtracker.domain.model.ImportConflictStrategy

/**
 * State machine behind the Historical Data Import card (story 5.1).
 * Pure JVM — zero Android imports — so the retained state survives rotation.
 */
sealed class HistoricalImportState {
    object Idle : HistoricalImportState()
    object Parsing : HistoricalImportState()

    /**
     * Retained until the user confirms or cancels, so the summary dialog
     * re-shows after a rotation with the chosen conflict strategy intact.
     */
    data class ConfirmRequired(
        val preview: HistoricalImportPreview,
        val selectedStrategy: ImportConflictStrategy = ImportConflictStrategy.MERGE_NON_EMPTY
    ) : HistoricalImportState()

    object Committing : HistoricalImportState()
    data class Completed(val result: HistoricalImportResult) : HistoricalImportState()
    data class Error(val error: HistoricalImportError) : HistoricalImportState()
}
