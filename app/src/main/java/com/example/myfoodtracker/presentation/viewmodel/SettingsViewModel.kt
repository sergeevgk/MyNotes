package com.example.myfoodtracker.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfoodtracker.domain.model.BackupErrorReason
import com.example.myfoodtracker.domain.model.CycleDefaults
import com.example.myfoodtracker.domain.model.ExportFormat
import com.example.myfoodtracker.domain.model.ExportPayload
import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.HistoricalImportResult
import com.example.myfoodtracker.domain.model.ImportConflictStrategy
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.repository.PasscodeLockStore
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.example.myfoodtracker.domain.security.PasscodeLockoutException
import com.example.myfoodtracker.domain.usecase.BackupDatabaseUseCase
import com.example.myfoodtracker.domain.usecase.CommitHistoricalImportUseCase
import com.example.myfoodtracker.domain.usecase.DisablePasscodeLockUseCase
import com.example.myfoodtracker.domain.usecase.EnablePasscodeLockUseCase
import com.example.myfoodtracker.domain.usecase.ExportLogsUseCase
import com.example.myfoodtracker.domain.usecase.LogoutUseCase
import com.example.myfoodtracker.domain.usecase.PredictCyclesUseCase
import com.example.myfoodtracker.domain.usecase.PreviewHistoricalImportUseCase
import com.example.myfoodtracker.presentation.ui.settings.model.AnomalyCycleItem
import com.example.myfoodtracker.presentation.ui.settings.model.BackupState
import com.example.myfoodtracker.presentation.ui.settings.model.CycleBaselineError
import com.example.myfoodtracker.presentation.ui.settings.model.CycleSettingsUiState
import com.example.myfoodtracker.presentation.ui.settings.model.DateRange
import com.example.myfoodtracker.presentation.ui.settings.model.ExportState
import com.example.myfoodtracker.presentation.ui.settings.model.HistoricalImportState
import com.example.myfoodtracker.presentation.ui.settings.model.PasscodeToggleState
import com.example.myfoodtracker.presentation.ui.settings.model.RestoreState
import com.example.myfoodtracker.presentation.ui.settings.model.SettingsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Backs the Settings & Data Management screen.
 *
 * The ViewModel holds no `Context`, no `File` and no `Uri` (project rule): it
 * returns the export payload and drives the backup/restore state machine, while
 * the Fragment performs the file IO and the Intents. The selected date range and
 * the pending restore dialogs live here, so they survive a rotation.
 */
