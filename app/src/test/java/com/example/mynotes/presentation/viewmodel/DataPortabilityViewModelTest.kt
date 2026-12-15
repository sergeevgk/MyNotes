package com.example.mynotes.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.mynotes.domain.model.BackupErrorReason
import com.example.mynotes.domain.model.BackupValidation
import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.DailyGoal
import com.example.mynotes.domain.model.ExportFormat
import com.example.mynotes.domain.model.ExportPayload
import com.example.mynotes.domain.model.Food
import com.example.mynotes.domain.model.FoodEntryInput
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.model.HistoricalImportError
import com.example.mynotes.domain.model.HistoricalImportParseResult
import com.example.mynotes.domain.model.ImportConflictStrategy
import com.example.mynotes.domain.model.MealEntry
import com.example.mynotes.domain.model.PeriodLog
import com.example.mynotes.domain.model.ParsedHistoricalImport
import com.example.mynotes.domain.model.UserProfile
import com.example.mynotes.domain.model.WaterLog
import com.example.mynotes.domain.repository.CyclePreferencesStore
import com.example.mynotes.domain.repository.DailyEntryRepository
import com.example.mynotes.domain.repository.DatabaseBackupPort
import com.example.mynotes.domain.repository.HistoricalDataParser
import com.example.mynotes.domain.repository.HistoricalImportPort
import com.example.mynotes.domain.repository.LogExportPort
import com.example.mynotes.domain.repository.MealRepository
import com.example.mynotes.domain.repository.OutputFile
import com.example.mynotes.domain.repository.PeriodRepository
import com.example.mynotes.domain.repository.PickedFile
import com.example.mynotes.domain.repository.SessionRepository
import com.example.mynotes.domain.repository.WaterRepository
import com.example.mynotes.domain.usecase.BackupDatabaseUseCase
import com.example.mynotes.domain.usecase.CommitHistoricalImportUseCase
import com.example.mynotes.domain.usecase.ExportLogsUseCase
import com.example.mynotes.domain.usecase.FakeAuthUserRepository
import com.example.mynotes.domain.usecase.PredictCyclesUseCase
import com.example.mynotes.domain.usecase.PreviewHistoricalImportUseCase
import com.example.mynotes.presentation.ui.settings.model.BackupState
import com.example.mynotes.presentation.ui.settings.model.ExportState
import com.example.mynotes.presentation.ui.settings.model.HistoricalImportState
import com.example.mynotes.presentation.ui.settings.model.RestoreState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference

