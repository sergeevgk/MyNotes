package com.example.myfoodtracker.presentation.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.OpenableColumns
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.myfoodtracker.R
import com.example.myfoodtracker.data.backup.DatabaseBackupManager
import com.example.myfoodtracker.data.export.HistoricalImportFileReader
import com.example.myfoodtracker.data.export.LogExportFileWriter
import com.example.myfoodtracker.databinding.DialogHistoricalImportBinding
import com.example.myfoodtracker.databinding.DialogPasscodePinBinding
import com.example.myfoodtracker.databinding.FragmentSettingsBinding
import com.example.myfoodtracker.databinding.ItemSettingsAnomalyCycleBinding
import com.example.myfoodtracker.domain.model.BackupErrorReason
import com.example.myfoodtracker.domain.model.BackupValidation
import com.example.myfoodtracker.domain.model.ExportFormat
import com.example.myfoodtracker.domain.model.ExportPayload
import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.ImportConflictStrategy
import com.example.myfoodtracker.domain.usecase.DisablePasscodeLockUseCase
import com.example.myfoodtracker.domain.usecase.EnablePasscodeLockUseCase
import com.example.myfoodtracker.presentation.navigation.WarmResumeLockGate
import com.example.myfoodtracker.presentation.ui.settings.model.BackupState
import com.example.myfoodtracker.presentation.ui.settings.model.CycleSettingsUiState
import com.example.myfoodtracker.presentation.ui.settings.model.DateRange
import com.example.myfoodtracker.presentation.ui.settings.model.ExportState
import com.example.myfoodtracker.presentation.ui.settings.model.HistoricalImportState
import com.example.myfoodtracker.presentation.ui.settings.model.PasscodeToggleState
import com.example.myfoodtracker.presentation.ui.settings.model.RestoreState
import com.example.myfoodtracker.presentation.viewmodel.SettingsViewModel
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Settings & Data Management screen.
 *
 * The screen hosts the log export (format toggle, date-range picker, Sharesheet
 * and the system document picker) and, below it, the database backup/restore
 * section.
 *
 * The Fragment — not the ViewModel — performs the file IO and launches the
 * Intents, because both need a `Context` (project rule).
 */
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SettingsViewModel by viewModel()
    private val fileWriter: LogExportFileWriter by inject()
    private val backupManager: DatabaseBackupManager by inject()
    private val importFileReader: HistoricalImportFileReader by inject()
    private val warmResumeLockGate: WarmResumeLockGate by inject()

    /** Which export destination the user asked for. */
    private var pendingAction: ExportAction? = null

    /**
     * The currently shown backup/restore dialog. Kept so a re-dispatch of the
     * retained restore state cannot stack a second dialog on top.
     */
    private var restoreDialog: AlertDialog? = null
    private var pinDialog: AlertDialog? = null
    private var pinDialogBinding: DialogPasscodePinBinding? = null
    private var suppressSwitchListener: Boolean = false

    /**
     * The currently shown historical import dialog. Kept so a re-dispatch of
     * the retained import state cannot stack a second dialog on top.
     */
    private var importDialog: AlertDialog? = null
    private var importDialogBinding: DialogHistoricalImportBinding? = null

    /**
     * Guards the baseline text fields: programmatic `setText` from the
     * `cycleSettingsState` observer must not re-enter the ViewModel
     * (feedback loop / cursor jump prevention).
     */
    private var suppressBaselineTextWatchers: Boolean = false

    /**
     * Cached anomaly row bindings keyed by cycle start date in display order so
     * toggling a switch or editing baseline inputs updates rows in place without
     * detaching active views (preserves switch animation and TalkBack focus).
     */
    private val anomalyRowBindings = linkedMapOf<LocalDate, ItemSettingsAnomalyCycleBinding>()

    private val createDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val payload = viewModel.consumePendingSavePayload()
            if (result.resultCode != Activity.RESULT_OK) {
                // The user cancelled — nothing is written and no error is shown.
                return@registerForActivityResult
            }
            val uri = result.data?.data
            if (uri == null || payload == null) {
                showError(getString(R.string.export_error_save_failed))
                return@registerForActivityResult
            }
            try {
                fileWriter.writeToUri(uri, payload.content)
                showSuccess(payload)
            } catch (e: Exception) {
                Log.e(
                    LOG_TAG,
                    "Failed to write export to URI [fileName=${payload.fileName}, format=${payload.format}, rowCount=${payload.rowCount}, uri=$uri]",
                    e
                )
                showError(getString(R.string.export_error_save_failed))
            }
        }

    /**
     * The system create-document picker for a database backup. The launched
     * argument becomes `EXTRA_TITLE`, i.e. the pre-filled file name.
     */
    private val createBackupDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument(MIME_TYPE_SQLITE)) { uri ->
            handleBackupDestination(uri)
        }

    /** The system open-document picker for a restore candidate. */
    private val openBackupDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            // A cancelled picker writes nothing, changes nothing and shows no error.
            if (uri == null) return@registerForActivityResult
            validateAndAskToRestore(uri)
        }

    /** The system open-document picker for a historical import file (story 5.1). */
    private val openImportDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            // A cancelled picker returns silently: zero DB writes, no error shown.
            if (uri == null) return@registerForActivityResult
            readAndParseImport(uri)
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Re-attach the positive listener if the date-range picker survived a screen rotation.
        @Suppress("UNCHECKED_CAST")
        (parentFragmentManager.findFragmentByTag(TAG_DATE_RANGE_PICKER)
            as? MaterialDatePicker<androidx.core.util.Pair<Long, Long>>)?.let { existingPicker ->
            attachDateRangePickerListener(existingPicker)
        }

        binding.toggleFormat.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.setFormat(
                if (checkedId == R.id.btn_format_txt) ExportFormat.TXT else ExportFormat.CSV
            )
        }

        binding.btnDateRange.setOnClickListener { showDateRangePicker() }

        binding.btnExportShare.setOnClickListener {
            pendingAction = ExportAction.SHARE
            viewModel.export()
        }

        binding.btnExportSave.setOnClickListener {
            pendingAction = ExportAction.SAVE
            viewModel.export()
        }

        binding.btnSettingsLogout.setOnClickListener {
            viewModel.logout()
            binding.root.announceForAccessibility(getString(R.string.a11y_app_locked))
            if (findNavController().currentDestination?.id == R.id.settingsFragment) {
                findNavController().navigate(R.id.action_settingsFragment_to_passcodeAuthFragment)
            }
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            binding.tvSettingsUsername.text =
                getString(R.string.settings_signed_in_format, state.username)
            binding.tvSettingsProfileId.text =
                getString(R.string.active_profile_format, state.profileId)
            suppressSwitchListener = true
            binding.switchPasscodeLock.isChecked = state.isPasscodeLockEnabled
            suppressSwitchListener = false
            binding.btnSettingsLogout.visibility =
                if (state.isPasscodeLockEnabled) View.VISIBLE else View.GONE
        }

        // Handle both tap and horizontal swipe/drag gestures on MaterialSwitch without
        // letting the switch flip visually before the PIN dialog completes.
        binding.switchPasscodeLock.setOnCheckedChangeListener { _, _ ->
            if (suppressSwitchListener) return@setOnCheckedChangeListener
            val currentlyEnabled = viewModel.uiState.value?.isPasscodeLockEnabled == true
            suppressSwitchListener = true
            binding.switchPasscodeLock.isChecked = currentlyEnabled
            suppressSwitchListener = false
            if (currentlyEnabled) {
                showDisablePasscodeDialog()
            } else {
                showEnablePasscodeDialog()
            }
        }

        viewModel.passcodeToggleState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is PasscodeToggleState.Processing -> {
                    setPinDialogInteractive(false)
                }
                is PasscodeToggleState.Toggled -> {
                    dismissPinDialog()
                    val msgRes = if (state.enabled) {
                        R.string.settings_passcode_enabled
                    } else {
                        R.string.settings_passcode_disabled
                    }
                    showMessage(getString(msgRes))
                    viewModel.clearPasscodeToggleState()
                }
                is PasscodeToggleState.Error -> {
                    setPinDialogInteractive(true)
                    showPinDialogError(mapPasscodeErrorMessage(state.message))
                    viewModel.clearPasscodeToggleState()
                }
                is PasscodeToggleState.Lockout -> {
                    setPinDialogInteractive(true)
                    showPinDialogError(getString(R.string.auth_error_lockout, state.remainingSeconds))
                    viewModel.clearPasscodeToggleState()
                }
                PasscodeToggleState.Idle -> Unit
            }
        }

        viewModel.format.observe(viewLifecycleOwner) { format ->
            binding.btnExportShare.setText(
                if (format == ExportFormat.TXT) {
                    R.string.settings_export_share_txt
                } else {
                    R.string.settings_export_share
                }
            )
            val checkedId = if (format == ExportFormat.TXT) {
                R.id.btn_format_txt
            } else {
                R.id.btn_format_csv
            }
            if (binding.toggleFormat.checkedButtonId != checkedId) {
                binding.toggleFormat.check(checkedId)
            }
        }

        viewModel.dateRange.observe(viewLifecycleOwner) { range ->
            val label = formatRange(range)
            binding.btnDateRange.text = label
            binding.btnDateRange.contentDescription =
                getString(R.string.a11y_export_date_range, label)
        }

        binding.etBaselineCycleLength.doAfterTextChanged { editable ->
            if (suppressBaselineTextWatchers) return@doAfterTextChanged
            viewModel.onBaselineCycleLengthChanged(editable?.toString().orEmpty())
        }

        binding.etBaselinePeriodDuration.doAfterTextChanged { editable ->
            if (suppressBaselineTextWatchers) return@doAfterTextChanged
            viewModel.onBaselinePeriodDurationChanged(editable?.toString().orEmpty())
        }

        viewModel.cycleSettingsState.observe(viewLifecycleOwner) { state ->
            renderCycleSettings(state)
        }

        viewModel.exportState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is ExportState.Ready -> handleReady(state.payload)
                is ExportState.Empty -> showMessage(getString(R.string.export_empty))
                is ExportState.Error -> showMessage(mapErrorMessage(state.message))
                ExportState.Idle -> Unit
            }
            // Clear the state so a rotation does not re-trigger the Intent.
            // Guarded on `Idle`: LiveData re-dispatches when a value is set from
            // inside an observer, so clearing unconditionally would loop forever.
            if (state !is ExportState.Idle) {
                viewModel.clearExportState()
            }
        }

        binding.btnBackupDatabase.setOnClickListener { startBackup() }
        binding.btnRestoreDatabase.setOnClickListener { launchRestorePicker() }

        // The Backup & Restore card renders errors inline (UX-DR10): both state
        // flows delegate to a single renderer so a retained BackupState.Error or
        // RestoreState.Invalid/Error survives screen rotation without clobbering
        // the shared error TextView.
        viewModel.backupState.observe(viewLifecycleOwner) {
            renderBackupRestoreError()
        }

        // The dialog states are rendered from the retained state so a rotation
        // re-shows the prompt instead of stranding the user with a staged
        // restore; any non-dialog state (including Invalid/Error) dismisses an
        // open restore dialog before rendering the inline danger error (AC #5).
        viewModel.restoreState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is RestoreState.ConfirmRequired -> showRestoreConfirmDialog(state.candidateName)
                RestoreState.Staged -> showRestartDialog()
                else -> dismissRestoreDialog()
            }
            renderBackupRestoreError()
        }

        binding.btnImportHistoricalData.setOnClickListener { launchImportPicker() }

        // ConfirmRequired is rendered from the retained state, so a rotation
        // re-shows the summary dialog with the chosen strategy intact.
        viewModel.importState.observe(viewLifecycleOwner) { state ->
            renderImportState(state)
        }
    }

    override fun onResume() {
        super.onResume()
        // The profile may have changed while the screen was in the background.
        viewModel.refreshProfile()
        // Periods logged on the Calendar tab must appear here immediately.
        viewModel.refreshCycleSettings()
    }

    // --- Export --------------------------------------------------------------------

    private fun handleReady(payload: ExportPayload) {
        when (pendingAction) {
            ExportAction.SHARE -> shareExport(payload)
            ExportAction.SAVE -> startSaveToFile(payload)
            null -> Unit
        }
        pendingAction = null
    }

    /**
     * Writes the file into the app cache and hands it to the Android Sharesheet
     * as a `content://` URI. A `file://` URI would throw `FileUriExposedException`.
     */
    private fun shareExport(payload: ExportPayload) {
        if (!isAdded) return
        try {
            val file = fileWriter.writeToCache(payload.fileName, payload.content)
            val uri = fileWriter.contentUriFor(file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = payload.format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_share_subject))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, getString(R.string.export_share_title))
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            warmResumeLockGate.markExternalPickerLaunched()
            startActivity(chooser)
            showSuccess(payload)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(
                LOG_TAG,
                "Failed to share export [fileName=${payload.fileName}, format=${payload.format}, rowCount=${payload.rowCount}]",
                e
            )
            showError(getString(R.string.export_error_failed))
        }
    }

    /**
     * Opens the system document picker. Nothing is written until the user has
     * confirmed a destination.
     */
    private fun startSaveToFile(payload: ExportPayload) {
        if (!isAdded) return
        // The pending payload lives in the ViewModel, not in a Fragment field,
        // so a rotation while the picker is foregrounded cannot lose it
        // (bug 5.1-F2 / story 8.2 AC #2).
        viewModel.setPendingSavePayload(payload)
        try {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = payload.format.mimeType
                putExtra(Intent.EXTRA_TITLE, payload.fileName)
            }
            warmResumeLockGate.markExternalPickerLaunched()
            createDocumentLauncher.launch(intent)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(
                LOG_TAG,
                "Failed to launch document picker [fileName=${payload.fileName}, format=${payload.format}]",
                e
            )
            // The picker never opened, so the result callback will not run:
            // disarm the carrier so a stale payload cannot be consumed later.
            viewModel.consumePendingSavePayload()
            showError(getString(R.string.export_error_failed))
        }
    }

    // --- Backup & restore ------------------------------------------------------------

    /**
     * Materialises the backup in the app cache and opens the create-document
     * picker. Nothing is written to the user's chosen location until the picker
     * returns a URI.
     */
    private fun startBackup() {
        if (!isAdded) return
        if (viewModel.restoreState.value is RestoreState.Invalid ||
            viewModel.restoreState.value is RestoreState.Error
        ) {
            viewModel.cancelRestore()
        }
        viewModel.onBackupPreparing()
        val fileName = viewModel.backupFileName()
        try {
            backupManager.createBackupFile(fileName)
            viewModel.onBackupReady(fileName)
            warmResumeLockGate.markExternalPickerLaunched()
            createBackupDocumentLauncher.launch(fileName)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(LOG_TAG, "Failed to prepare the database backup [fileName=$fileName]", e)
            backupManager.deleteCachedBackup(fileName)
            viewModel.onBackupFailed(BackupErrorReason.IO_ERROR)
            // The inline error is rendered by the backupState observer from the
            // retained Error state (survives rotation); announce for TalkBack.
            announceBackupRestoreError(R.string.backup_error_failed)
        }
    }

    /**
     * Called when the create-document picker returns. `Ready(fileName)` — not a
     * Fragment field — is the source of the deterministic cache path, so a
     * rotation cannot lose the prepared backup.
     */
    private fun handleBackupDestination(uri: Uri?) {
        val fileName = (viewModel.backupState.value as? BackupState.Ready)?.fileName ?: return
        if (uri == null) {
            // The user cancelled: delete the cache artifact and show no error.
            backupManager.deleteCachedBackup(fileName)
            viewModel.cancelBackup()
            return
        }
        try {
            backupManager.writeBackupTo(uri, fileName)
            backupManager.deleteCachedBackup(fileName)
            viewModel.onBackupSaved(fileName)
            showBackupSuccess(fileName)
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Failed to write the database backup [fileName=$fileName, uri=$uri]", e)
            backupManager.deleteCachedBackup(fileName)
            viewModel.onBackupFailed(BackupErrorReason.IO_ERROR)
            announceBackupRestoreError(R.string.backup_error_failed)
        }
    }

    private fun launchRestorePicker() {
        if (!isAdded) return
        if (viewModel.backupState.value is BackupState.Error) {
            viewModel.cancelBackup()
        }
        try {
            warmResumeLockGate.markExternalPickerLaunched()
            openBackupDocumentLauncher.launch(BACKUP_MIME_TYPES)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(LOG_TAG, "Failed to launch the restore file picker", e)
            viewModel.onRestoreFailed(BackupErrorReason.IO_ERROR)
            announceBackupRestoreError(R.string.restore_error_failed)
        }
    }

    /** Copies the picked file into the cache and validates it before anything is touched. */
    private fun validateAndAskToRestore(uri: Uri) {
        if (!isAdded) return
        viewModel.onRestoreValidating()
        val candidateName = resolveDisplayName(uri) ?: DEFAULT_CANDIDATE_NAME
        val validation = try {
            backupManager.validateCandidate(uri)
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Failed to read the selected backup [uri=$uri]", e)
            backupManager.deleteCachedCandidate()
            viewModel.onRestoreFailed(BackupErrorReason.IO_ERROR)
            announceBackupRestoreError(R.string.restore_error_failed)
            return
        }
        when (validation) {
            is BackupValidation.Valid -> viewModel.onRestoreCandidateReady(candidateName)
            is BackupValidation.Invalid -> {
                backupManager.deleteCachedCandidate()
                viewModel.onRestoreInvalid(validation.reason)
                showRestoreError(validation.reason)
            }
        }
    }

    private fun showRestoreConfirmDialog(candidateName: String) {
        if (!isAdded || restoreDialog?.isShowing == true) return
        // The exact overwrite wording is required; the picked file's display name
        // is appended so the user knows what is about to be restored.
        val message = getString(R.string.restore_confirm_message) + "\n\n" + candidateName
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_MyNotes_AlertDialog)
            .setTitle(R.string.restore_confirm_title)
            .setMessage(message)
            .setNegativeButton(R.string.action_cancel) { _, _ -> abortRestore() }
            .setPositiveButton(R.string.restore_confirm_positive, null)
            .setOnCancelListener { abortRestore() }
            .create()
        restoreDialog = dialog
        dialog.show()
        // The destructive action is tinted with the danger token (AC #3); the
        // click is overridden so `confirmRestore()` only fires after staging
        // succeeds — `Staged` must never be emitted before the candidate is
        // durably written to disk.
        val positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        positiveButton.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger))
        positiveButton.setOnClickListener {
            positiveButton.isEnabled = false
            stageRestore()
        }
    }

    /**
     * The commit point: the validated candidate is durably written to
     * `filesDir/pending_restore/` before the restart prompt is shown. Only a
     * successful stage advances the ViewModel to `Staged` (via
     * [SettingsViewModel.confirmRestore]); a failure lands in `Error`, which
     * the observer renders as the inline danger message.
     */
    private fun stageRestore() {
        dismissRestoreDialog()
        try {
            backupManager.stageRestore(backupManager.cachedCandidateFile())
            backupManager.deleteCachedCandidate()
            viewModel.confirmRestore()
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Failed to stage the database restore", e)
            backupManager.discardStagedRestore()
            viewModel.onRestoreFailed(BackupErrorReason.IO_ERROR)
            announceBackupRestoreError(R.string.restore_error_failed)
        }
    }

    private fun showRestartDialog() {
        if (!isAdded || restoreDialog?.isShowing == true) return
        // AC #6: the prompt must make clear that the local data is replaced.
        val message = getString(R.string.restore_restart_message) + "\n\n" +
            getString(R.string.restore_restart_message_replace_notice)
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_MyNotes_AlertDialog)
            .setTitle(R.string.restore_restart_title)
            .setMessage(message)
            .setNegativeButton(R.string.action_cancel) { _, _ -> abortRestore() }
            .setPositiveButton(R.string.restore_restart_positive, null)
            .setOnCancelListener { abortRestore() }
            .create()
        restoreDialog = dialog
        dialog.show()
        val positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        positiveButton.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger))
        positiveButton.setOnClickListener {
            backupManager.deleteCachedCandidate()
            Process.killProcess(Process.myPid())
        }
    }

    /** Cancelling either dialog discards the staged restore and cached candidate. */
    private fun abortRestore() {
        viewModel.cancelRestore()
        backupManager.discardStagedRestore()
        backupManager.deleteCachedCandidate()
    }

    private fun dismissRestoreDialog() {
        restoreDialog?.dismiss()
        restoreDialog = null
    }

    /** Uses the picked file's display name; never shows a raw path. */
    private fun resolveDisplayName(uri: Uri): String? = try {
        requireContext().contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
    } catch (e: Exception) {
        Log.w(LOG_TAG, "Could not read the display name of $uri", e)
        null
    }

    private fun showRestoreError(reason: BackupErrorReason) {
        if (!isAdded || _binding == null) return
        // The inline danger error is rendered by the restoreState observer from
        // the retained Invalid/Error state (survives rotation, AC #5); only the
        // TalkBack announcement happens here — no duplicate Snackbar noise.
        binding.root.announceForAccessibility(
            getString(R.string.a11y_restore_invalid, getString(restoreErrorString(reason)))
        )
    }

    private fun announceBackupRestoreError(messageResId: Int) {
        if (!isAdded || _binding == null) return
        binding.root.announceForAccessibility(getString(messageResId))
    }

    /**
     * Derives the Backup & Restore card's inline `@color/danger` error from
     * both retained states so a rotation never lets an idle peer observer hide
     * an active error.
     */
    private fun renderBackupRestoreError() {
        if (!isAdded || _binding == null) return
        val errorMessage = when (val restore = viewModel.restoreState.value) {
            is RestoreState.Invalid -> getString(restoreErrorString(restore.reason))
            is RestoreState.Error -> getString(restoreErrorString(restore.reason))
            else -> when (viewModel.backupState.value) {
                is BackupState.Error -> getString(R.string.backup_error_failed)
                else -> null
            }
        }
        if (errorMessage != null) {
            showBackupRestoreError(errorMessage)
        } else {
            hideBackupRestoreError()
        }
    }

    /** Renders the inline `@color/danger` error inside the Backup & Restore card. */
    private fun showBackupRestoreError(message: String) {
        if (!isAdded || _binding == null) return
        binding.tvBackupRestoreError.text = message
        binding.tvBackupRestoreError.visibility = View.VISIBLE
    }

    private fun hideBackupRestoreError() {
        if (!isAdded || _binding == null) return
        binding.tvBackupRestoreError.visibility = View.GONE
    }

    private fun showBackupSuccess(fileName: String) {
        if (!isAdded) return
        binding.root.announceForAccessibility(
            getString(R.string.a11y_backup_success, fileName)
        )
        Snackbar.make(
            binding.root,
            getString(R.string.backup_success_format, fileName),
            Snackbar.LENGTH_LONG
        ).show()
    }

    private fun restoreErrorString(reason: BackupErrorReason): Int = when (reason) {
        BackupErrorReason.NOT_A_DATABASE -> R.string.restore_error_not_a_database
        BackupErrorReason.INTEGRITY_CHECK_FAILED -> R.string.restore_error_integrity
        BackupErrorReason.UNSUPPORTED_BACKUP_VERSION -> R.string.restore_error_version
        BackupErrorReason.SCHEMA_VERSION_MISMATCH -> R.string.restore_error_schema_version
        BackupErrorReason.SCHEMA_MISMATCH -> R.string.restore_error_schema
        BackupErrorReason.MISSING_TABLES -> R.string.restore_error_missing_tables
        BackupErrorReason.INCOMPLETE_BACKUP -> R.string.restore_error_incomplete
        BackupErrorReason.IO_ERROR -> R.string.restore_error_failed
    }

    // --- Historical Data Import (Story 5.1) ------------------------------------------

    /**
     * Opens the system document picker for a CSV/JSON history file. The picker
     * is exempt from the warm-resume passcode lock while it is foregrounded.
     */
    private fun launchImportPicker() {
        if (!isAdded) return
        try {
            warmResumeLockGate.markExternalPickerLaunched()
            openImportDocumentLauncher.launch(IMPORT_MIME_TYPES)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(LOG_TAG, "Failed to launch the import file picker", e)
            showMessage(getString(R.string.import_error_io))
        }
    }

    /**
     * Reads the picked file on `Dispatchers.IO` and hands the raw UTF-8 text to
     * the ViewModel, which parses it on `ioDispatcher` (AD-2). A cancellation
     * (view destroyed mid-read) resets the state machine so it never gets
     * stuck in `Parsing`.
     */
    private fun readAndParseImport(uri: Uri) {
        viewModel.onImportReadingStarted()
        viewLifecycleOwner.lifecycleScope.launch {
            val (displayName, rawContent) = try {
                withContext(Dispatchers.IO) {
                    val name = resolveDisplayName(uri) ?: DEFAULT_IMPORT_NAME
                    val content = importFileReader.readUtf8(uri)
                    name to content
                }
            } catch (e: CancellationException) {
                viewModel.cancelHistoricalImport()
                throw e
            } catch (e: Exception) {
                Log.e(LOG_TAG, "Failed to read the selected import file [uri=$uri]", e)
                viewModel.onImportReadFailed()
                return@launch
            }
            viewModel.parseHistoricalImport(displayName, rawContent)
        }
    }

    private fun renderImportState(state: HistoricalImportState) {
        when (state) {
            HistoricalImportState.Idle -> {
                binding.tvImportError.visibility = View.GONE
                binding.btnImportHistoricalData.isEnabled = true
                dismissImportDialog()
            }
            HistoricalImportState.Parsing -> {
                binding.tvImportError.visibility = View.GONE
                binding.btnImportHistoricalData.isEnabled = false
            }
            HistoricalImportState.Committing -> {
                binding.tvImportError.visibility = View.GONE
                binding.btnImportHistoricalData.isEnabled = false
                setImportDialogInteractive(false)
            }
            is HistoricalImportState.ConfirmRequired -> {
                binding.tvImportError.visibility = View.GONE
                showImportConfirmDialog(state)
            }
            is HistoricalImportState.Completed -> {
                dismissImportDialog()
                binding.btnImportHistoricalData.isEnabled = true
                val cyclesText = resources.getQuantityString(
                    R.plurals.import_cycle_count,
                    state.result.importedCycles,
                    state.result.importedCycles
                )
                val notesText = resources.getQuantityString(
                    R.plurals.import_note_count,
                    state.result.importedNotes,
                    state.result.importedNotes
                )
                val message = getString(R.string.import_success_format, cyclesText, notesText)
                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                viewModel.clearImportState()
            }
            is HistoricalImportState.Error -> {
                dismissImportDialog()
                binding.btnImportHistoricalData.isEnabled = true
                val errorText = importErrorText(state.error)
                binding.tvImportError.text = errorText
                binding.tvImportError.visibility = View.VISIBLE
                binding.root.announceForAccessibility(errorText)
            }
        }
    }

    /** Maps a validation/I/O error to its calm, exact inline message. */
    private fun importErrorText(error: HistoricalImportError): String = when (error) {
        HistoricalImportError.EmptyFile -> getString(R.string.import_error_empty)
        HistoricalImportError.IoError -> getString(R.string.import_error_io)
        is HistoricalImportError.InvalidHeader ->
            getString(R.string.import_error_invalid_header, error.lineNumber)
        is HistoricalImportError.InvalidDateFormat ->
            getString(R.string.import_error_invalid_date, error.lineNumber)
        is HistoricalImportError.InvalidRecordType ->
            getString(R.string.import_error_invalid_record_type, error.lineNumber)
        is HistoricalImportError.InvalidFlowIntensity ->
            getString(R.string.import_error_invalid_flow, error.lineNumber)
        is HistoricalImportError.MalformedFile ->
            getString(R.string.import_error_malformed, error.lineNumber)
    }

    /**
     * Shows or updates the Historical Import Summary Dialog. The conflict
     * strategy toggle is initialized from the retained state *before* its
     * checked listener is attached, so a rotation restores the user's choice
     * without a feedback loop.
     */
    private fun showImportConfirmDialog(state: HistoricalImportState.ConfirmRequired) {
        if (!isAdded) return
        if (importDialog?.isShowing == true) {
            updateImportDialog(state)
            return
        }
        val dialogBinding = DialogHistoricalImportBinding.inflate(layoutInflater)
        importDialogBinding = dialogBinding

        val toggle = dialogBinding.toggleImportStrategy
        toggle.check(
            if (state.selectedStrategy == ImportConflictStrategy.OVERWRITE_EXISTING) {
                R.id.btn_import_overwrite
            } else {
                R.id.btn_import_merge
            }
        )
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.selectImportConflictStrategy(
                if (checkedId == R.id.btn_import_overwrite) {
                    ImportConflictStrategy.OVERWRITE_EXISTING
                } else {
                    ImportConflictStrategy.MERGE_NON_EMPTY
                }
            )
        }
        updateImportDialog(state)

        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_MyNotes_AlertDialog)
            .setTitle(R.string.import_dialog_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel) { _, _ -> viewModel.cancelHistoricalImport() }
            .setPositiveButton(R.string.import_dialog_confirm, null)
            .setOnCancelListener { viewModel.cancelHistoricalImport() }
            .create()
        importDialog = dialog
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            viewModel.confirmHistoricalImport()
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(
            ContextCompat.getColor(requireContext(), R.color.period_confirmed)
        )
    }

    /** Re-syncs the summary and conflict section of an already-showing dialog from state. */
    private fun updateImportDialog(state: HistoricalImportState.ConfirmRequired) {
        val dialogBinding = importDialogBinding ?: return
        val summary = state.preview.summary
        dialogBinding.tvImportFileName.text = state.preview.fileName
        val yearRange = if (summary.startYear == summary.endYear) {
            summary.startYear.toString()
        } else {
            getString(
                R.string.import_dialog_year_range_format,
                summary.startYear,
                summary.endYear
            )
        }
        val cyclesText = resources.getQuantityString(
            R.plurals.import_cycle_count,
            summary.cycleCount,
            summary.cycleCount
        )
        val notesText = resources.getQuantityString(
            R.plurals.import_note_count,
            summary.noteCount,
            summary.noteCount
        )
        dialogBinding.tvImportSummary.text = getString(
            R.string.import_dialog_summary_format,
            cyclesText,
            notesText,
            yearRange
        )
        val conflictCount = summary.conflictingDateCount
        dialogBinding.containerImportConflict.visibility =
            if (conflictCount > 0) View.VISIBLE else View.GONE
        if (conflictCount > 0) {
            dialogBinding.tvImportConflictNotice.text = resources.getQuantityString(
                R.plurals.import_dialog_conflict_notice,
                conflictCount,
                conflictCount
            )
        }
        val checkedId = if (state.selectedStrategy == ImportConflictStrategy.OVERWRITE_EXISTING) {
            R.id.btn_import_overwrite
        } else {
            R.id.btn_import_merge
        }
        if (dialogBinding.toggleImportStrategy.checkedButtonId != checkedId) {
            dialogBinding.toggleImportStrategy.check(checkedId)
        }
    }

    private fun setImportDialogInteractive(interactive: Boolean) {
        importDialog?.setCancelable(interactive)
        importDialog?.setCanceledOnTouchOutside(interactive)
        importDialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = interactive
        importDialog?.getButton(AlertDialog.BUTTON_NEGATIVE)?.isEnabled = interactive
        importDialogBinding?.toggleImportStrategy?.isEnabled = interactive
        importDialogBinding?.btnImportMerge?.isEnabled = interactive
        importDialogBinding?.btnImportOverwrite?.isEnabled = interactive
    }

    private fun dismissImportDialog() {
        importDialog?.dismiss()
        importDialog = null
        importDialogBinding = null
    }

    // --- Date range ----------------------------------------------------------------

    private fun showDateRangePicker() {
        if (parentFragmentManager.findFragmentByTag(TAG_DATE_RANGE_PICKER) != null) return
        val range = viewModel.dateRange.value ?: return
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText(getString(R.string.settings_date_range_label))
            .setSelection(
                androidx.core.util.Pair<Long, Long>(
                    range.from.toUtcMillis(),
                    range.to.toUtcMillis()
                )
            )
            .build()

        attachDateRangePickerListener(picker)
        picker.show(parentFragmentManager, TAG_DATE_RANGE_PICKER)
    }

    private fun attachDateRangePickerListener(
        picker: MaterialDatePicker<androidx.core.util.Pair<Long, Long>>
    ) {
        picker.addOnPositiveButtonClickListener { selection ->
            val startMillis = selection.first
            val endMillis = selection.second
            if (startMillis == null || endMillis == null) {
                return@addOnPositiveButtonClickListener
            }
            // Convert exactly like DashboardFragment.showDatePicker, so the
            // exported range never shifts by a day because of the device time zone.
            val from = Instant.ofEpochMilli(startMillis).atZone(ZoneId.of("UTC")).toLocalDate()
            val to = Instant.ofEpochMilli(endMillis).atZone(ZoneId.of("UTC")).toLocalDate()
            viewModel.setDateRange(from, to)
        }
    }

    private fun formatRange(range: DateRange): String {
        val startFormatter = if (range.from.year == range.to.year) {
            rangeStartFormatter
        } else {
            rangeEndFormatter
        }
        return getString(
            R.string.settings_date_range_format,
            range.from.format(startFormatter),
            range.to.format(rangeEndFormatter)
        )
    }

    // --- Cycle & Rhythm (Story 4.2) --------------------------------------------------

    /**
     * Renders the Cycle & Rhythm card. The text fields are only touched when
     * their content differs from the state — programmatic `setText` is guarded
     * by [suppressBaselineTextWatchers] so no feedback loop or cursor jump
     * happens while the user is typing.
     */
    private fun renderCycleSettings(state: CycleSettingsUiState) {
        suppressBaselineTextWatchers = true
        try {
            if (binding.etBaselineCycleLength.text?.toString() != state.cycleLengthInput) {
                binding.etBaselineCycleLength.setText(state.cycleLengthInput)
                binding.etBaselineCycleLength.setSelection(
                    binding.etBaselineCycleLength.text?.length ?: 0
                )
            }
            if (binding.etBaselinePeriodDuration.text?.toString() != state.periodDurationInput) {
                binding.etBaselinePeriodDuration.setText(state.periodDurationInput)
                binding.etBaselinePeriodDuration.setSelection(
                    binding.etBaselinePeriodDuration.text?.length ?: 0
                )
            }
        } finally {
            suppressBaselineTextWatchers = false
        }

        binding.tilBaselineCycleLength.error =
            if (state.cycleLengthError != null) {
                getString(R.string.settings_cycle_length_error)
            } else {
                null
            }
        binding.tilBaselinePeriodDuration.error =
            if (state.periodDurationError != null) {
                getString(R.string.settings_period_duration_error)
            } else {
                null
            }

        binding.tvCyclePredictionStatus.text =
            if (state.usedAdaptiveAverage) {
                getString(
                    R.string.settings_cycle_adaptive_status,
                    state.validCyclesUsed,
                    state.predictedCycleLengthDays,
                    state.predictedBleedingDurationDays
                )
            } else {
                getString(
                    R.string.settings_cycle_cold_start_status,
                    state.baselineCycleLengthDays
                )
            }

        renderAnomalyCycles(state)
    }

    /**
     * Updates anomaly rows in place when the ordered set of anomaly start dates
     * is unchanged; only rebuilds child views when the list membership or order
     * changes. Hides the entire section when empty.
     */
    private fun renderAnomalyCycles(state: CycleSettingsUiState) {
        binding.containerAnomaliesSection.visibility =
            if (state.anomalyCycles.isEmpty()) View.GONE else View.VISIBLE

        val desiredKeys = state.anomalyCycles.map { it.startDate }
        if (anomalyRowBindings.keys.toList() != desiredKeys) {
            anomalyRowBindings.clear()
            binding.listAnomalyCycles.removeAllViews()
            state.anomalyCycles.forEach { item ->
                val rowBinding = ItemSettingsAnomalyCycleBinding.inflate(
                    layoutInflater,
                    binding.listAnomalyCycles,
                    false
                )
                anomalyRowBindings[item.startDate] = rowBinding
                binding.listAnomalyCycles.addView(rowBinding.root)
            }
        }

        state.anomalyCycles.forEach { item ->
            val rowBinding = anomalyRowBindings[item.startDate] ?: return@forEach
            val rangeLabel = formatRange(DateRange(item.startDate, item.endDate))
            val startDateLabel = item.startDate.format(rangeEndFormatter)
            rowBinding.tvAnomalyDateRange.text = rangeLabel
            rowBinding.tvAnomalyDescription.text = getString(
                if (item.isIncludedInPrediction) {
                    R.string.settings_anomaly_included_format
                } else {
                    R.string.settings_anomaly_excluded_format
                },
                item.cycleLengthDays
            )
            rowBinding.switchAnomalyInclude.contentDescription = getString(
                R.string.a11y_switch_anomaly_include,
                item.cycleLengthDays,
                startDateLabel
            )
            rowBinding.switchAnomalyInclude.setOnCheckedChangeListener(null)
            if (rowBinding.switchAnomalyInclude.isChecked != item.isIncludedInPrediction) {
                rowBinding.switchAnomalyInclude.isChecked = item.isIncludedInPrediction
            }
            rowBinding.switchAnomalyInclude.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked == item.isIncludedInPrediction) {
                    return@setOnCheckedChangeListener
                }
                viewModel.setAnomalyIncluded(item.startDate, isChecked)
            }
        }
    }

    // --- Feedback ------------------------------------------------------------------

    private fun showSuccess(payload: ExportPayload) {
        if (!isAdded) return
        val formatLabel = getString(
            if (payload.format == ExportFormat.TXT) {
                R.string.settings_format_txt
            } else {
                R.string.settings_format_csv
            }
        )
        val message = getString(
            if (payload.format == ExportFormat.TXT) {
                R.string.export_success_txt
            } else {
                R.string.export_success_csv
            },
            payload.rowCount
        )
        binding.root.announceForAccessibility(
            getString(R.string.a11y_export_success, payload.rowCount, formatLabel)
        )
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun showError(message: String) {
        showMessage(message)
    }

    private fun showMessage(message: String) {
        if (!isAdded) return
        binding.root.announceForAccessibility(message)
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun mapErrorMessage(message: String): String = when (message) {
        SettingsViewModel.ERROR_NO_ACTIVE_PROFILE -> getString(R.string.export_error_profile)
        SettingsViewModel.ERROR_INVALID_DATE_RANGE -> getString(R.string.export_error_range)
        else -> getString(R.string.export_error_failed)
    }

    private fun mapPasscodeErrorMessage(message: String): String = when (message) {
        EnablePasscodeLockUseCase.ERROR_INVALID_PIN_LENGTH -> getString(R.string.pin_dialog_error_length)
        EnablePasscodeLockUseCase.ERROR_PIN_MISMATCH -> getString(R.string.pin_dialog_error_mismatch)
        DisablePasscodeLockUseCase.ERROR_INCORRECT_PASSCODE -> getString(R.string.auth_error_incorrect_passcode)
        SettingsViewModel.ERROR_NO_ACTIVE_PROFILE -> getString(R.string.export_error_profile)
        else -> getString(R.string.pin_dialog_error_failed)
    }

    private fun setPinDialogInteractive(interactive: Boolean) {
        pinDialog?.setCancelable(interactive)
        pinDialog?.setCanceledOnTouchOutside(interactive)
        pinDialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = interactive
        pinDialog?.getButton(AlertDialog.BUTTON_NEGATIVE)?.isEnabled = interactive
    }

    private fun showPinDialogError(localizedMessage: String) {
        val errorView = pinDialogBinding?.tvPinDialogError
        if (errorView != null) {
            errorView.text = localizedMessage
            errorView.visibility = View.VISIBLE
        } else {
            showError(localizedMessage)
        }
    }

    // --- Helpers -------------------------------------------------------------------

    private fun LocalDate.toUtcMillis(): Long =
        atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()

    // Instance fields, not static: the default locale must be resolved when the
    // screen is created, not when the class is loaded.
    private val rangeStartFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val rangeEndFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    private fun showEnablePasscodeDialog() {
        if (!isAdded || pinDialog?.isShowing == true) return
        val dialogBinding = DialogPasscodePinBinding.inflate(layoutInflater)
        pinDialogBinding = dialogBinding
        dialogBinding.tvPinDialogMessage.visibility = View.GONE
        dialogBinding.tilConfirmPin.visibility = View.VISIBLE

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.pin_dialog_enable_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel) { _, _ -> dismissPinDialog() }
            .setPositiveButton(R.string.pin_dialog_enable_positive, null)
            .setOnCancelListener { dismissPinDialog() }
            .create()
        pinDialog = dialog
        dialog.show()

        // Override positive click so validation/mismatch errors keep the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            dialogBinding.tvPinDialogError.visibility = View.GONE
            val pin = dialogBinding.etPin.text?.toString().orEmpty()
            val confirmPin = dialogBinding.etConfirmPin.text?.toString().orEmpty()
            viewModel.enablePasscodeLock(pin, confirmPin)
        }
    }

    private fun showDisablePasscodeDialog() {
        if (!isAdded || pinDialog?.isShowing == true) return
        val dialogBinding = DialogPasscodePinBinding.inflate(layoutInflater)
        pinDialogBinding = dialogBinding
        dialogBinding.tvPinDialogMessage.visibility = View.VISIBLE
        dialogBinding.tilConfirmPin.visibility = View.GONE

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.pin_dialog_disable_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel) { _, _ -> dismissPinDialog() }
            .setPositiveButton(R.string.pin_dialog_disable_positive, null)
            .setOnCancelListener { dismissPinDialog() }
            .create()
        pinDialog = dialog
        dialog.show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            dialogBinding.tvPinDialogError.visibility = View.GONE
            val currentPin = dialogBinding.etPin.text?.toString().orEmpty()
            viewModel.disablePasscodeLock(currentPin)
        }
    }

    private fun dismissPinDialog() {
        pinDialog?.dismiss()
        pinDialog = null
        pinDialogBinding = null
    }

    override fun onDestroyView() {
        dismissRestoreDialog()
        dismissPinDialog()
        dismissImportDialog()
        anomalyRowBindings.clear()
        super.onDestroyView()
        _binding = null
    }

    private enum class ExportAction { SHARE, SAVE }

    companion object {
        private const val LOG_TAG = "SettingsFragment"
        private const val TAG_DATE_RANGE_PICKER = "EXPORT_DATE_RANGE"
        private const val DEFAULT_CANDIDATE_NAME = "backup"
        private const val DEFAULT_IMPORT_NAME = "import"
        private const val MIME_TYPE_SQLITE = "application/vnd.sqlite3"

        /**
         * CSV/JSON history files are often reported as `text/plain` or
         * `application/octet-stream` by providers, so the filter accepts the
         * broad set (story 5.1 AC #1).
         */
        private val IMPORT_MIME_TYPES = arrayOf(
            "text/csv",
            "text/comma-separated-values",
            "application/csv",
            "application/json",
            "text/plain",
            "application/octet-stream"
        )

        /**
         * Many providers report `.db` files as `application/octet-stream`, so the
         * filter accepts the SQLite types as well (Dev Notes: MIME type).
         */
        private val BACKUP_MIME_TYPES = arrayOf(
            "application/vnd.sqlite3",
            "application/x-sqlite3",
            "application/octet-stream"
        )
    }
}