class SettingsViewModel(
    private val exportLogsUseCase: ExportLogsUseCase,
    private val sessionRepository: SessionRepository,
    private val backupDatabaseUseCase: BackupDatabaseUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val passcodeLockStore: PasscodeLockStore,
    private val enablePasscodeLockUseCase: EnablePasscodeLockUseCase,
    private val disablePasscodeLockUseCase: DisablePasscodeLockUseCase,
    private val cyclePreferencesStore: CyclePreferencesStore,
    private val predictCyclesUseCase: PredictCyclesUseCase,
    private val previewHistoricalImportUseCase: PreviewHistoricalImportUseCase,
    private val commitHistoricalImportUseCase: CommitHistoricalImportUseCase,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableLiveData<SettingsUiState>()
    val uiState: LiveData<SettingsUiState> = _uiState

    private val _passcodeToggleState = MutableLiveData<PasscodeToggleState>(PasscodeToggleState.Idle)
    val passcodeToggleState: LiveData<PasscodeToggleState> = _passcodeToggleState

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

    private val _cycleSettingsState = MutableLiveData<CycleSettingsUiState>()
    val cycleSettingsState: LiveData<CycleSettingsUiState> = _cycleSettingsState

    private val _importState = MutableLiveData<HistoricalImportState>(HistoricalImportState.Idle)
    val importState: LiveData<HistoricalImportState> = _importState

    init {
        refreshProfile()
        refreshCycleSettings()
    }

    /** Re-reads the active profile and lock state into the header state. */
    fun refreshProfile() {
        val profile = sessionRepository.getActiveProfile()
        _uiState.value = SettingsUiState(
            username = profile?.username.orEmpty(),
            profileId = profile?.id.orEmpty(),
            isPasscodeLockEnabled = passcodeLockStore.isPasscodeLockEnabled()
        )
    }

    // --- Cycle & Rhythm (story 4.2) ---------------------------------------------------

    /**
     * Re-reads the persisted baseline values and re-runs the prediction engine
     * into [cycleSettingsState]. `PredictCyclesUseCase` is the single source of
     * truth (AD-11): no cycle length or anomaly threshold is recomputed here.
     *
     * An in-progress invalid input (a field with an error marker) keeps its raw
     * text and error so a rotation or a re-read does not wipe what the user is
     * typing; the other field snaps back to the persisted value.
     */
    fun refreshCycleSettings() {
        val current = _cycleSettingsState.value
        refreshCycleSettingsInternal(
            cycleLengthError = current?.cycleLengthError,
            periodDurationError = current?.periodDurationError
        )
    }

    /**
     * Validates the typed baseline cycle length against
     * [CycleDefaults.MIN_CYCLE_LENGTH_DAYS]..[CycleDefaults.MAX_CYCLE_LENGTH_DAYS].
     * Out-of-range, blank or non-numeric input shows an inline error marker and
     * never touches [CyclePreferencesStore] — no silent clamping.
     */
    fun onBaselineCycleLengthChanged(rawInput: String) {
        val trimmed = rawInput.trim()
        val parsed = trimmed.toIntOrNull()
        val isValid = parsed != null &&
            parsed in CycleDefaults.MIN_CYCLE_LENGTH_DAYS..CycleDefaults.MAX_CYCLE_LENGTH_DAYS
        if (!isValid) {
            _cycleSettingsState.value = currentCycleSettingsState().copy(
                cycleLengthInput = rawInput,
                cycleLengthError = CycleBaselineError.OUT_OF_RANGE
            )
            return
        }
        if (parsed != cyclePreferencesStore.getBaselineCycleLength()) {
            cyclePreferencesStore.setBaselineCycleLength(parsed)
        }
        refreshCycleSettingsInternal(
            cycleLengthError = null,
            periodDurationError = currentCycleSettingsState().periodDurationError,
            cycleLengthInputOverride = rawInput
        )
    }

    /**
     * Validates the typed baseline period duration against
     * [CycleDefaults.MIN_PERIOD_DURATION_DAYS]..[CycleDefaults.MAX_PERIOD_DURATION_DAYS].
     * Out-of-range, blank or non-numeric input shows an inline error marker and
     * never touches [CyclePreferencesStore] — no silent clamping.
     */
    fun onBaselinePeriodDurationChanged(rawInput: String) {
        val trimmed = rawInput.trim()
        val parsed = trimmed.toIntOrNull()
        val isValid = parsed != null &&
            parsed in CycleDefaults.MIN_PERIOD_DURATION_DAYS..CycleDefaults.MAX_PERIOD_DURATION_DAYS
        if (!isValid) {
            _cycleSettingsState.value = currentCycleSettingsState().copy(
                periodDurationInput = rawInput,
                periodDurationError = CycleBaselineError.OUT_OF_RANGE
            )
            return
        }
        if (parsed != cyclePreferencesStore.getBaselinePeriodDuration()) {
            cyclePreferencesStore.setBaselinePeriodDuration(parsed)
        }
        refreshCycleSettingsInternal(
            cycleLengthError = currentCycleSettingsState().cycleLengthError,
            periodDurationError = null,
            periodDurationInputOverride = rawInput
        )
    }

    /**
     * Persists the anomaly inclusion override and immediately re-runs the
     * prediction so the status microcopy, anomaly list and predicted lengths
     * update reactively. `CalendarFragment.onViewCreated()` invalidates the
     * calendar month cache on tab return.
     */
    fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean) {
        cyclePreferencesStore.setAnomalyIncluded(cycleStartDate, included)
        refreshCycleSettings()
    }

    private fun currentCycleSettingsState(): CycleSettingsUiState {
        _cycleSettingsState.value?.let { return it }
        return CycleSettingsUiState(
            baselineCycleLengthDays = cyclePreferencesStore.getBaselineCycleLength(),
            baselinePeriodDurationDays = cyclePreferencesStore.getBaselinePeriodDuration(),
            cycleLengthInput = cyclePreferencesStore.getBaselineCycleLength().toString(),
            periodDurationInput = cyclePreferencesStore.getBaselinePeriodDuration().toString()
        )
    }

    private fun refreshCycleSettingsInternal(
        cycleLengthError: CycleBaselineError?,
        periodDurationError: CycleBaselineError?,
        cycleLengthInputOverride: String? = null,
        periodDurationInputOverride: String? = null
    ) {
        val persistedCycleLength = cyclePreferencesStore.getBaselineCycleLength()
        val persistedPeriodDuration = cyclePreferencesStore.getBaselinePeriodDuration()
        val prediction = predictCyclesUseCase()

        _cycleSettingsState.value = CycleSettingsUiState(
            baselineCycleLengthDays = persistedCycleLength,
            baselinePeriodDurationDays = persistedPeriodDuration,
            cycleLengthInput = when {
                cycleLengthError != null -> currentCycleSettingsState().cycleLengthInput
                cycleLengthInputOverride != null -> cycleLengthInputOverride
                else -> persistedCycleLength.toString()
            },
            periodDurationInput = when {
                periodDurationError != null -> currentCycleSettingsState().periodDurationInput
                periodDurationInputOverride != null -> periodDurationInputOverride
                else -> persistedPeriodDuration.toString()
            },
            cycleLengthError = cycleLengthError,
            periodDurationError = periodDurationError,
            usedAdaptiveAverage = prediction.usedAdaptiveAverage,
            validCyclesUsed = prediction.validCyclesUsed,
            predictedCycleLengthDays = prediction.predictedCycleLengthDays,
            predictedBleedingDurationDays = prediction.predictedBleedingDurationDays,
            anomalyCycles = prediction.completedCycles
                .filter { it.isAnomaly }
                .sortedByDescending { it.startDate }
                .map { cycle ->
                    AnomalyCycleItem(
                        startDate = cycle.startDate,
                        endDate = cycle.endDate,
                        cycleLengthDays = cycle.cycleLengthDays,
                        isIncludedInPrediction = cycle.isIncludedInPrediction
                    )
                }
        )
    }

    // --- Historical Data Import (story 5.1) --------------------------------------------

    /**
     * Drives the historical import state machine. The Fragment reads the picked
     * file (it owns the `Uri`) and hands the raw UTF-8 content here; parsing,
     * conflict detection and the atomic commit all run on [ioDispatcher] (AD-2).
     */

    private var parseImportJob: Job? = null

    /** The picker returned a URI and the Fragment started reading it. */
    fun onImportReadingStarted() {
        parseImportJob?.cancel()
        _importState.value = HistoricalImportState.Parsing
    }

    /** The picked file could not be read (gone, unreadable, oversized). */
    fun onImportReadFailed() {
        parseImportJob?.cancel()
        _importState.value = HistoricalImportState.Error(HistoricalImportError.IoError)
    }

    /** Parses and validates the full file; emits the preview or the first error. */
    fun parseHistoricalImport(fileName: String, rawContent: String) {
        parseImportJob?.cancel()
        _importState.value = HistoricalImportState.Parsing
        parseImportJob = viewModelScope.launch {
            try {
                val outcome = withContext(ioDispatcher) {
                    previewHistoricalImportUseCase(fileName, rawContent)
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
            } catch (_: Exception) {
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
     * `daily_entries` / `period_logs` change, then the Cycle & Rhythm card is
     * re-read immediately so predictions and anomaly toggles reflect the import.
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
                refreshCycleSettings()
                _importState.value = HistoricalImportState.Completed(result)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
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

    fun enablePasscodeLock(pin: String, confirmPin: String) {
        if (_passcodeToggleState.value is PasscodeToggleState.Processing) return
        val profileId = sessionRepository.getActiveProfileId()
        if (profileId == null) {
            _passcodeToggleState.value = PasscodeToggleState.Error(ERROR_NO_ACTIVE_PROFILE)
            return
        }
        _passcodeToggleState.value = PasscodeToggleState.Processing
        viewModelScope.launch {
            val result = withContext(backgroundDispatcher) {
                enablePasscodeLockUseCase(profileId, pin, confirmPin)
            }
            result.fold(
                onSuccess = {
                    refreshProfile()
                    _passcodeToggleState.value = PasscodeToggleState.Toggled(enabled = true)
                },
                onFailure = { error ->
                    _passcodeToggleState.value = PasscodeToggleState.Error(
                        error.message ?: EnablePasscodeLockUseCase.ERROR_INVALID_PIN_LENGTH
                    )
                }
            )
        }
    }

    fun disablePasscodeLock(currentPin: String) {
        if (_passcodeToggleState.value is PasscodeToggleState.Processing) return
        val profileId = sessionRepository.getActiveProfileId()
        if (profileId == null) {
            _passcodeToggleState.value = PasscodeToggleState.Error(ERROR_NO_ACTIVE_PROFILE)
            return
        }
        _passcodeToggleState.value = PasscodeToggleState.Processing
        viewModelScope.launch {
            val result = withContext(backgroundDispatcher) {
                disablePasscodeLockUseCase(profileId, currentPin)
            }
            result.fold(
                onSuccess = {
                    refreshProfile()
                    _passcodeToggleState.value = PasscodeToggleState.Toggled(enabled = false)
                },
                onFailure = { error ->
                    if (error is PasscodeLockoutException) {
                        _passcodeToggleState.value = PasscodeToggleState.Lockout(error.remainingSeconds)
                    } else {
                        _passcodeToggleState.value = PasscodeToggleState.Error(
                            error.message ?: DisablePasscodeLockUseCase.ERROR_INCORRECT_PASSCODE
                        )
                    }
                }
            )
        }
    }

    fun clearPasscodeToggleState() {
        _passcodeToggleState.value = PasscodeToggleState.Idle
    }

    fun logout() {
        logoutUseCase()
    }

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
        if (range.from.isAfter(range.to)) {
            _exportState.value = ExportState.Error(ERROR_INVALID_DATE_RANGE)
            return
        }
        val selectedFormat = _format.value ?: ExportFormat.CSV
        val payload = try {
            exportLogsUseCase(selectedFormat, range.from, range.to)
        } catch (e: IllegalArgumentException) {
            logExportException(e, selectedFormat, range, activeProfile.id)
            _exportState.value = ExportState.Error(e.message ?: ERROR_INVALID_DATE_RANGE)
            return
        } catch (e: Exception) {
            logExportException(e, selectedFormat, range, activeProfile.id)
            _exportState.value = ExportState.Error(ERROR_EXPORT_FAILED)
            return
        }
        _exportState.value = if (payload.rowCount == 0) {
            ExportState.Empty
        } else {
            ExportState.Ready(payload)
        }
    }

    /** Resets the export state so a rotation does not re-trigger the Intent. */
    fun clearExportState() {
        _exportState.value = ExportState.Idle
    }

    // --- Pending "Save to file…" payload (story 8.2, AC #2) ---------------------------

    /**
     * The payload waiting to be written into the user-picked document, kept
     * in the ViewModel (not in a Fragment field) so it survives the rotation
     * that may happen while the system document picker is foregrounded.
     * Plain field on purpose: no `Uri`, no `File`, no LiveData re-dispatch.
     */
    private var pendingSavePayload: ExportPayload? = null

    /** Arms the carrier before the document picker is launched. */
    fun setPendingSavePayload(payload: ExportPayload) {
        pendingSavePayload = payload
    }

    /**
     * Returns and clears the pending payload — a single-use carrier, so a
     * second consume (or a consume that was never armed) returns `null`.
     */
    fun consumePendingSavePayload(): ExportPayload? {
        val payload = pendingSavePayload
        pendingSavePayload = null
        return payload
    }

    // --- Backup ----------------------------------------------------------------------

    /** `myfoodtracker_backup_<yyyy-MM-dd>.db`, device-local date by default. */
    fun backupFileName(date: LocalDate = LocalDate.now()): String =
        backupDatabaseUseCase.backupFileName(date)

    fun onBackupPreparing() {
        _backupState.value = BackupState.Preparing
    }

    fun onBackupReady(fileName: String) {
        _backupState.value = BackupState.Ready(fileName)
    }

    fun onBackupSaved(fileName: String) {
        _backupState.value = BackupState.Saved(fileName)
    }

    fun onBackupFailed(reason: BackupErrorReason) {
        _backupState.value = BackupState.Error(reason)
    }

    fun cancelBackup() {
        _backupState.value = BackupState.Idle
    }

    // --- Restore ---------------------------------------------------------------------

    fun onRestoreValidating() {
        _restoreState.value = RestoreState.Validating
    }

    fun onRestoreCandidateReady(candidateName: String) {
        _restoreState.value = RestoreState.ConfirmRequired(candidateName)
    }

    fun onRestoreInvalid(reason: BackupErrorReason) {
        _restoreState.value = RestoreState.Invalid(reason)
    }

    /**
     * Advances the state machine to the committed restore.
     *
     * Unlike the export state, [RestoreState.ConfirmRequired] and
     * [RestoreState.Staged] are **not** cleared after being observed: the
     * Fragment re-shows the dialogs from the retained state after a rotation.
     */
    fun onRestoreStaged() {
        _restoreState.value = RestoreState.Staged
    }

    fun onRestoreFailed(reason: BackupErrorReason) {
        _restoreState.value = RestoreState.Error(reason)
    }

    /** The user accepted the overwrite warning. */
    fun confirmRestore() {
        if (_restoreState.value is RestoreState.ConfirmRequired) {
            _restoreState.value = RestoreState.Staged
        }
    }

    /** The user cancelled either dialog: nothing is pending any more. */
    fun cancelRestore() {
        _restoreState.value = RestoreState.Idle
    }

    private fun logExportException(
        exception: Exception,
        format: ExportFormat,
        range: DateRange,
        profileId: String
    ) {
        val detail = "Export failed [profileId=$profileId, format=$format, " +
            "from=${range.from}, to=${range.to}]: ${exception::class.java.name}: ${exception.message}"
        try {
            Log.e(LOG_TAG, detail, exception)
        } catch (_: RuntimeException) {
            // Host JVM unit tests do not mock android.util.Log; fall back to stderr.
            System.err.println("$LOG_TAG: $detail")
            exception.printStackTrace(System.err)
        }
    }

    companion object {
        private const val LOG_TAG = "SettingsViewModel"
        const val ERROR_NO_ACTIVE_PROFILE = "No active profile"
        const val ERROR_INVALID_DATE_RANGE = "Invalid date range"
        const val ERROR_EXPORT_FAILED = "Export failed"

        /** First day of the current month → today, both inclusive. */
        fun defaultDateRange(today: LocalDate = LocalDate.now()): DateRange =
            DateRange(
                from = today.withDayOfMonth(1),
                to = today
            )
    }
}
