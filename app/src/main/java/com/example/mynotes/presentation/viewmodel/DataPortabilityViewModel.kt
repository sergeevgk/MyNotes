package com.example.mynotes.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mynotes.domain.model.BackupErrorReason
import com.example.mynotes.domain.model.BackupValidation
import com.example.mynotes.domain.model.ExportFormat
import com.example.mynotes.domain.model.ExportPayload
import com.example.mynotes.domain.model.HistoricalImportError
import com.example.mynotes.domain.model.ImportConflictStrategy
import com.example.mynotes.domain.repository.DatabaseBackupPort
import com.example.mynotes.domain.repository.HistoricalImportPort
import com.example.mynotes.domain.repository.LogExportPort
import com.example.mynotes.domain.repository.OutputFile
import com.example.mynotes.domain.repository.PickedFile
import com.example.mynotes.domain.repository.SessionRepository
import com.example.mynotes.domain.usecase.BackupDatabaseUseCase
import com.example.mynotes.domain.usecase.CommitHistoricalImportUseCase
import com.example.mynotes.domain.usecase.ExportLogsUseCase
import com.example.mynotes.domain.usecase.PreviewHistoricalImportUseCase
import com.example.mynotes.presentation.ui.settings.model.BackupState
import com.example.mynotes.presentation.ui.settings.model.DateRange
import com.example.mynotes.presentation.ui.settings.model.ExportState
import com.example.mynotes.presentation.ui.settings.model.HistoricalImportState
import com.example.mynotes.presentation.ui.settings.model.RestoreState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Owns the four data-portability state machines — log export, database
 * backup, restore and historical import — plus the export format and date
 * range (REQ-02).
 *
 * The ViewModel holds no `Context` and no `Uri` (project rule): the Fragment
 * wraps each picked SAF `Uri` in an [OutputFile] / [PickedFile] fun-interface
 * at the launcher-callback boundary and every file operation crosses the
 * `domain/repository` ports on [ioDispatcher]. Temp and staged artifacts are
 * cleaned up here on cancel, failure and completion, so no half-written file
 * survives a flow.
 */
