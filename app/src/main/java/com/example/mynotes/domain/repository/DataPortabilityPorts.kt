package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.BackupValidation
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * Narrow pure-Kotlin ports for the data-portability flows (database
 * backup/restore, historical CSV/JSON import reading and log export writing).
 *
 * They exist so the portability state machines can live in a ViewModel and be
 * unit-tested on the JVM, while their adapters stay in `data/` (AD-1, INV-2).
 * SAF destinations are `android.net.Uri`, which may never enter `domain/`, so
 * the presentation layer — the only layer allowed to touch SAF — wraps each
 * picked `Uri` in a one-method fun-interface at the launcher-callback boundary
 * and the data adapter opens the stream when it needs it.
 */

/**
 * A user-chosen write destination (SAF create-document `Uri` wrapped by the
 * Fragment). [open] is called by the adapter, exactly where the old
 * `contentResolver.openOutputStream(uri, "wt")` call used to be — mode `"wt"`
 * truncates an existing document, so re-picking the same destination
 * overwrites it.
 */
fun interface OutputFile {
    fun open(): OutputStream

    /**
     * Best-effort deletion of the destination document, called by the adapter
     * after a failed write so a half-written backup is not left in the user's
     * chosen location (legacy AC #10). Default no-op; implementations must be
     * failure-tolerant — a delete failure must never mask the write error.
     */
    fun delete() {}
}

/**
 * A user-picked read source (SAF open-document `Uri` wrapped by the Fragment).
 * [open] is called by the adapter, exactly where the old
 * `contentResolver.openInputStream(uri)` call used to be.
 */
fun interface PickedFile {
    fun open(): InputStream
}

/**
 * Database backup/restore file operations, implemented by
 * `data/backup/DatabaseBackupManager`.
 *
 * Every method throws on failure; the ViewModel catches and maps the exception
 * to `BackupErrorReason.IO_ERROR` and cleans up the cached artifacts.
 */
interface DatabaseBackupPort {

    /**
     * Materialises the backup in `cacheDir/backups/<fileName>` and returns it.
     * The path is deterministic, so a `BackupState.Ready(fileName)` — not a
     * `File` in a Fragment field — recovers the artifact after a rotation.
     */
    fun createBackupFile(fileName: String): File

    /** Streams the cached backup into the user-picked destination document. */
    fun writeBackupTo(destination: OutputFile, fileName: String)

    /** Deletes the cached backup artifact (save done or flow cancelled). */
    fun deleteCachedBackup(fileName: String)

    /**
     * Copies the picked document into the app cache and validates it. A
     * candidate that fails validation is deleted immediately — only a
     * [BackupValidation.Valid] candidate stays on disk for [stageRestore].
     */
    fun validateCandidate(source: PickedFile): BackupValidation

    /** The validated candidate currently sitting in the cache. */
    fun cachedCandidateFile(): File

    /** Deletes the cached restore candidate, if any. */
    fun deleteCachedCandidate()

    /**
     * Durably stages the validated candidate in `filesDir/pending_restore/`
     * (the `pending_restore/` contract shared with `PendingRestoreApplier`).
     */
    fun stageRestore(candidate: File): File

    /** Aborts a staged restore; called when the user cancels a dialog. */
    fun discardStagedRestore()
}

/**
 * Reads a user-picked import document as UTF-8 text (story 5.1), implemented
 * by `data/export/HistoricalImportFileReader` with its 10 MB size guard.
 */
interface HistoricalImportPort {
    /** Throws on any I/O failure — the caller maps it to `HistoricalImportError.IoError`. */
    fun readUtf8(source: PickedFile): String
}

/**
 * Writes an export file to disk, implemented by
 * `data/export/LogExportFileWriter`. Building the `content://` share `Uri`
 * stays off the port (`Uri` is an Android type): the Fragment calls
 * `FileProvider.getUriForFile` with [FILE_PROVIDER_AUTHORITY].
 */
interface LogExportPort {

    /**
     * Writes [content] as UTF-8 into `cacheDir/exports/` and returns the file
     * for the Sharesheet. The directory is created when it does not exist yet.
     */
    fun writeToCache(fileName: String, content: String): File

    /**
     * Writes [content] as UTF-8 into a user-picked destination document.
     * Throws on failure — the caller reports it.
     */
    fun writeToUri(destination: OutputFile, content: String)

    companion object {
        /** FileProvider authority used to expose cached export files for sharing. */
        const val FILE_PROVIDER_AUTHORITY = "com.example.mynotes.fileprovider"
    }
}