/**
 * JVM coverage of the four `DataPortabilityViewModel` state machines
 * (E08-REQ-04) through in-memory port fakes: every row of the plan's I/O &
 * Edge-Case Matrix — backup save/cancel/fail+cleanup, restore
 * validate/stage/abort/invalid, import preview/apply/error/cancel and export
 * save/share/error.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DataPortabilityViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var fakeMealRepository: FakeMealRepository
    private lateinit var fakeWaterRepository: FakeWaterRepository
    private lateinit var exportLogsUseCase: ExportLogsUseCase
    private lateinit var fakeBackupPort: FakeBackupPort
    private lateinit var fakeImportPort: FakeImportPort
    private lateinit var fakeExportPort: FakeExportPort
    private lateinit var fakePeriodRepository: FakePeriodRepository
    private lateinit var fakeDailyEntryRepository: FakeDailyEntryRepository
    private lateinit var importParserStub: FakeHistoricalDataParser
    private lateinit var fakeCyclePreferencesStore: FakeCyclePreferencesStore
    private lateinit var viewModel: DataPortabilityViewModel

    private lateinit var tempDir: File
    private lateinit var testUser: UserProfile

    private val from = LocalDate.of(2026, 10, 1)
    private val to = LocalDate.of(2026, 10, 21)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempDir = java.nio.file.Files.createTempDirectory("dpvm_test").toFile()
        fakeSessionRepository = FakeSessionRepository()
        fakeMealRepository = FakeMealRepository()
        fakeWaterRepository = FakeWaterRepository()
        fakeBackupPort = FakeBackupPort(tempDir)
        fakeImportPort = FakeImportPort()
        fakeExportPort = FakeExportPort(tempDir)
        fakePeriodRepository = FakePeriodRepository()
        fakeDailyEntryRepository = FakeDailyEntryRepository(fakePeriodRepository)
        importParserStub = FakeHistoricalDataParser()
        fakeCyclePreferencesStore = FakeCyclePreferencesStore()

        val fakeUserRepository = FakeAuthUserRepository()
        testUser = fakeUserRepository.createProfile("Georgii", "", DailyGoal())
        fakeSessionRepository.setActiveProfile(testUser, rememberDevice = true)

        exportLogsUseCase = ExportLogsUseCase(fakeMealRepository, fakeWaterRepository)
        val predictCyclesUseCase = PredictCyclesUseCase(fakePeriodRepository, fakeCyclePreferencesStore)
        val previewUseCase = PreviewHistoricalImportUseCase(
            importParserStub, fakeDailyEntryRepository, fakePeriodRepository, predictCyclesUseCase
        )
        val commitUseCase = CommitHistoricalImportUseCase(
            fakeDailyEntryRepository, predictCyclesUseCase
        )
        viewModel = DataPortabilityViewModel(
            exportLogsUseCase = exportLogsUseCase,
            sessionRepository = fakeSessionRepository,
            backupDatabaseUseCase = BackupDatabaseUseCase(),
            backupPort = fakeBackupPort,
            importPort = fakeImportPort,
            exportPort = fakeExportPort,
            previewHistoricalImportUseCase = previewUseCase,
            commitHistoricalImportUseCase = commitUseCase,
            ioDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        Dispatchers.resetMain()
    }

    // --- Export: build -----------------------------------------------------------------

    @Test
    fun export_validRange_returnsReadyWithPayload() {
        fakeMealRepository.entries = listOf(meal("m1", "2026-10-04", "08:00"))
        viewModel.setDateRange(from, to)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Ready)
        val payload = (state as ExportState.Ready).payload
        assertEquals(1, payload.rowCount)
        assertEquals(ExportFormat.CSV, payload.format)
        assertEquals("mynotes_logs_2026-10-01_2026-10-21.csv", payload.fileName)
    }

    @Test
    fun export_zeroRows_returnsEmpty() {
        viewModel.setDateRange(from, to)

        viewModel.export()

        assertEquals(ExportState.Empty, viewModel.exportState.value)
    }

    @Test
    fun export_noActiveProfile_returnsErrorAndDoesNotUseTheRepository() {
        fakeSessionRepository.clearSession()
        viewModel.setDateRange(from, to)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Error)
        assertEquals(
            DataPortabilityViewModel.ERROR_NO_ACTIVE_PROFILE,
            (state as ExportState.Error).message
        )
        assertEquals(0, fakeMealRepository.getMealEntriesCallCount)
    }

    @Test
    fun export_repositoryThrowsUnexpectedException_returnsErrorInsteadOfCrashing() {
        fakeMealRepository.failureToThrow = IllegalStateException("Disk I/O error")
        viewModel.setDateRange(from, to)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Error)
        assertEquals(
            DataPortabilityViewModel.ERROR_EXPORT_FAILED,
            (state as ExportState.Error).message
        )
    }

    @Test
    fun export_defaultsToFirstDayOfMonthUntilToday() {
        val range = viewModel.dateRange.value
        assertNotNull(range)
        val today = LocalDate.now()
        assertEquals(today.withDayOfMonth(1), range!!.from)
        assertEquals(today, range.to)
    }

    @Test
    fun setFormat_andSetDateRange_areRetainedForTheNextExport() {
        viewModel.setFormat(ExportFormat.TXT)
        viewModel.setDateRange(from, to)

        fakeMealRepository.entries = listOf(meal("m1", "2026-10-04", "08:00"))
        viewModel.export()

        val payload = (viewModel.exportState.value as ExportState.Ready).payload
        assertEquals(ExportFormat.TXT, payload.format)
        assertEquals("mynotes_logs_2026-10-01_2026-10-21.txt", payload.fileName)
    }

    @Test
    fun clearExportState_resetsToIdle() {
        fakeMealRepository.entries = listOf(meal("m1", "2026-10-04", "08:00"))
        viewModel.setDateRange(from, to)
        viewModel.export()
        assertTrue(viewModel.exportState.value is ExportState.Ready)

        viewModel.clearExportState()

        assertEquals(ExportState.Idle, viewModel.exportState.value)
    }

    @Test
    fun exportState_observerThatClearsAfterHandling_terminates() {
        // LiveData re-dispatches when a value is set from inside an observer.
        // The Fragment clears the state after handling an event but never while
        // the state is Idle — this test proves the pattern terminates instead of
        // looping forever.
        fakeMealRepository.entries = listOf(meal("m1", "2026-10-04", "08:00"))
        viewModel.setDateRange(from, to)

        var notifications = 0
        viewModel.exportState.observeForever { state ->
            notifications++
            assertTrue("Observer ran more than 10 times — dispatch loop", notifications <= 10)
            if (state !is ExportState.Idle) {
                viewModel.clearExportState()
            }
        }

        viewModel.export()

        // One Idle delivery on registration, one Ready delivery, one
        // re-dispatch of Idle — then it settles.
        assertEquals(3, notifications)
        assertEquals(ExportState.Idle, viewModel.exportState.value)
    }

    // --- Export: save & share ------------------------------------------------------------

    @Test
    fun saveExportTo_writesPayloadToDestinationAndEmitsSaved() = runTest(testDispatcher) {
        val captured = ByteArrayOutputStream()
        val payload = ExportPayload("logs.csv", "row1\nrow2\n", 2, ExportFormat.CSV)

        viewModel.saveExportTo(OutputFile { captured }, payload)
        advanceUntilIdle()

        assertEquals(ExportState.Saved(payload), viewModel.exportState.value)
        assertEquals("row1\nrow2\n", captured.toString())
    }

    @Test
    fun saveExportTo_destinationThrows_emitsError() = runTest(testDispatcher) {
        fakeExportPort.writeToUriFailure = IllegalStateException("SAF provider gone")
        val payload = ExportPayload("logs.csv", "row1\n", 1, ExportFormat.CSV)

        viewModel.saveExportTo(OutputFile { ByteArrayOutputStream() }, payload)
        advanceUntilIdle()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Error)
        assertEquals(
            DataPortabilityViewModel.ERROR_EXPORT_SAVE_FAILED,
            (state as ExportState.Error).message
        )
    }

    @Test
    fun prepareExportShare_writesCacheFileAndEmitsShareReady() = runTest(testDispatcher) {
        val payload = ExportPayload("logs.csv", "row1\n", 1, ExportFormat.CSV)

        viewModel.prepareExportShare(payload)
        advanceUntilIdle()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.ShareReady)
        assertEquals(payload, (state as ExportState.ShareReady).payload)
        assertEquals("row1\n", state.file.readText())
        assertEquals(payload.fileName, state.file.name)
    }

    @Test
    fun prepareExportShare_cacheWriteFails_emitsError() = runTest(testDispatcher) {
        fakeExportPort.writeToCacheFailure = IllegalStateException("cache dir unavailable")

        viewModel.prepareExportShare(ExportPayload("logs.csv", "row1\n", 1, ExportFormat.CSV))
        advanceUntilIdle()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Error)
        assertEquals(
            DataPortabilityViewModel.ERROR_EXPORT_FAILED,
            (state as ExportState.Error).message
        )
    }

    // --- Backup ----------------------------------------------------------------------

    @Test
    fun backupFileName_usesTheDeviceLocalDateAndIsoFormat() {
        assertEquals(
            "mynotes_backup_2026-10-21.db",
            viewModel.backupFileName(LocalDate.of(2026, 10, 21))
        )
    }

    @Test
    fun backupFileName_defaultsToToday() {
        assertEquals(
            "mynotes_backup_${LocalDate.now()}.db",
            viewModel.backupFileName()
        )
    }

    @Test
    fun prepareBackup_materialisesCachedBackupAndEmitsReady() = runTest(testDispatcher) {
        viewModel.prepareBackup()
        advanceUntilIdle()

        val state = viewModel.backupState.value
        assertTrue(state is BackupState.Ready)
        assertTrue(fakeBackupPort.cachedBackups.containsKey((state as BackupState.Ready).fileName))
    }

    @Test
    fun prepareBackup_createFails_emitsErrorAndDeletesCachedBackup() = runTest(testDispatcher) {
        fakeBackupPort.createFailure = IllegalStateException("live database missing")

        viewModel.prepareBackup()
        advanceUntilIdle()

        assertEquals(BackupErrorReason.IO_ERROR, (viewModel.backupState.value as BackupState.Error).reason)
        assertTrue(fakeBackupPort.cachedBackups.isEmpty())
    }

    @Test
    fun onBackupDestinationChosen_writesBackupDeletesCacheAndEmitsSaved() = runTest(testDispatcher) {
        viewModel.prepareBackup()
        advanceUntilIdle()
        val ready = viewModel.backupState.value as BackupState.Ready
        val destination = ByteArrayOutputStream()

        viewModel.onBackupDestinationChosen(OutputFile { destination })
        advanceUntilIdle()

        assertEquals(BackupState.Saved(ready.fileName), viewModel.backupState.value)
        assertEquals("backup", destination.toString())
        // The cached backup is deleted after the successful write.
        assertTrue(fakeBackupPort.cachedBackups.isEmpty())
    }

    @Test
    fun onBackupDestinationChosen_writeFails_emitsErrorAndDeletesCachedBackup() =
        runTest(testDispatcher) {
            viewModel.prepareBackup()
            advanceUntilIdle()
            fakeBackupPort.writeFailure = IllegalStateException("destination unwritable")
            val ready = viewModel.backupState.value as BackupState.Ready

            viewModel.onBackupDestinationChosen(OutputFile { ByteArrayOutputStream() })
            advanceUntilIdle()

            val state = viewModel.backupState.value
            assertTrue(state is BackupState.Error)
            assertEquals(BackupErrorReason.IO_ERROR, (state as BackupState.Error).reason)
            assertTrue(fakeBackupPort.cachedBackups.isEmpty())
        }

    @Test
    fun cancelBackup_deletesCachedBackupAndReturnsToIdle() = runTest(testDispatcher) {
        viewModel.prepareBackup()
        advanceUntilIdle()

        viewModel.cancelBackup()
        advanceUntilIdle()

        assertEquals(BackupState.Idle, viewModel.backupState.value)
        assertTrue(fakeBackupPort.cachedBackups.isEmpty())
    }

    @Test
    fun onBackupFailed_deletesCachedBackupAndEmitsError() = runTest(testDispatcher) {
        viewModel.prepareBackup()
        advanceUntilIdle()

        viewModel.onBackupFailed(BackupErrorReason.IO_ERROR)
        advanceUntilIdle()

        val state = viewModel.backupState.value
        assertTrue(state is BackupState.Error)
        assertEquals(BackupErrorReason.IO_ERROR, (state as BackupState.Error).reason)
        assertTrue(fakeBackupPort.cachedBackups.isEmpty())
    }

    // --- Restore ---------------------------------------------------------------------

    @Test
    fun onRestorePicked_validCandidate_emitsConfirmRequiredWithDisplayName() =
        runTest(testDispatcher) {
            fakeBackupPort.validation = BackupValidation.Valid

            viewModel.onRestorePicked(pickedFile("data"), "backup.db")
            advanceUntilIdle()

            assertEquals(
                RestoreState.ConfirmRequired("backup.db"),
                viewModel.restoreState.value
            )
            // A valid candidate is retained for staging, not deleted.
            assertEquals(0, fakeBackupPort.deleteCachedCandidateCount)
        }

    @Test
    fun onRestorePicked_invalidCandidate_emitsInvalidAndDeletesCandidate() =
        runTest(testDispatcher) {
            fakeBackupPort.validation = BackupValidation.Invalid(BackupErrorReason.SCHEMA_MISMATCH)

            viewModel.onRestorePicked(pickedFile("data"), "backup.db")
            advanceUntilIdle()

            assertEquals(
                RestoreState.Invalid(BackupErrorReason.SCHEMA_MISMATCH),
                viewModel.restoreState.value
            )
            // The adapter deletes an invalid candidate; the VM must not either.
            assertEquals(1, fakeBackupPort.deleteCachedCandidateCount)
            assertEquals(0, fakeBackupPort.discardStagedRestoreCount)
        }

    @Test
    fun onRestorePicked_readThrows_emitsErrorAndDeletesCandidate() = runTest(testDispatcher) {
        fakeBackupPort.validateFailure = IllegalStateException("unreadable document")

        viewModel.onRestorePicked(pickedFile("data"), "backup.db")
        advanceUntilIdle()

        val state = viewModel.restoreState.value
        assertTrue(state is RestoreState.Error)
        assertEquals(BackupErrorReason.IO_ERROR, (state as RestoreState.Error).reason)
        assertEquals(1, fakeBackupPort.deleteCachedCandidateCount)
    }

    @Test
    fun confirmRestore_stagesCandidateDeletesItAndEmitsStaged() = runTest(testDispatcher) {
        fakeBackupPort.validation = BackupValidation.Valid
        viewModel.onRestorePicked(pickedFile("data"), "backup.db")
        advanceUntilIdle()

        viewModel.confirmRestore()
        advanceUntilIdle()

        assertEquals(RestoreState.Staged, viewModel.restoreState.value)
        assertEquals(1, fakeBackupPort.stageRestoreCount)
        assertEquals("candidate.db", fakeBackupPort.lastStagedCandidateName)
        assertEquals(1, fakeBackupPort.deleteCachedCandidateCount)
        assertEquals(0, fakeBackupPort.discardStagedRestoreCount)
    }

    @Test
    fun confirmRestore_stageFails_discardsStagedRestoreAndEmitsError() = runTest(testDispatcher) {
        fakeBackupPort.validation = BackupValidation.Valid
        viewModel.onRestorePicked(pickedFile("data"), "backup.db")
        advanceUntilIdle()
        fakeBackupPort.stageFailure = IllegalStateException("disk full")

        viewModel.confirmRestore()
        advanceUntilIdle()

        val state = viewModel.restoreState.value
        assertTrue(state is RestoreState.Error)
        assertEquals(BackupErrorReason.IO_ERROR, (state as RestoreState.Error).reason)
        assertEquals(1, fakeBackupPort.discardStagedRestoreCount)
    }

    @Test
    fun confirmRestore_ignoredWhenNotInConfirmState() = runTest(testDispatcher) {
        viewModel.confirmRestore()
        advanceUntilIdle()

        assertEquals(RestoreState.Idle, viewModel.restoreState.value)
        assertEquals(0, fakeBackupPort.stageRestoreCount)
    }

    @Test
    fun restoreDialogStates_areNotClearedByObservation() = runTest(testDispatcher) {
        // Regression guard for the "dialog lost on rotation" disaster: unlike the
        // export state, ConfirmRequired and Staged are only cleared by an explicit
        // user action, so re-attaching the observer re-shows the prompt.
        fakeBackupPort.validation = BackupValidation.Valid
        viewModel.onRestorePicked(pickedFile("data"), "backup.db")
        advanceUntilIdle()

        var observed: RestoreState? = null
        val observer = androidx.lifecycle.Observer<RestoreState> { observed = it }
        viewModel.restoreState.observeForever(observer)

        assertEquals(RestoreState.ConfirmRequired("backup.db"), observed)
        assertEquals(
            RestoreState.ConfirmRequired("backup.db"),
            viewModel.restoreState.value
        )

        viewModel.confirmRestore()
        advanceUntilIdle()

        assertEquals(RestoreState.Staged, observed)
        assertEquals(RestoreState.Staged, viewModel.restoreState.value)

        viewModel.restoreState.removeObserver(observer)
    }

    @Test
    fun cancelRestore_discardsStagedRestoreDeletesCandidateAndReturnsToIdle() =
        runTest(testDispatcher) {
            fakeBackupPort.validation = BackupValidation.Valid
            viewModel.onRestorePicked(pickedFile("data"), "backup.db")
            advanceUntilIdle()

            viewModel.cancelRestore()
            advanceUntilIdle()

            assertEquals(RestoreState.Idle, viewModel.restoreState.value)
            assertEquals(1, fakeBackupPort.discardStagedRestoreCount)
            assertEquals(1, fakeBackupPort.deleteCachedCandidateCount)
        }

    // --- Historical Data Import (story 5.1) ------------------------------------------

    private fun stubParsedImport(): ParsedHistoricalImport = ParsedHistoricalImport(
        dailyEntries = listOf(DailyEntry(date = LocalDate.of(2023, 1, 28), freeformNote = "note")),
        periodLogs = listOf(
            PeriodLog(
                date = LocalDate.of(2023, 1, 15),
                flowIntensity = FlowIntensity.MEDIUM,
                isConfirmed = true
            )
        )
    )

    @Test
    fun onImportFilePicked_validFile_emitsConfirmRequiredWithPreview() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())

        viewModel.onImportFilePicked(pickedFile("date,note"), "history.csv")
        advanceUntilIdle()

        val state = viewModel.importState.value
        assertTrue(state is HistoricalImportState.ConfirmRequired)
        val confirm = state as HistoricalImportState.ConfirmRequired
        assertEquals("history.csv", confirm.preview.fileName)
        assertEquals(1, confirm.preview.summary.noteCount)
        assertEquals(1, confirm.preview.summary.cycleCount)
        assertEquals(ImportConflictStrategy.MERGE_NON_EMPTY, confirm.selectedStrategy)
    }

    @Test
    fun onImportFilePicked_invalidDate_emitsErrorWithLineNumber() = runTest(testDispatcher) {
        importParserStub.next =
            HistoricalImportParseResult.Failure(HistoricalImportError.InvalidDateFormat(42))

        viewModel.onImportFilePicked(pickedFile("bad,row"), "history.csv")
        advanceUntilIdle()

        assertEquals(
            HistoricalImportState.Error(HistoricalImportError.InvalidDateFormat(42)),
            viewModel.importState.value
        )
        assertEquals(0, fakeDailyEntryRepository.applyCallCount)
    }

    @Test
    fun onImportFilePicked_readFails_emitsIoError() = runTest(testDispatcher) {
        fakeImportPort.readFailure = IllegalArgumentException("file exceeds the 10 MB limit")

        viewModel.onImportFilePicked(pickedFile("bad"), "history.csv")
        advanceUntilIdle()

        assertEquals(
            HistoricalImportState.Error(HistoricalImportError.IoError),
            viewModel.importState.value
        )
    }

    @Test
    fun onImportFilePicked_parseThrows_emitsIoErrorInsteadOfCrashing() = runTest(testDispatcher) {
        importParserStub.failureToThrow = IllegalStateException("parser exploded")

        viewModel.onImportFilePicked(pickedFile("data"), "history.csv")
        advanceUntilIdle()

        assertEquals(
            HistoricalImportState.Error(HistoricalImportError.IoError),
            viewModel.importState.value
        )
    }

    @Test
    fun onImportFilePicked_newPickCancelsTheInFlightParseJob() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportFilePicked(pickedFile("first"), "first.csv")

        // A new pick cancels the previous parse job before it completes.
        viewModel.onImportFilePicked(pickedFile("second"), "second.csv")
        advanceUntilIdle()

        val state = viewModel.importState.value
        assertTrue(state is HistoricalImportState.ConfirmRequired)
        assertEquals("second.csv", (state as HistoricalImportState.ConfirmRequired).preview.fileName)
    }

    @Test
    fun cancelHistoricalImport_cancelsInFlightParseAndStaysIdle() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportFilePicked(pickedFile("raw"), "history.csv")

        // Cancel before the IO parse coroutine completes.
        viewModel.cancelHistoricalImport()
        advanceUntilIdle()

        assertTrue(viewModel.importState.value is HistoricalImportState.Idle)
    }

    @Test
    fun cancelHistoricalImport_ignoredWhileCommitting() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportFilePicked(pickedFile("raw"), "history.csv")
        advanceUntilIdle()

        viewModel.confirmHistoricalImport()
        assertTrue(viewModel.importState.value is HistoricalImportState.Committing)
        viewModel.cancelHistoricalImport()
        assertTrue(viewModel.importState.value is HistoricalImportState.Committing)

        advanceUntilIdle()
        assertTrue(viewModel.importState.value is HistoricalImportState.Completed)
    }

    @Test
    fun confirmHistoricalImport_commitsAtomicallyAndCompletes() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportFilePicked(pickedFile("raw"), "history.csv")
        advanceUntilIdle()

        viewModel.confirmHistoricalImport()
        advanceUntilIdle()

        val state = viewModel.importState.value
        assertTrue(state is HistoricalImportState.Completed)
        val completed = state as HistoricalImportState.Completed
        assertEquals(1, completed.result.importedCycles)
        assertEquals(1, completed.result.importedNotes)
        assertEquals(1, fakeDailyEntryRepository.applyCallCount)
        assertFalse(fakeDailyEntryRepository.appliedOverwrite!!)
    }

    @Test
    fun confirmHistoricalImport_overwriteStrategyPassesOverwriteFlag() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportFilePicked(pickedFile("raw"), "history.csv")
        advanceUntilIdle()
        viewModel.selectImportConflictStrategy(ImportConflictStrategy.OVERWRITE_EXISTING)

        viewModel.confirmHistoricalImport()
        advanceUntilIdle()

        assertTrue(viewModel.importState.value is HistoricalImportState.Completed)
        assertTrue(fakeDailyEntryRepository.appliedOverwrite!!)
    }

    @Test
    fun confirmHistoricalImport_commitFailureEmitsIoError() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportFilePicked(pickedFile("raw"), "history.csv")
        advanceUntilIdle()
        fakeDailyEntryRepository.failureToThrow = IllegalStateException("disk full")

        viewModel.confirmHistoricalImport()
        advanceUntilIdle()

        assertEquals(
            HistoricalImportState.Error(HistoricalImportError.IoError),
            viewModel.importState.value
        )
    }

    @Test
    fun selectImportConflictStrategy_updatesRetainedChoiceOnlyInConfirmState() =
        runTest(testDispatcher) {
            viewModel.selectImportConflictStrategy(ImportConflictStrategy.OVERWRITE_EXISTING)
            assertTrue(viewModel.importState.value is HistoricalImportState.Idle)

            importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
            viewModel.onImportFilePicked(pickedFile("raw"), "history.csv")
            advanceUntilIdle()

            viewModel.selectImportConflictStrategy(ImportConflictStrategy.OVERWRITE_EXISTING)

            val state = viewModel.importState.value as HistoricalImportState.ConfirmRequired
            assertEquals(ImportConflictStrategy.OVERWRITE_EXISTING, state.selectedStrategy)
        }

    @Test
    fun clearImportState_returnsToIdle() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportFilePicked(pickedFile("raw"), "history.csv")
        advanceUntilIdle()

        viewModel.clearImportState()

        assertTrue(viewModel.importState.value is HistoricalImportState.Idle)
        assertEquals(0, fakeDailyEntryRepository.applyCallCount)
    }

    // --- Helpers -------------------------------------------------------------------

    /** Wraps [content] the way the Fragment wraps a picked SAF `Uri`. */
    private fun pickedFile(content: String): PickedFile =
        PickedFile { ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)) }

    private fun meal(id: String, date: String, time: String) = MealEntry(
        id = id,
        title = "BREAKFAST",
        date = date,
        time = time,
        foods = listOf(
            Food(
                name = "Apple",
                weight = 150.0,
                calories = 80.0,
                carbs = 20.0,
                fat = 0.5,
                protein = 1.0,
                fiber = 0.0
            )
        )
    )

    private class FakeSessionRepository : SessionRepository {
        private val current = AtomicReference<UserProfile?>(null)
        private var rememberedId: String? = null

        override fun getActiveProfile(): UserProfile? = current.get()
        override fun getActiveProfileId(): String? = current.get()?.id
        override fun setActiveProfile(profile: UserProfile, rememberDevice: Boolean) {
            current.set(profile)
            rememberedId = if (rememberDevice) profile.id else null
        }

        override fun getRememberedProfileId(): String? = rememberedId

        override fun clearSession() {
            current.set(null)
            rememberedId = null
        }
    }

    /**
     * In-memory [DatabaseBackupPort]: cached backups live in a map, the restore
     * candidate staging round-trip goes through a real temp directory so the
     * `File` hand-off (`cachedCandidateFile()` → `stageRestore(File)`) is
     * exercised. Failures are injected per method.
     */
    private class FakeBackupPort(private val tempDir: File) : DatabaseBackupPort {
        val cachedBackups = mutableMapOf<String, String>()

        var createFailure: Exception? = null
        var writeFailure: Exception? = null
        var validateFailure: Exception? = null
        var stageFailure: Exception? = null
        var validation: BackupValidation = BackupValidation.Valid

        var stageRestoreCount = 0
        var discardStagedRestoreCount = 0
        var deleteCachedCandidateCount = 0
        var lastStagedCandidateName: String? = null

        override fun createBackupFile(fileName: String): File {
            createFailure?.let { throw it }
            cachedBackups[fileName] = "backup"
            return File(tempDir, fileName)
        }

        override fun writeBackupTo(destination: OutputFile, fileName: String) {
            writeFailure?.let { throw it }
            val content = cachedBackups.getValue(fileName)
            destination.open().use { stream: OutputStream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
        }

        override fun deleteCachedBackup(fileName: String) {
            cachedBackups.remove(fileName)
        }

        override fun validateCandidate(source: PickedFile): BackupValidation {
            validateFailure?.let { throw it }
            // Consume the stream the way the real adapter copies the document.
            source.open().use { it.readBytes() }
            if (validation !is BackupValidation.Valid) {
                // Mirrors the real adapter: an invalid candidate is deleted inside validateCandidate.
                deleteCachedCandidate()
            }
            return validation
        }

        override fun cachedCandidateFile(): File = File(tempDir, "candidate.db")

        override fun deleteCachedCandidate() {
            deleteCachedCandidateCount++
        }

        override fun stageRestore(candidate: File): File {
            stageFailure?.let { throw it }
            stageRestoreCount++
            lastStagedCandidateName = candidate.name
            return File(tempDir, "staged.db")
        }

        override fun discardStagedRestore() {
            discardStagedRestoreCount++
        }
    }

    private class FakeImportPort : HistoricalImportPort {
        var readFailure: Exception? = null

        override fun readUtf8(source: PickedFile): String {
            readFailure?.let { throw it }
            return source.open().use { it.readBytes().toString(Charsets.UTF_8) }
        }
    }

    private class FakeExportPort(private val tempDir: File) : LogExportPort {
        var writeToUriFailure: Exception? = null
        var writeToCacheFailure: Exception? = null

        override fun writeToCache(fileName: String, content: String): File {
            writeToCacheFailure?.let { throw it }
            val file = File(tempDir, fileName)
            file.writeText(content)
            return file
        }

        override fun writeToUri(destination: OutputFile, content: String) {
            writeToUriFailure?.let { throw it }
            destination.open().use { it.write(content.toByteArray(Charsets.UTF_8)) }
        }
    }

    private class FakeWaterRepository : WaterRepository {
        var logs: List<WaterLog> = emptyList()

        override fun getAllWaterLogs(): List<WaterLog> = logs

        override fun getWaterLogsByDateRange(fromDate: String, toDate: String): List<WaterLog> =
            logs.filter { it.date >= fromDate && it.date <= toDate }

        override fun getWaterTotalMl(date: String): Int =
            throw UnsupportedOperationException("Not used by the export path")

        override fun logWater(amountMl: Int, date: String): Int =
            throw UnsupportedOperationException("Not used by the export path")
    }

    private class FakeMealRepository : MealRepository {
        var entries: List<MealEntry> = emptyList()
        var getMealEntriesCallCount: Int = 0
        var failureToThrow: RuntimeException? = null

        override fun getMealEntries(): List<MealEntry> {
            getMealEntriesCallCount++
            failureToThrow?.let { throw it }
            return entries
        }

        override fun getMealEntriesByDate(date: String): List<MealEntry> =
            throw UnsupportedOperationException("Not used by the export path")

        override fun getMealEntriesByDateRange(fromDate: String, toDate: String): List<MealEntry> {
            getMealEntriesCallCount++
            failureToThrow?.let { throw it }
            return entries.filter { it.date >= fromDate && it.date <= toDate }
        }

        override fun getFoodFrequencies(): Map<String, Int> =
            throw UnsupportedOperationException("Not used by the export path")

        override fun deleteMealEntry(id: String) =
            throw UnsupportedOperationException("Not used by the export path")

        override fun logQuickAdd(
            name: String,
            calories: Double,
            proteinG: Double,
            carbsG: Double,
            fatG: Double,
            mealSlot: String,
            date: String
        ) = throw UnsupportedOperationException("Not used by the export path")

        override fun logFoodEntry(
            foodName: String,
            quantityGrams: Double,
            calories: Double,
            proteinG: Double,
            carbsG: Double,
            fatG: Double,
            fiberG: Double,
            mealSlot: String,
            date: String
        ) = throw UnsupportedOperationException("Not used by the export path")

        override fun logFoodEntries(
            entries: List<FoodEntryInput>,
            mealSlot: String,
            date: String
        ) = throw UnsupportedOperationException("Not used by the export path")

        override fun restoreMealEntry(entry: MealEntry) =
            throw UnsupportedOperationException("Not used by the export path")
    }

    private class FakePeriodRepository : PeriodRepository {
        private val logs = mutableListOf<PeriodLog>()

        fun seed(log: PeriodLog) {
            logs.add(log)
        }

        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> =
            logs.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
                .sortedBy { it.date }

        override fun getAllLogs(): List<PeriodLog> = logs.sortedBy { it.date }

        override fun getLogByDate(date: LocalDate): PeriodLog? = logs.firstOrNull { it.date == date }

        fun upsertLog(log: PeriodLog): Long {
            logs.removeAll { it.date == log.date }
            logs.add(log)
            return log.id
        }

        override fun hasAnyLogs(): Boolean = logs.isNotEmpty()
    }

    private class FakeDailyEntryRepository(
        private val periodRepository: FakePeriodRepository
    ) : DailyEntryRepository {
        val entries = mutableListOf<DailyEntry>()
        var appliedOverwrite: Boolean? = null
        var applyCallCount = 0
        var failureToThrow: RuntimeException? = null

        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> =
            entries.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }

        override fun getEntryByDate(date: LocalDate): DailyEntry? =
            entries.firstOrNull { it.date == date }

        fun upsertEntry(entry: DailyEntry) {
            entries.removeAll { it.date == entry.date }
            entries.add(entry)
        }

        override fun hasAnyEntries(): Boolean = entries.isNotEmpty()

        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) =
            throw UnsupportedOperationException("Not used by the import path")

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {
            failureToThrow?.let { throw it }
            applyCallCount++
            appliedOverwrite = overwriteExistingPeriodLogs
            entriesToUpsert.forEach { upsertEntry(it) }
            periodLogsToWrite.forEach { log ->
                if (overwriteExistingPeriodLogs || periodRepository.getLogByDate(log.date) == null) {
                    periodRepository.upsertLog(log)
                }
            }
        }
    }

    private class FakeHistoricalDataParser : HistoricalDataParser {
        var next: HistoricalImportParseResult =
            HistoricalImportParseResult.Failure(HistoricalImportError.EmptyFile)
        var failureToThrow: RuntimeException? = null

        override fun parse(rawContent: String, fileName: String?): HistoricalImportParseResult {
            failureToThrow?.let { throw it }
            return next
        }
    }

    private class FakeCyclePreferencesStore : CyclePreferencesStore {
        var storedBaselineCycleLength: Int = 28
        var storedBaselinePeriodDuration: Int = 5
        var storedIncludedAnomalyStartDates: Set<LocalDate> = emptySet()

        override fun getBaselineCycleLength(): Int = storedBaselineCycleLength

        override fun setBaselineCycleLength(days: Int) {
            storedBaselineCycleLength = days
        }

        override fun getBaselinePeriodDuration(): Int = storedBaselinePeriodDuration

        override fun setBaselinePeriodDuration(days: Int) {
            storedBaselinePeriodDuration = days
        }

        override fun getIncludedAnomalyStartDates(): Set<LocalDate> = storedIncludedAnomalyStartDates

        override fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean) {
            storedIncludedAnomalyStartDates = if (included) {
                storedIncludedAnomalyStartDates + cycleStartDate
            } else {
                storedIncludedAnomalyStartDates - cycleStartDate
            }
        }

        override fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<LocalDate>) {
            storedIncludedAnomalyStartDates = storedIncludedAnomalyStartDates intersect validCycleStartDates
        }
    }
}