class DataPortabilityViewModel(
    private val exportLogsUseCase: ExportLogsUseCase,
    private val sessionRepository: SessionRepository,
    private val backupDatabaseUseCase: BackupDatabaseUseCase,
    private val backupPort: DatabaseBackupPort,
    private val importPort: HistoricalImportPort,
    private val exportPort: LogExportPort,
    private val previewHistoricalImportUseCase: PreviewHistoricalImportUseCase,
    private val commitHistoricalImportUseCase: CommitHistoricalImportUseCase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _exportState = MutableLiveData<ExportState>(ExportState.Idle)
    val exportState: LiveData<ExportState> = _exportState

    private val _backupState = MutableLiveData<BackupState>(BackupState.Idle)
    val backupState: LiveData<BackupState> = _backupState

    private val _restoreState = MutableLiveData<RestoreState>(RestoreState.Idle)
    val restoreState: LiveData<RestoreState> = _restoreState

    private val _format = MutableLiveData(ExportFormat.CSV)
    val format: LiveData<ExportFormat> = _format

    private val _dateRange = MutableLiveData(defaultDateRange())
    val dateRange: LiveData<DateRange> = _dateRange

    private val _importState = MutableLiveData<HistoricalImportState>(HistoricalImportState.Idle)
    val importState: LiveData<HistoricalImportState> = _importState

    private var parseImportJob: Job? = null

    // --- Export ----------------------------------------------------------------------

    fun setFormat(format: ExportFormat) {
        _format.value = format
    }

    fun setDateRange(from: LocalDate, to: LocalDate) {
        _dateRange.value = DateRange(from, to)
    }

    /**
     * Runs the export for the currently selected format and range.
     *
     * The range always comes from the caller — the ViewModel never calls
     * [LocalDate.now] for the export range itself.
     */
    fun export() {
        val range = _dateRange.value ?: defaultDateRange()
        val activeProfile = sessionRepository.getActiveProfile()
        if (activeProfile == null) {
            _exportState.value = ExportState.Error(ERROR_NO_ACTIVE_PROFILE)
            return
        }
        val selectedFormat = _format.value ?: ExportFormat.CSV
        val payload = try {
            exportLogsUseCase(selectedFormat, range.from, range.to)
        } catch (e: Exception) {
            logException(e, "Export failed [profileId=${activeProfile.id}, format=$selectedFormat, " +
                "from=${range.from}, to=${range.to}]")
            _exportState.value = ExportState.Error(ERROR_EXPORT_FAILED)
            return
        }
        _exportState.value = if (payload.rowCount == 0) {
            ExportState.Empty
        } else {
            ExportState.Ready(payload)
        }
    }

    /**
     * Writes a ready payload into the user-picked destination document on
     * [ioDispatcher] and emits [ExportState.Saved]; a failure lands in
     * [ExportState.Error] with nothing written to the state machine's history.
     */
    fun saveExportTo(destination: OutputFile, payload: ExportPayload) {
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) {
                    exportPort.writeToUri(destination, payload.content)
                }
                _exportState.value = ExportState.Saved(payload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logException(
                    e,
                    "Failed to write export to destination " +
                        "[fileName=${payload.fileName}, format=${payload.format}]"
                )
                _exportState.value = ExportState.Error(ERROR_EXPORT_SAVE_FAILED)
            }
        }
    }

    /**
     * Writes a ready payload into the share cache on [ioDispatcher] and emits
     * [ExportState.ShareReady]; the Fragment then builds the `ACTION_SEND`
     * chooser from [ExportState.ShareReady.file].
     */
    fun prepareExportShare(payload: ExportPayload) {
        viewModelScope.launch {
            try {
                val file = withContext(ioDispatcher) {
                    exportPort.writeToCache(payload.fileName, payload.content)
                }
                _exportState.value = ExportState.ShareReady(payload, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logException(
                    e,
                    "Failed to write the export share cache " +
                        "[fileName=${payload.fileName}, format=${payload.format}]"
                )
                _exportState.value = ExportState.Error(ERROR_EXPORT_FAILED)
            }
        }
    }

    /** Resets the export state so a rotation does not re-trigger the Intent. */
    fun clearExportState() {
        _exportState.value = ExportState.Idle
    }

    // --- Backup ----------------------------------------------------------------------

    /** `mynotes_backup_<yyyy-MM-dd>.db`, device-local date by default. */
    fun backupFileName(date: LocalDate = LocalDate.now()): String =
        backupDatabaseUseCase.backupFileName(date)

    /**
     * Materialises the backup in the cache on [ioDispatcher] and emits
     * [BackupState.Ready]; the Fragment then opens the create-document picker.
     * A stale terminal restore state is cleaned first, mirroring the old
     * fragment-side pre-clean before the picker was launched.
     */
    fun prepareBackup() {
        if (_restoreState.value is RestoreState.Invalid ||
            _restoreState.value is RestoreState.Error
        ) {
            cancelRestore()
        }
        _backupState.value = BackupState.Preparing
        viewModelScope.launch {
            val fileName = backupFileName()
            try {
                withContext(ioDispatcher) {
                    backupPort.createBackupFile(fileName)
                }
                _backupState.value = BackupState.Ready(fileName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logException(e, "Failed to prepare the database backup [fileName=$fileName]")
                deleteCachedBackupQuietly(fileName)
                _backupState.value = BackupState.Error(BackupErrorReason.IO_ERROR)
            }
        }
    }

    /**
     * Streams the prepared backup into the user-picked destination document and
     * deletes the cache artifact. Only a fully written destination advances the
     * machine to [BackupState.Saved]; a write failure deletes the cached backup
     * and lands in [BackupState.Error].
     */
    fun onBackupDestinationChosen(destination: OutputFile) {
        val current = _backupState.value
        if (current !is BackupState.Ready) return
        val fileName = current.fileName
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) {
                    backupPort.writeBackupTo(destination, fileName)
                    backupPort.deleteCachedBackup(fileName)
                }
                _backupState.value = BackupState.Saved(fileName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logException(e, "Failed to write the database backup [fileName=$fileName]")
                deleteCachedBackupQuietly(fileName)
                _backupState.value = BackupState.Error(BackupErrorReason.IO_ERROR)
            }
        }
    }

    /**
     * The user dismissed the destination picker (or the picker failed to
     * launch): the cached backup is deleted and the machine returns to Idle —
     * a temp file is never left behind.
     */
    fun cancelBackup() {
        val current = _backupState.value
        if (current is BackupState.Ready) {
            deleteCachedBackupQuietly(current.fileName)
        }
        _backupState.value = BackupState.Idle
    }

    /** Backup failure reported from the View layer (e.g. picker launch failed). */
    fun onBackupFailed(reason: BackupErrorReason) {
        val current = _backupState.value
        if (current is BackupState.Ready) {
            deleteCachedBackupQuietly(current.fileName)
        }
        _backupState.value = BackupState.Error(reason)
    }

    // --- Restore ---------------------------------------------------------------------

    /**
     * Copies the picked document into the cache and validates it on
     * [ioDispatcher] before anything is touched. A valid candidate advances to
     * [RestoreState.ConfirmRequired]; an invalid one to [RestoreState.Invalid]
     * (the adapter deletes the candidate); an I/O failure to [RestoreState.Error].
     */
    fun onRestorePicked(source: PickedFile, candidateName: String) {
        _restoreState.value = RestoreState.Validating
        viewModelScope.launch {
            try {
                val validation = withContext(ioDispatcher) {
                    backupPort.validateCandidate(source)
                }
                when (validation) {
                    is BackupValidation.Valid ->
                        _restoreState.value = RestoreState.ConfirmRequired(candidateName)

                    is BackupValidation.Invalid ->
                        _restoreState.value = RestoreState.Invalid(validation.reason)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logException(e, "Failed to read the selected backup")
                withContext(ioDispatcher) { backupPort.deleteCachedCandidate() }
                _restoreState.value = RestoreState.Error(BackupErrorReason.IO_ERROR)
            }
        }
    }

    /** Restore failure reported from the View layer (e.g. picker launch failed). */
    fun onRestoreFailed(reason: BackupErrorReason) {
        _restoreState.value = RestoreState.Error(reason)
    }

    /**
     * The commit point: the validated candidate is durably written to
     * `filesDir/pending_restore/` before [RestoreState.Staged] is emitted —
     * the staged state must never precede a durable stage. A failure discards
     * the staged restore and lands in [RestoreState.Error].
     */
    fun confirmRestore() {
        if (_restoreState.value !is RestoreState.ConfirmRequired) return
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) {
                    try {
                        backupPort.stageRestore(backupPort.cachedCandidateFile())
                        backupPort.deleteCachedCandidate()
                    } catch (e: Exception) {
                        backupPort.discardStagedRestore()
                        throw e
                    }
                }
                _restoreState.value = RestoreState.Staged
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logException(e, "Failed to stage the database restore")
                _restoreState.value = RestoreState.Error(BackupErrorReason.IO_ERROR)
            }
        }
    }

    /**
     * The user cancelled either dialog (or aborted after a candidate was
     * ready): the staged restore and cached candidate are deleted and the
     * machine returns to Idle.
     */
    fun cancelRestore() {
        _restoreState.value = RestoreState.Idle
        viewModelScope.launch {
            withContext(ioDispatcher) {
                backupPort.discardStagedRestore()
                backupPort.deleteCachedCandidate()
            }
        }
    }

    // --- Historical Data Import (story 5.1) --------------------------------------------

    /**
     * Reads the picked file and parses/validates it on [ioDispatcher] (AD-2),
     * emitting the confirm-dialog preview or the first error. A cancellation
     * (a new pick or an explicit cancel) cleans the in-flight job so the
     * machine never gets stuck in `Parsing`.
     */
    fun onImportFilePicked(source: PickedFile, displayName: String) {
        parseImportJob?.cancel()
        _importState.value = HistoricalImportState.Parsing
        parseImportJob = viewModelScope.launch {
            try {
                val rawContent = withContext(ioDispatcher) {
                    importPort.readUtf8(source)
                }
                val outcome = withContext(ioDispatcher) {
                    previewHistoricalImportUseCase(displayName, rawContent)
                }
                if (_importState.value !== HistoricalImportState.Parsing) return@launch
                when (outcome) {
                    is PreviewHistoricalImportUseCase.Outcome.Ready ->
                        _importState.value = HistoricalImportState.ConfirmRequired(outcome.preview)

                    is PreviewHistoricalImportUseCase.Outcome.Failed ->
                        _importState.value = HistoricalImportState.Error(outcome.error)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logException(e, "Failed to read or parse the selected import file")
                if (_importState.value === HistoricalImportState.Parsing) {
                    _importState.value =
                        HistoricalImportState.Error(HistoricalImportError.IoError)
                }
            }
        }
    }

    /** Updates the chosen conflict strategy; retained across rotation. */
    fun selectImportConflictStrategy(strategy: ImportConflictStrategy) {
        val current = _importState.value
        if (current is HistoricalImportState.ConfirmRequired) {
            _importState.value = current.copy(selectedStrategy = strategy)
        }
    }

    /**
     * Commit point: one atomic Room `@Transaction` for every
     * `daily_entries` / `period_logs` change. The Cycle & Rhythm card refresh
     * stays with `SettingsViewModel` — the Fragment re-reads it when
     * [HistoricalImportState.Completed] is observed.
     */
    fun confirmHistoricalImport() {
        val current = _importState.value
        if (current !is HistoricalImportState.ConfirmRequired) return
        _importState.value = HistoricalImportState.Committing
        viewModelScope.launch {
            try {
                val result = withContext(ioDispatcher) {
                    commitHistoricalImportUseCase(
                        parsed = current.preview.parsed,
                        strategy = current.selectedStrategy
                    )
                }
                _importState.value = HistoricalImportState.Completed(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _importState.value =
                    HistoricalImportState.Error(HistoricalImportError.IoError)
            }
        }
    }

    /** The user cancelled the confirm dialog or aborted an in-flight parse. */
    fun cancelHistoricalImport() {
        if (_importState.value is HistoricalImportState.Committing) return
        parseImportJob?.cancel()
        parseImportJob = null
        _importState.value = HistoricalImportState.Idle
    }

    /** Clears a terminal state (Completed/Error) back to Idle. */
    fun clearImportState() {
        parseImportJob?.cancel()
        parseImportJob = null
        _importState.value = HistoricalImportState.Idle
    }

    // --- Helpers -----------------------------------------------------------------------

    private fun deleteCachedBackupQuietly(fileName: String) {
        viewModelScope.launch {
            withContext(ioDispatcher) {
                backupPort.deleteCachedBackup(fileName)
            }
        }
    }

    private fun logException(exception: Exception, detail: String) {
        val message = "$detail: ${exception::class.java.name}: ${exception.message}"
        try {
            Log.e(LOG_TAG, message, exception)
        } catch (_: RuntimeException) {
            // Host JVM unit tests do not mock android.util.Log; fall back to stderr.
            System.err.println("$LOG_TAG: $message")
            exception.printStackTrace(System.err)
        }
    }

    companion object {
        private const val LOG_TAG = "DataPortabilityViewModel"
        const val ERROR_NO_ACTIVE_PROFILE = "No active profile"
        const val ERROR_EXPORT_FAILED = "Export failed"

        /** Distinct from [ERROR_EXPORT_FAILED] so the View can show the save-specific message. */
        const val ERROR_EXPORT_SAVE_FAILED = "Export save failed"

        /** First day of the current month → today, both inclusive. */
        fun defaultDateRange(today: LocalDate = LocalDate.now()): DateRange =
            DateRange(
                from = today.withDayOfMonth(1),
                to = today
            )
    }
}
