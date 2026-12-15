package com.example.mynotes.presentation.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.mynotes.R
import com.example.mynotes.databinding.DialogHistoricalImportBinding
import com.example.mynotes.databinding.FragmentSettingsBinding
import com.example.mynotes.databinding.ItemSettingsAnomalyCycleBinding
import com.example.mynotes.domain.model.BackupErrorReason
import com.example.mynotes.domain.model.ExportFormat
import com.example.mynotes.domain.model.ExportPayload
import com.example.mynotes.domain.model.HistoricalImportError
import com.example.mynotes.domain.model.ImportConflictStrategy
import com.example.mynotes.domain.repository.LogExportPort
import com.example.mynotes.domain.repository.OutputFile
import com.example.mynotes.domain.repository.PickedFile
import com.example.mynotes.presentation.navigation.WarmResumeLockGate
import com.example.mynotes.presentation.ui.settings.model.BackupState
import com.example.mynotes.presentation.ui.settings.model.CycleSettingsUiState
import com.example.mynotes.presentation.ui.settings.model.DateRange
import com.example.mynotes.presentation.ui.settings.model.ExportState
import com.example.mynotes.presentation.ui.settings.model.HistoricalImportState
import com.example.mynotes.presentation.ui.settings.model.RestoreState
import com.example.mynotes.presentation.viewmodel.DataPortabilityViewModel
import com.example.mynotes.presentation.viewmodel.SettingsViewModel
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.IOException
import java.io.OutputStream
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
 * section plus the historical import card.
 *
 * The Fragment performs only View duties: it launches the Intents and wraps
 * each picked SAF `Uri` into an [OutputFile] / [PickedFile] fun-interface at
 * the launcher-callback boundary. All file IO, state transitions and temp-file
 * cleanup live in [DataPortabilityViewModel]; the `Uri` itself never leaves
 * this class (AD-1).
 */
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val settingsViewModel: SettingsViewModel by viewModel()
    private val portabilityViewModel: DataPortabilityViewModel by viewModel()
    private val warmResumeLockGate: WarmResumeLockGate by inject()

    /** Which export destination the user asked for. */
    private var pendingAction: ExportAction? = null

    /** Transient export payload held while the SAF document picker is open. */
    private var pendingSavePayload: ExportPayload? = null

    /** Set when the user asked for a backup; the [BackupState.Ready] observer launches the picker exactly once. */
    private var pendingBackupPrepare: Boolean = false

    /** Set when the backup destination was picked; the [BackupState.Saved] observer announces success exactly once. */
    private var pendingBackupSavedFeedback: Boolean = false

    /**
     * Previously observed portability states, so TalkBack announcements fire
     * once per transition into `Invalid`/`Error` and a rotation re-dispatch of
     * the retained state stays silent.
     */
    private var lastRestoreState: RestoreState? = null
    private var lastBackupState: BackupState? = null

    /**
     * The currently shown backup/restore dialog. Kept so a re-dispatch of the
     * retained restore state cannot stack a second dialog on top.
     */
    private var restoreDialog: AlertDialog? = null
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
            val payload = pendingSavePayload
            pendingSavePayload = null
            if (result.resultCode != Activity.RESULT_OK) {
                // The user cancelled — nothing is written and no error is shown.
                return@registerForActivityResult
            }
            val uri = result.data?.data
            if (uri == null || payload == null) {
                showMessage(getString(R.string.export_error_save_failed))
                return@registerForActivityResult
            }
            // The ViewModel owns the write (REQ-02); the Uri stops here.
            val resolver = requireContext().contentResolver
            portabilityViewModel.saveExportTo(
                OutputFile {
                    resolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Could not open the selected document for writing")
                },
                payload
            )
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
            val candidateName = resolveDisplayName(uri) ?: DEFAULT_CANDIDATE_NAME
            val resolver = requireContext().contentResolver
            portabilityViewModel.onRestorePicked(
                PickedFile {
                    resolver.openInputStream(uri)
                        ?: throw IOException("Could not open the selected backup file")
                },
                candidateName
            )
        }

    /** The system open-document picker for a historical import file (story 5.1). */
    private val openImportDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            // A cancelled picker returns silently: zero DB writes, no error shown.
            if (uri == null) return@registerForActivityResult
            val displayName = resolveDisplayName(uri) ?: DEFAULT_IMPORT_NAME
            val resolver = requireContext().contentResolver
            portabilityViewModel.onImportFilePicked(
                PickedFile {
                    resolver.openInputStream(uri)
                        ?: throw IOException("Could not open the selected import file")
                },
                displayName
            )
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

        binding.toggleFormat.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            portabilityViewModel.setFormat(
                if (checkedId == R.id.btn_format_txt) ExportFormat.TXT else ExportFormat.CSV
            )
        }

        binding.btnDateRange.setOnClickListener { showDateRangePicker() }

        binding.btnExportShare.setOnClickListener {
            pendingAction = ExportAction.SHARE
            portabilityViewModel.export()
        }

        binding.btnExportSave.setOnClickListener {
            pendingAction = ExportAction.SAVE
            portabilityViewModel.export()
        }

        binding.btnSettingsLogout.setOnClickListener {
            settingsViewModel.logout()
            binding.root.announceForAccessibility(getString(R.string.a11y_app_locked))
            if (findNavController().currentDestination?.id == R.id.settingsFragment) {
                findNavController().navigate(R.id.action_settingsFragment_to_passcodeAuthFragment)
            }
        }

        settingsViewModel.uiState.observe(viewLifecycleOwner) { state ->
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

        // Revert visual switch position until enrollment check / BiometricPrompt confirms.
        binding.switchPasscodeLock.setOnCheckedChangeListener { _, _ ->
            if (suppressSwitchListener) return@setOnCheckedChangeListener
            val currentlyEnabled = settingsViewModel.uiState.value?.isPasscodeLockEnabled == true
            suppressSwitchListener = true
            binding.switchPasscodeLock.isChecked = currentlyEnabled
            suppressSwitchListener = false
            if (currentlyEnabled) {
                confirmDisableAppLock()
            } else {
                enableAppLock()
            }
        }

        portabilityViewModel.format.observe(viewLifecycleOwner) { format ->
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

        portabilityViewModel.dateRange.observe(viewLifecycleOwner) { range ->
            val label = formatRange(range)
            binding.btnDateRange.text = label
            binding.btnDateRange.contentDescription =
                getString(R.string.a11y_export_date_range, label)
        }

        binding.etBaselineCycleLength.doAfterTextChanged { editable ->
            if (suppressBaselineTextWatchers) return@doAfterTextChanged
            settingsViewModel.onBaselineCycleLengthChanged(editable?.toString().orEmpty())
        }

        binding.etBaselinePeriodDuration.doAfterTextChanged { editable ->
            if (suppressBaselineTextWatchers) return@doAfterTextChanged
            settingsViewModel.onBaselinePeriodDurationChanged(editable?.toString().orEmpty())
        }

        settingsViewModel.cycleSettingsState.observe(viewLifecycleOwner) { state ->
            renderCycleSettings(state)
        }

        portabilityViewModel.exportState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is ExportState.Ready -> handleReady(state.payload)
                is ExportState.ShareReady -> shareExport(state)
                is ExportState.Saved -> showSuccess(state.payload)
                is ExportState.Empty -> showMessage(getString(R.string.export_empty))
                is ExportState.Error -> showMessage(mapErrorMessage(state.message))
                ExportState.Idle -> Unit
            }
            // Clear the state so a rotation does not re-trigger the Intent.
            // Guarded on `Idle`: LiveData re-dispatches when a value is set from
            // inside an observer, so clearing unconditionally would loop forever.
            if (state !is ExportState.Idle) {
                portabilityViewModel.clearExportState()
            }
        }

        binding.btnBackupDatabase.setOnClickListener {
            pendingBackupPrepare = true
            portabilityViewModel.prepareBackup()
        }
        binding.btnRestoreDatabase.setOnClickListener { launchRestorePicker() }

        // The Backup & Restore card renders errors inline (UX-DR10): both state
        // flows delegate to a single renderer so a retained BackupState.Error or
        // RestoreState.Invalid/Error survives screen rotation without clobbering
        // the shared error TextView.
        portabilityViewModel.backupState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is BackupState.Ready -> {
                    // Launch the picker exactly once per prepare request: a
                    // rotation re-dispatches the retained Ready state while the
                    // system picker is still foregrounded.
                    if (pendingBackupPrepare) {
                        pendingBackupPrepare = false
                        launchBackupPicker(state.fileName)
                    } else {
                        // The Fragment was recreated between the backup tap and
                        // the Ready emission: nobody will pick a destination, so
                        // delete the stranded cached backup and return to Idle
                        // (the user taps Backup again to retry).
                        portabilityViewModel.cancelBackup()
                    }
                }
                is BackupState.Saved -> {
                    if (pendingBackupSavedFeedback) {
                        pendingBackupSavedFeedback = false
                        showBackupSuccess(state.fileName)
                    }
                }
                is BackupState.Error -> {
                    // Announce once per transition into Error; the inline danger
                    // error itself is rendered by renderBackupRestoreError() from
                    // the retained state (survives rotation).
                    if (lastBackupState !is BackupState.Error) {
                        announceBackupRestoreError(R.string.backup_error_failed)
                    }
                }
                else -> Unit
            }
            lastBackupState = state
            renderBackupRestoreError()
        }

        // The dialog states are rendered from the retained state so a rotation
        // re-shows the prompt instead of stranding the user with a staged
        // restore; any non-dialog state (including Invalid/Error) dismisses an
        // open restore dialog before rendering the inline danger error (AC #5).
        portabilityViewModel.restoreState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is RestoreState.ConfirmRequired -> showRestoreConfirmDialog(state.candidateName)
                RestoreState.Staged -> showRestartDialog()
                is RestoreState.Invalid -> {
                    // The inline danger error is rendered by
                    // renderBackupRestoreError() from the retained state; only
                    // the TalkBack announcement happens here — once per
                    // transition into Invalid, so a rotation re-dispatch of the
                    // retained Invalid state stays silent (no duplicate noise).
                    if (lastRestoreState !is RestoreState.Invalid) {
                        showRestoreError(state.reason)
                    }
                }
                else -> dismissRestoreDialog()
            }
            lastRestoreState = state
            renderBackupRestoreError()
        }

        binding.btnImportHistoricalData.setOnClickListener { launchImportPicker() }

        // ConfirmRequired is rendered from the retained state, so a rotation
        // re-shows the summary dialog with the chosen strategy intact.
        portabilityViewModel.importState.observe(viewLifecycleOwner) { state ->
            renderImportState(state)
        }
    }

    override fun onResume() {
        super.onResume()
        // The profile may have changed while the screen was in the background.
        settingsViewModel.refreshProfile()
        // Periods logged on the Calendar tab must appear here immediately.
        settingsViewModel.refreshCycleSettings()
    }

    // --- Export --------------------------------------------------------------------

    private fun handleReady(payload: ExportPayload) {
        when (pendingAction) {
            ExportAction.SHARE -> portabilityViewModel.prepareExportShare(payload)
            ExportAction.SAVE -> startSaveToFile(payload)
            null -> Unit
        }
        pendingAction = null
    }

    /**
     * The ViewModel has written the export into the app cache; the file is
     * handed to the Android Sharesheet as a `content://` URI. A `file://` URI
     * would throw `FileUriExposedException`.
     */
    private fun shareExport(state: ExportState.ShareReady) {
        val payload = state.payload
        try {
            val uri = FileProvider.getUriForFile(
                requireContext(),
                LogExportPort.FILE_PROVIDER_AUTHORITY,
                state.file
            )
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
            showMessage(getString(R.string.export_error_failed))
        }
    }

    /**
     * Opens the system document picker. Nothing is written until the user has
     * confirmed a destination.
     */
    private fun startSaveToFile(payload: ExportPayload) {
        pendingSavePayload = payload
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
            pendingSavePayload = null
            showMessage(getString(R.string.export_error_failed))
        }
    }

    // --- Backup & restore ------------------------------------------------------------

    private fun launchBackupPicker(fileName: String) {
        try {
            warmResumeLockGate.markExternalPickerLaunched()
            createBackupDocumentLauncher.launch(fileName)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(LOG_TAG, "Failed to launch the backup document picker [fileName=$fileName]", e)
            portabilityViewModel.onBackupFailed(BackupErrorReason.IO_ERROR)
            // The inline error is rendered by the backupState observer from the
            // retained Error state (survives rotation); announce for TalkBack.
            announceBackupRestoreError(R.string.backup_error_failed)
        }
    }

    /**
     * Called when the create-document picker returns. `Ready(fileName)` — not a
     * Fragment field — is the source of the deterministic cache path, so a
     * rotation cannot lose the prepared backup; the ViewModel performs the
     * write and the cache cleanup.
     */
    private fun handleBackupDestination(uri: Uri?) {
        if (uri == null) {
            // The user cancelled: the ViewModel deletes the cache artifact and
            // shows no error.
            portabilityViewModel.cancelBackup()
            return
        }
        pendingBackupSavedFeedback = true
        val resolver = requireContext().contentResolver
        portabilityViewModel.onBackupDestinationChosen(
            object : OutputFile {
                override fun open(): OutputStream =
                    resolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Could not open the selected document for writing")

                override fun delete() {
                    // AC #10: drop a half-written backup from the user's chosen
                    // location. Best effort — some providers refuse it; must
                    // never mask the original write error.
                    try {
                        DocumentsContract.deleteDocument(resolver, uri)
                    } catch (_: Exception) {
                    }
                }
            }
        )
    }

    private fun launchRestorePicker() {
        if (portabilityViewModel.backupState.value is BackupState.Error) {
            portabilityViewModel.cancelBackup()
        }
        try {
            warmResumeLockGate.markExternalPickerLaunched()
            openBackupDocumentLauncher.launch(BACKUP_MIME_TYPES)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(LOG_TAG, "Failed to launch the restore file picker", e)
            portabilityViewModel.onRestoreFailed(BackupErrorReason.IO_ERROR)
            announceBackupRestoreError(R.string.restore_error_failed)
        }
    }

    private fun showRestoreConfirmDialog(candidateName: String) {
        if (restoreDialog?.isShowing == true) return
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
            portabilityViewModel.confirmRestore()
        }
    }

    private fun showRestartDialog() {
        if (restoreDialog?.isShowing == true) return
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
            // The staged `filesDir/pending_restore/` file must survive the kill —
            // it is what `PendingRestoreApplier` consumes after the restart. Do
            // not touch it here.
            Process.killProcess(Process.myPid())
        }
    }

    /** Cancelling either dialog discards the staged restore and cached candidate. */
    private fun abortRestore() {
        portabilityViewModel.cancelRestore()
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
        // The inline danger error is rendered by the restoreState observer from
        // the retained Invalid/Error state (survives rotation, AC #5); only the
        // TalkBack announcement happens here — no duplicate Snackbar noise.
        binding.root.announceForAccessibility(
            getString(R.string.a11y_restore_invalid, getString(restoreErrorString(reason)))
        )
    }

    private fun announceBackupRestoreError(messageResId: Int) {
        binding.root.announceForAccessibility(getString(messageResId))
    }

    /**
     * Derives the Backup & Restore card's inline `@color/danger` error from
     * both retained states so a rotation never lets an idle peer observer hide
     * an active error.
     */
    private fun renderBackupRestoreError() {
        val errorMessage = when (val restore = portabilityViewModel.restoreState.value) {
            is RestoreState.Invalid -> getString(restoreErrorString(restore.reason))
            is RestoreState.Error -> getString(restoreErrorString(restore.reason))
            else -> when (portabilityViewModel.backupState.value) {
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
        binding.tvBackupRestoreError.text = message
        binding.tvBackupRestoreError.visibility = View.VISIBLE
    }

    private fun hideBackupRestoreError() {
        binding.tvBackupRestoreError.visibility = View.GONE
    }

    private fun showBackupSuccess(fileName: String) {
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
        try {
            warmResumeLockGate.markExternalPickerLaunched()
            openImportDocumentLauncher.launch(IMPORT_MIME_TYPES)
        } catch (e: Exception) {
            warmResumeLockGate.clearExternalPickerExemption()
            Log.e(LOG_TAG, "Failed to launch the import file picker", e)
            showMessage(getString(R.string.import_error_io))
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
                // The commit moved the import into `daily_entries`/`period_logs`;
                // the Cycle & Rhythm card (SettingsViewModel) re-reads immediately
                // so predictions and anomaly toggles reflect the import.
                settingsViewModel.refreshCycleSettings()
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
                portabilityViewModel.clearImportState()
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
            portabilityViewModel.selectImportConflictStrategy(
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
            .setNegativeButton(R.string.action_cancel) { _, _ -> portabilityViewModel.cancelHistoricalImport() }
            .setPositiveButton(R.string.import_dialog_confirm, null)
            .setOnCancelListener { portabilityViewModel.cancelHistoricalImport() }
            .create()
        importDialog = dialog
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            portabilityViewModel.confirmHistoricalImport()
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
        val range = portabilityViewModel.dateRange.value ?: return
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
            portabilityViewModel.setDateRange(from, to)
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
                settingsViewModel.setAnomalyIncluded(item.startDate, isChecked)
            }
        }
    }

    // --- Feedback ------------------------------------------------------------------

    private fun showSuccess(payload: ExportPayload) {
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

    private fun showMessage(message: String) {
        binding.root.announceForAccessibility(message)
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun mapErrorMessage(message: String): String = when (message) {
        DataPortabilityViewModel.ERROR_NO_ACTIVE_PROFILE -> getString(R.string.export_error_profile)
        DataPortabilityViewModel.ERROR_EXPORT_SAVE_FAILED -> getString(R.string.export_error_save_failed)
        else -> getString(R.string.export_error_failed)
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

    private fun enableAppLock() {
        val biometricManager = BiometricManager.from(requireContext())
        if (biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS) {
            settingsViewModel.setAppLockEnabled(true)
            Snackbar.make(binding.root, getString(R.string.settings_passcode_enabled), Snackbar.LENGTH_LONG).show()
        } else {
            Snackbar.make(binding.root, getString(R.string.settings_passcode_no_device_lock), Snackbar.LENGTH_LONG).show()
        }
    }

    private fun confirmDisableAppLock() {
        val biometricManager = BiometricManager.from(requireContext())
        if (biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS) != BiometricManager.BIOMETRIC_SUCCESS) {
            settingsViewModel.setAppLockEnabled(false)
            Snackbar.make(binding.root, getString(R.string.settings_passcode_disabled), Snackbar.LENGTH_LONG).show()
            return
        }

        warmResumeLockGate.markExternalPickerLaunched()
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(requireContext()),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    warmResumeLockGate.clearExternalPickerExemption()
                    settingsViewModel.setAppLockEnabled(false)
                    if (_binding != null) {
                        Snackbar.make(binding.root, getString(R.string.settings_passcode_disabled), Snackbar.LENGTH_LONG).show()
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    warmResumeLockGate.clearExternalPickerExemption()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.settings_biometric_disable_title))
            .setSubtitle(getString(R.string.settings_biometric_disable_subtitle))
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()
        prompt.authenticate(promptInfo)
    }

    override fun onDestroyView() {
        dismissRestoreDialog()
        dismissImportDialog()
        anomalyRowBindings.clear()
        super.onDestroyView()
        _binding = null
    }

    private enum class ExportAction { SHARE, SAVE }

    companion object {
        private const val LOG_TAG = "SettingsFragment"
        private const val ALLOWED_AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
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
