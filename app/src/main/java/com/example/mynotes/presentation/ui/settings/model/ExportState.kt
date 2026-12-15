package com.example.mynotes.presentation.ui.settings.model

import com.example.mynotes.domain.model.ExportPayload
import java.io.File

/**
 * The outcome of an export run, driven by `DataPortabilityViewModel`.
 *
 * [Ready] is produced by the domain layer; [Saved] and [ShareReady] follow
 * once the ViewModel has written the file (to the user-picked destination or
 * the share cache) on `Dispatchers.IO`. All of them are cleared right after
 * being observed (Idle-guard contract), so a rotation never re-triggers an
 * Intent. Plain `object` is used instead of `data object` for safety.
 */
sealed class ExportState {
    object Idle : ExportState()

    data class Ready(val payload: ExportPayload) : ExportState()

    object Empty : ExportState()

    /** The payload was written to the user-picked destination document. */
    data class Saved(val payload: ExportPayload) : ExportState()

    /** The payload was written to the share cache; [file] backs the Sharesheet. */
    data class ShareReady(val payload: ExportPayload, val file: File) : ExportState()

    data class Error(val message: String) : ExportState()
}
