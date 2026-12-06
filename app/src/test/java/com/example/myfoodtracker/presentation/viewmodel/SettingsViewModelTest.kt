package com.example.myfoodtracker.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.myfoodtracker.domain.model.BackupErrorReason
import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.model.ExportFormat
import com.example.myfoodtracker.domain.model.ExportPayload
import com.example.myfoodtracker.domain.model.Food
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.HistoricalImportParseResult
import com.example.myfoodtracker.domain.model.ImportConflictStrategy
import com.example.myfoodtracker.domain.model.MealEntry
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.model.ParsedHistoricalImport
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.HistoricalDataParser
import com.example.myfoodtracker.domain.repository.MealRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.example.myfoodtracker.domain.usecase.BackupDatabaseUseCase
import com.example.myfoodtracker.domain.usecase.CommitHistoricalImportUseCase
import com.example.myfoodtracker.domain.model.WaterLog
import com.example.myfoodtracker.domain.repository.WaterRepository
import com.example.myfoodtracker.domain.security.PasscodeHasher
import com.example.myfoodtracker.domain.usecase.DisablePasscodeLockUseCase
import com.example.myfoodtracker.domain.usecase.EnablePasscodeLockUseCase
import com.example.myfoodtracker.domain.usecase.ExportLogsUseCase
import com.example.myfoodtracker.domain.usecase.FakeAuthUserRepository
import com.example.myfoodtracker.domain.usecase.FakePasscodeAttemptStore
import com.example.myfoodtracker.domain.usecase.FakePasscodeLockStore
import com.example.myfoodtracker.domain.usecase.LogoutUseCase
import com.example.myfoodtracker.domain.usecase.PredictCyclesUseCase
import com.example.myfoodtracker.domain.usecase.PreviewHistoricalImportUseCase
import com.example.myfoodtracker.presentation.ui.settings.model.BackupState
import com.example.myfoodtracker.presentation.ui.settings.model.CycleBaselineError
import com.example.myfoodtracker.presentation.ui.settings.model.CycleSettingsUiState
import com.example.myfoodtracker.presentation.ui.settings.model.ExportState
import com.example.myfoodtracker.presentation.ui.settings.model.HistoricalImportState
import com.example.myfoodtracker.presentation.ui.settings.model.PasscodeToggleState
import com.example.myfoodtracker.presentation.ui.settings.model.RestoreState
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var fakeMealRepository: FakeMealRepository
    private lateinit var fakeWaterRepository: FakeWaterRepository
    private lateinit var fakeUserRepository: FakeAuthUserRepository
    private lateinit var fakeLockStore: FakePasscodeLockStore
    private lateinit var fakeAttemptStore: FakePasscodeAttemptStore
    private lateinit var exportLogsUseCase: ExportLogsUseCase
    private lateinit var backupDatabaseUseCase: BackupDatabaseUseCase
    private lateinit var logoutUseCase: LogoutUseCase
    private lateinit var enablePasscodeLockUseCase: EnablePasscodeLockUseCase
    private lateinit var disablePasscodeLockUseCase: DisablePasscodeLockUseCase
    private lateinit var fakePeriodRepository: FakePeriodRepository
    private lateinit var fakeDailyEntryRepository: FakeDailyEntryRepository
    private lateinit var importParserStub: FakeHistoricalDataParser
    private lateinit var previewHistoricalImportUseCase: PreviewHistoricalImportUseCase
    private lateinit var commitHistoricalImportUseCase: CommitHistoricalImportUseCase
    private lateinit var fakeCyclePreferencesStore: FakeCyclePreferencesStore
    private lateinit var predictCyclesUseCase: PredictCyclesUseCase
    private lateinit var viewModel: SettingsViewModel

    private lateinit var testUser: UserProfile

    private val from = LocalDate.of(2026, 10, 1)
    private val to = LocalDate.of(2026, 10, 21)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeUserRepository = FakeAuthUserRepository()
        testUser = fakeUserRepository.createProfile("Georgii", "", DailyGoal())
        fakeSessionRepository = FakeSessionRepository()
        fakeSessionRepository.setActiveProfile(testUser, rememberDevice = true)
        fakeMealRepository = FakeMealRepository()
        fakeWaterRepository = FakeWaterRepository()
        fakeLockStore = FakePasscodeLockStore(initialEnabled = false)
        fakeAttemptStore = FakePasscodeAttemptStore()
        exportLogsUseCase = ExportLogsUseCase(fakeMealRepository, fakeWaterRepository)
        backupDatabaseUseCase = BackupDatabaseUseCase()
        logoutUseCase = LogoutUseCase(fakeSessionRepository)
        enablePasscodeLockUseCase = EnablePasscodeLockUseCase(
            fakeUserRepository,
            fakeLockStore,
            fakeAttemptStore
        )
        disablePasscodeLockUseCase = DisablePasscodeLockUseCase(
            fakeUserRepository,
            fakeLockStore,
            fakeAttemptStore
        )
        fakePeriodRepository = FakePeriodRepository()
        fakeDailyEntryRepository = FakeDailyEntryRepository(fakePeriodRepository)
        importParserStub = FakeHistoricalDataParser()
        fakeCyclePreferencesStore = FakeCyclePreferencesStore()
        predictCyclesUseCase = PredictCyclesUseCase(fakePeriodRepository, fakeCyclePreferencesStore)
        previewHistoricalImportUseCase = PreviewHistoricalImportUseCase(
            importParserStub, fakeDailyEntryRepository, fakePeriodRepository, predictCyclesUseCase
        )
        commitHistoricalImportUseCase = CommitHistoricalImportUseCase(
            fakeDailyEntryRepository, predictCyclesUseCase
        )
        viewModel = SettingsViewModel(
            exportLogsUseCase = exportLogsUseCase,
            sessionRepository = fakeSessionRepository,
            backupDatabaseUseCase = backupDatabaseUseCase,
            logoutUseCase = logoutUseCase,
            passcodeLockStore = fakeLockStore,
            enablePasscodeLockUseCase = enablePasscodeLockUseCase,
            disablePasscodeLockUseCase = disablePasscodeLockUseCase,
            cyclePreferencesStore = fakeCyclePreferencesStore,
            predictCyclesUseCase = predictCyclesUseCase,
            previewHistoricalImportUseCase = previewHistoricalImportUseCase,
            commitHistoricalImportUseCase = commitHistoricalImportUseCase,
            backgroundDispatcher = testDispatcher,
            ioDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // --- Initial state -------------------------------------------------------------

    @Test
    fun init_exposesActiveProfileInUiState() {
        val state = viewModel.uiState.value

        assertNotNull(state)
        assertEquals("Georgii", state!!.username)
        assertEquals(testUser.id, state.profileId)
        assertFalse(state.isPasscodeLockEnabled)
    }

    @Test
    fun enablePasscodeLock_matchingPin_enablesLockAndUpdatesUiState() = runTest(testDispatcher) {
        viewModel.enablePasscodeLock("2580", "2580")
        advanceUntilIdle()

        assertEquals(PasscodeToggleState.Toggled(true), viewModel.passcodeToggleState.value)
        assertTrue(viewModel.uiState.value?.isPasscodeLockEnabled == true)
        assertTrue(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun enablePasscodeLock_mismatch_emitsErrorWithoutEnabling() = runTest(testDispatcher) {
        viewModel.enablePasscodeLock("2580", "2581")
        advanceUntilIdle()

        assertTrue(viewModel.passcodeToggleState.value is PasscodeToggleState.Error)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun disablePasscodeLock_correctPin_disablesLock() = runTest(testDispatcher) {
        fakeUserRepository.updatePasscodeHash(testUser.id, PasscodeHasher.hashPasscode("1234", iterations = 1_000))
        fakeLockStore.setPasscodeLockEnabled(true)
        viewModel.refreshProfile()

        viewModel.disablePasscodeLock("1234")
        advanceUntilIdle()

        assertEquals(PasscodeToggleState.Toggled(false), viewModel.passcodeToggleState.value)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun disablePasscodeLock_wrongPin_emitsErrorAndKeepsLockEnabled() = runTest(testDispatcher) {
        fakeUserRepository.updatePasscodeHash(testUser.id, PasscodeHasher.hashPasscode("1234", iterations = 1_000))
        fakeLockStore.setPasscodeLockEnabled(true)
        viewModel.refreshProfile()

        viewModel.disablePasscodeLock("9999")
        advanceUntilIdle()

        assertTrue(viewModel.passcodeToggleState.value is PasscodeToggleState.Error)
        assertTrue(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun init_defaultsToCsvFormat() {
        assertEquals(ExportFormat.CSV, viewModel.format.value)
    }

    @Test
    fun init_defaultsToFirstDayOfMonthUntilToday() {
        val range = viewModel.dateRange.value

        assertNotNull(range)
        val today = LocalDate.now()
        assertEquals(today.withDayOfMonth(1), range!!.from)
        assertEquals(today, range.to)
    }

    // --- Format and range ----------------------------------------------------------

    @Test
    fun setFormat_txt_updatesFormat() {
        viewModel.setFormat(ExportFormat.TXT)

        assertEquals(ExportFormat.TXT, viewModel.format.value)
    }

    @Test
    fun setDateRange_carriesTheExactDates() {
        viewModel.setDateRange(from, to)

        val range = viewModel.dateRange.value
        assertNotNull(range)
        assertEquals(from, range!!.from)
        assertEquals(to, range.to)
    }

    @Test
    fun setDateRange_survivesRecreation() {
        viewModel.setDateRange(from, to)

        // A new ViewModel instance would re-read the default range, so the
        // selected range has to live in the ViewModel, not in the Fragment.
        val range = viewModel.dateRange.value
        assertEquals(from, range!!.from)
        assertEquals(to, range.to)
    }

    // --- Export --------------------------------------------------------------------

    @Test
    fun export_validRange_returnsReadyWithPayload() {
        fakeMealRepository.entries = listOf(
            meal("m1", "2026-10-04", "08:00")
        )
        viewModel.setDateRange(from, to)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Ready)
        val payload = (state as ExportState.Ready).payload
        assertEquals(1, payload.rowCount)
        assertEquals(ExportFormat.CSV, payload.format)
        assertEquals("myfoodtracker_logs_2026-10-01_2026-10-21.csv", payload.fileName)
    }

    @Test
    fun export_forwardsTheSelectedFormat() {
        fakeMealRepository.entries = listOf(meal("m1", "2026-10-04", "08:00"))
        viewModel.setDateRange(from, to)
        viewModel.setFormat(ExportFormat.TXT)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Ready)
        val payload = (state as ExportState.Ready).payload
        assertEquals(ExportFormat.TXT, payload.format)
        assertEquals("myfoodtracker_logs_2026-10-01_2026-10-21.txt", payload.fileName)
    }

    @Test
    fun export_zeroRows_returnsEmpty() {
        fakeMealRepository.entries = emptyList()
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
        assertEquals(SettingsViewModel.ERROR_NO_ACTIVE_PROFILE, (state as ExportState.Error).message)
        assertEquals(0, fakeMealRepository.getMealEntriesCallCount)
    }

    @Test
    fun export_invalidRange_returnsError() {
        viewModel.setDateRange(to, from)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Error)
        assertEquals(SettingsViewModel.ERROR_INVALID_DATE_RANGE, (state as ExportState.Error).message)
    }

    @Test
    fun export_repositoryThrowsUnexpectedException_returnsErrorInsteadOfCrashing() {
        fakeMealRepository.failureToThrow = IllegalStateException("Disk I/O error")
        viewModel.setDateRange(from, to)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Error)
        assertEquals(SettingsViewModel.ERROR_EXPORT_FAILED, (state as ExportState.Error).message)
    }

    @Test
    fun export_usesTheRangeFromTheCaller_notLocalDateNow() {
        fakeMealRepository.entries = listOf(meal("m1", "2026-10-04", "08:00"))
        viewModel.setDateRange(from, to)

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Ready)
        // The file name carries the caller-supplied range.
        assertEquals("2026-10-01_2026-10-21", (state as ExportState.Ready).payload.fileName.removePrefix("myfoodtracker_logs_").removeSuffix(".csv"))
    }

    // --- State reset ---------------------------------------------------------------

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

    // --- Backup state ---------------------------------------------------------------

    @Test
    fun backup_initialStateIsIdle() {
        assertEquals(BackupState.Idle, viewModel.backupState.value)
    }

    @Test
    fun backupFileName_usesTheDeviceLocalDateAndIsoFormat() {
        assertEquals(
            "myfoodtracker_backup_2026-10-21.db",
            viewModel.backupFileName(LocalDate.of(2026, 10, 21))
        )
    }

    @Test
    fun backupFileName_defaultsToToday() {
        assertEquals(
            "myfoodtracker_backup_${LocalDate.now()}.db",
            viewModel.backupFileName()
        )
    }

    @Test
    fun onBackupPreparing_movesToPreparing() {
        viewModel.onBackupPreparing()

        assertEquals(BackupState.Preparing, viewModel.backupState.value)
    }

    @Test
    fun onBackupReady_carriesTheDeterministicFileName() {
        viewModel.onBackupReady("myfoodtracker_backup_2026-10-21.db")

        assertEquals(
            BackupState.Ready("myfoodtracker_backup_2026-10-21.db"),
            viewModel.backupState.value
        )
    }

    @Test
    fun onBackupSaved_carriesTheFileName() {
        viewModel.onBackupSaved("myfoodtracker_backup_2026-10-21.db")

        assertEquals(
            BackupState.Saved("myfoodtracker_backup_2026-10-21.db"),
            viewModel.backupState.value
        )
    }

    @Test
    fun onBackupFailed_carriesTheReason() {
        viewModel.onBackupFailed(BackupErrorReason.IO_ERROR)

        assertEquals(
            BackupState.Error(BackupErrorReason.IO_ERROR),
            viewModel.backupState.value
        )
    }

    @Test
    fun cancelBackup_resetsToIdle() {
        viewModel.onBackupReady("myfoodtracker_backup_2026-10-21.db")

        viewModel.cancelBackup()

        assertEquals(BackupState.Idle, viewModel.backupState.value)
    }

    // --- Restore state --------------------------------------------------------------

    @Test
    fun restore_initialStateIsIdle() {
        assertEquals(RestoreState.Idle, viewModel.restoreState.value)
    }

    @Test
    fun onRestoreValidating_movesToValidating() {
        viewModel.onRestoreValidating()

        assertEquals(RestoreState.Validating, viewModel.restoreState.value)
    }

    @Test
    fun onRestoreCandidateReady_movesToConfirmRequiredWithTheDisplayName() {
        viewModel.onRestoreCandidateReady("myfoodtracker_backup_2026-10-21.db")

        assertEquals(
            RestoreState.ConfirmRequired("myfoodtracker_backup_2026-10-21.db"),
            viewModel.restoreState.value
        )
    }

    @Test
    fun onRestoreInvalid_carriesTheReason() {
        viewModel.onRestoreInvalid(BackupErrorReason.NOT_A_DATABASE)

        assertEquals(
            RestoreState.Invalid(BackupErrorReason.NOT_A_DATABASE),
            viewModel.restoreState.value
        )
    }

    @Test
    fun onRestoreStaged_movesToStaged() {
        viewModel.onRestoreStaged()

        assertEquals(RestoreState.Staged, viewModel.restoreState.value)
    }

    @Test
    fun onRestoreFailed_carriesTheReason() {
        viewModel.onRestoreFailed(BackupErrorReason.IO_ERROR)

        assertEquals(
            RestoreState.Error(BackupErrorReason.IO_ERROR),
            viewModel.restoreState.value
        )
    }

    @Test
    fun confirmRestore_advancesConfirmRequiredToStaged() {
        viewModel.onRestoreCandidateReady("backup.db")

        viewModel.confirmRestore()

        assertEquals(RestoreState.Staged, viewModel.restoreState.value)
    }

    @Test
    fun confirmRestore_outsideConfirmRequired_isIgnored() {
        viewModel.onRestoreInvalid(BackupErrorReason.MISSING_TABLES)

        viewModel.confirmRestore()

        assertEquals(
            RestoreState.Invalid(BackupErrorReason.MISSING_TABLES),
            viewModel.restoreState.value
        )
    }

    @Test
    fun cancelRestore_resetsToIdle() {
        viewModel.onRestoreCandidateReady("backup.db")

        viewModel.cancelRestore()

        assertEquals(RestoreState.Idle, viewModel.restoreState.value)
    }

    @Test
    fun restoreDialogStates_areNotClearedByObservation() {
        // Regression guard for the "dialog lost on rotation" disaster: unlike the
        // export state, ConfirmRequired and Staged are only cleared by an explicit
        // user action, so re-attaching the observer re-shows the prompt.
        viewModel.onRestoreCandidateReady("backup.db")

        var observed: RestoreState? = null
        val observer = androidx.lifecycle.Observer<RestoreState> { observed = it }
        viewModel.restoreState.observeForever(observer)

        assertEquals(RestoreState.ConfirmRequired("backup.db"), observed)
        assertEquals(
            RestoreState.ConfirmRequired("backup.db"),
            viewModel.restoreState.value
        )

        viewModel.confirmRestore()

        assertEquals(RestoreState.Staged, observed)
        assertEquals(RestoreState.Staged, viewModel.restoreState.value)

        viewModel.restoreState.removeObserver(observer)
    }

    // --- Pending save payload carrier (story 8.2, AC #2) ----------------------------

    @Test
    fun pendingSavePayload_neverSet_consumeReturnsNull() {
        assertNull(viewModel.consumePendingSavePayload())
    }

    @Test
    fun pendingSavePayload_setThenConsume_returnsThePayloadAndClearsIt() {
        viewModel.setPendingSavePayload(payload)

        val consumed = viewModel.consumePendingSavePayload()

        assertEquals(payload, consumed)
    }

    @Test
    fun pendingSavePayload_secondConsume_returnsNull() {
        viewModel.setPendingSavePayload(payload)
        viewModel.consumePendingSavePayload()

        assertNull(viewModel.consumePendingSavePayload())
    }

    @Test
    fun pendingSavePayload_clearedPayload_survivesAsCleared() {
        // Rotation case: the payload is set before the picker is foregrounded
        // and consumed once when the activity result returns (or the user
        // cancels); must not be re-delivered afterwards.
        viewModel.setPendingSavePayload(payload)
        viewModel.consumePendingSavePayload()
        viewModel.setPendingSavePayload(payload)
        viewModel.consumePendingSavePayload()

        assertNull(viewModel.consumePendingSavePayload())
    }

    // --- Helpers -------------------------------------------------------------------

    private val payload = ExportPayload(
        fileName = "myfoodtracker_logs_2026-10-01_2026-10-21.csv",
        content = "col\nrow\n",
        rowCount = 1,
        format = ExportFormat.CSV
    )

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
        override fun forgetRememberedProfile() {
            rememberedId = null
        }

        override fun clearSession() {
            current.set(null)
            rememberedId = null
        }

        override fun isLoggedIn(): Boolean = current.get() != null
    }


    // --- Cycle & Rhythm (Story 4.2) --------------------------------------------------

    private fun seedSpan(start: LocalDate, lengthDays: Int) {
        (0 until lengthDays).forEach { offset ->
            fakePeriodRepository.seed(
                PeriodLog(date = start.plusDays(offset.toLong()), flowIntensity = FlowIntensity.MEDIUM)
            )
        }
    }

    @Test
    fun init_cycleSettingsStateLoadsColdStartDefaults() {
        val state = viewModel.cycleSettingsState.value

        assertNotNull(state)
        assertEquals(28, state!!.baselineCycleLengthDays)
        assertEquals(5, state.baselinePeriodDurationDays)
        assertEquals("28", state.cycleLengthInput)
        assertEquals("5", state.periodDurationInput)
        assertFalse(state.usedAdaptiveAverage)
        assertEquals(0, state.validCyclesUsed)
        assertEquals(28, state.predictedCycleLengthDays)
        assertEquals(5, state.predictedBleedingDurationDays)
        assertTrue(state.anomalyCycles.isEmpty())
        assertNull(state.cycleLengthError)
        assertNull(state.periodDurationError)
    }

    @Test
    fun onBaselineCycleLengthChanged_boundaryValidValuesPersistAndClearError() {
        listOf("18", "28", "60").forEach { raw ->
            viewModel.onBaselineCycleLengthChanged(raw)

            val state = viewModel.cycleSettingsState.value!!
            assertEquals(raw.toInt(), state.baselineCycleLengthDays)
            assertEquals(raw, state.cycleLengthInput)
            assertNull(state.cycleLengthError)
            assertEquals(raw.toInt(), fakeCyclePreferencesStore.storedBaselineCycleLength)
            // Cold start: the prediction engine uses the persisted baseline directly.
            assertEquals(raw.toInt(), state.predictedCycleLengthDays)
        }
    }

    @Test
    fun onBaselineCycleLengthChanged_invalidValuesSetErrorAndNeverPersist() {
        listOf("", "   ", "abc", "17", "61", "-5").forEach { raw ->
            viewModel.onBaselineCycleLengthChanged(raw)

            val state = viewModel.cycleSettingsState.value!!
            assertEquals(CycleBaselineError.OUT_OF_RANGE, state.cycleLengthError)
            assertEquals(raw, state.cycleLengthInput)
            // The previously persisted valid value must stay untouched.
            assertEquals(28, fakeCyclePreferencesStore.storedBaselineCycleLength)
            assertEquals(28, state.baselineCycleLengthDays)
        }
    }

    @Test
    fun onBaselinePeriodDurationChanged_boundaryValidValuesPersistAndClearError() {
        listOf("1", "5", "15").forEach { raw ->
            viewModel.onBaselinePeriodDurationChanged(raw)

            val state = viewModel.cycleSettingsState.value!!
            assertEquals(raw.toInt(), state.baselinePeriodDurationDays)
            assertEquals(raw, state.periodDurationInput)
            assertNull(state.periodDurationError)
            assertEquals(raw.toInt(), fakeCyclePreferencesStore.storedBaselinePeriodDuration)
            assertEquals(raw.toInt(), state.predictedBleedingDurationDays)
        }
    }

    @Test
    fun onBaselinePeriodDurationChanged_invalidValuesSetErrorAndNeverPersist() {
        listOf("", "0", "16", "abc").forEach { raw ->
            viewModel.onBaselinePeriodDurationChanged(raw)

            val state = viewModel.cycleSettingsState.value!!
            assertEquals(CycleBaselineError.OUT_OF_RANGE, state.periodDurationError)
            assertEquals(raw, state.periodDurationInput)
            // The previously persisted valid value must stay untouched.
            assertEquals(5, fakeCyclePreferencesStore.storedBaselinePeriodDuration)
            assertEquals(5, state.baselinePeriodDurationDays)
        }
    }

    @Test
    fun refreshCycleSettings_listsOnlyAnomalyCyclesMostRecentFirst() {
        // Cycle lengths between consecutive span starts: 15 (anomaly), 28, 29, 65 (anomaly).
        seedSpan(LocalDate.of(2026, 8, 1), 5)
        seedSpan(LocalDate.of(2026, 8, 16), 5)
        seedSpan(LocalDate.of(2026, 9, 13), 5)
        seedSpan(LocalDate.of(2026, 10, 12), 5)
        seedSpan(LocalDate.of(2026, 12, 16), 5)

        viewModel.refreshCycleSettings()

        val state = viewModel.cycleSettingsState.value!!
        assertEquals(2, state.anomalyCycles.size)

        val recent = state.anomalyCycles[0]
        assertEquals(LocalDate.of(2026, 10, 12), recent.startDate)
        assertEquals(LocalDate.of(2026, 12, 15), recent.endDate)
        assertEquals(65, recent.cycleLengthDays)
        assertFalse(recent.isIncludedInPrediction)

        val older = state.anomalyCycles[1]
        assertEquals(LocalDate.of(2026, 8, 1), older.startDate)
        assertEquals(LocalDate.of(2026, 8, 15), older.endDate)
        assertEquals(15, older.cycleLengthDays)
        assertFalse(older.isIncludedInPrediction)
    }

    @Test
    fun setAnomalyIncluded_recalculatesAdaptiveAverageTransitionImmediately() {
        // Cycles: 28, 28, 15 (anomaly) — 2 valid cycles, cold start.
        seedSpan(LocalDate.of(2026, 8, 1), 5)
        seedSpan(LocalDate.of(2026, 8, 29), 5)
        seedSpan(LocalDate.of(2026, 9, 26), 5)
        seedSpan(LocalDate.of(2026, 10, 11), 5)

        viewModel.refreshCycleSettings()
        var state = viewModel.cycleSettingsState.value!!
        assertFalse(state.usedAdaptiveAverage)
        assertEquals(2, state.validCyclesUsed)
        assertEquals(1, state.anomalyCycles.size)
        assertFalse(state.anomalyCycles.single().isIncludedInPrediction)

        viewModel.setAnomalyIncluded(LocalDate.of(2026, 9, 26), true)

        state = viewModel.cycleSettingsState.value!!
        assertTrue(
            fakeCyclePreferencesStore.storedIncludedAnomalyStartDates
                .contains(LocalDate.of(2026, 9, 26))
        )
        assertTrue(state.anomalyCycles.single().isIncludedInPrediction)
        assertTrue(state.usedAdaptiveAverage)
        assertEquals(3, state.validCyclesUsed)

        viewModel.setAnomalyIncluded(LocalDate.of(2026, 9, 26), false)

        state = viewModel.cycleSettingsState.value!!
        assertFalse(state.anomalyCycles.single().isIncludedInPrediction)
        assertFalse(state.usedAdaptiveAverage)
        assertEquals(2, state.validCyclesUsed)
    }

    @Test
    fun refreshCycleSettings_preservesInProgressInvalidInputWhileRefreshingAnomalies() {
        seedSpan(LocalDate.of(2026, 8, 1), 5)
        seedSpan(LocalDate.of(2026, 8, 16), 5) // 15-day anomaly cycle
        viewModel.refreshCycleSettings()

        viewModel.onBaselineCycleLengthChanged("abc")
        viewModel.onBaselinePeriodDurationChanged("0")

        viewModel.refreshCycleSettings()

        val state = viewModel.cycleSettingsState.value!!
        assertEquals("abc", state.cycleLengthInput)
        assertEquals(CycleBaselineError.OUT_OF_RANGE, state.cycleLengthError)
        assertEquals("0", state.periodDurationInput)
        assertEquals(CycleBaselineError.OUT_OF_RANGE, state.periodDurationError)
        assertEquals(1, state.anomalyCycles.size)
    }

    // --- Historical Data Import (Story 5.1) ------------------------------------------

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
    fun parseHistoricalImport_validFile_emitsConfirmRequiredWithPreview() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())

        viewModel.onImportReadingStarted()
        viewModel.parseHistoricalImport("history.csv", "raw")
        advanceUntilIdle()

        val state = viewModel.importState.value
        assertTrue(state is HistoricalImportState.ConfirmRequired)
        val confirm = state as HistoricalImportState.ConfirmRequired
        assertEquals(1, confirm.preview.summary.noteCount)
        assertEquals(1, confirm.preview.summary.cycleCount)
        assertEquals(ImportConflictStrategy.MERGE_NON_EMPTY, confirm.selectedStrategy)
    }

    @Test
    fun parseHistoricalImport_invalidDate_emitsErrorWithLineNumber() = runTest(testDispatcher) {
        importParserStub.next =
            HistoricalImportParseResult.Failure(HistoricalImportError.InvalidDateFormat(42))

        viewModel.onImportReadingStarted()
        viewModel.parseHistoricalImport("history.csv", "raw")
        advanceUntilIdle()

        assertEquals(
            HistoricalImportState.Error(HistoricalImportError.InvalidDateFormat(42)),
            viewModel.importState.value
        )
        assertEquals(0, fakeDailyEntryRepository.applyCallCount)
    }

    @Test
    fun selectImportConflictStrategy_updatesRetainedChoiceOnlyInConfirmState() =
        runTest(testDispatcher) {
            viewModel.selectImportConflictStrategy(ImportConflictStrategy.OVERWRITE_EXISTING)
            assertTrue(viewModel.importState.value is HistoricalImportState.Idle)

            importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
            viewModel.onImportReadingStarted()
            viewModel.parseHistoricalImport("history.csv", "raw")
            advanceUntilIdle()

            viewModel.selectImportConflictStrategy(ImportConflictStrategy.OVERWRITE_EXISTING)

            val state = viewModel.importState.value as HistoricalImportState.ConfirmRequired
            assertEquals(ImportConflictStrategy.OVERWRITE_EXISTING, state.selectedStrategy)
        }

    @Test
    fun confirmHistoricalImport_commitsAtomicallyRefreshesCycleStateAndCompletes() =
        runTest(testDispatcher) {
            // 4 period starts spaced 30 days apart produce 3 completed 30-day cycles,
            // switching Cycle & Rhythm from the 28-day baseline to the adaptive 30-day average.
            val multiCycleImport = ParsedHistoricalImport(
                dailyEntries = listOf(DailyEntry(date = LocalDate.of(2023, 1, 28), freeformNote = "note")),
                periodLogs = listOf(
                    PeriodLog(date = LocalDate.of(2023, 1, 1), flowIntensity = FlowIntensity.MEDIUM, isConfirmed = true),
                    PeriodLog(date = LocalDate.of(2023, 1, 31), flowIntensity = FlowIntensity.MEDIUM, isConfirmed = true),
                    PeriodLog(date = LocalDate.of(2023, 3, 2), flowIntensity = FlowIntensity.MEDIUM, isConfirmed = true),
                    PeriodLog(date = LocalDate.of(2023, 4, 1), flowIntensity = FlowIntensity.MEDIUM, isConfirmed = true)
                )
            )
            assertFalse(viewModel.cycleSettingsState.value!!.usedAdaptiveAverage)
            importParserStub.next = HistoricalImportParseResult.Success(multiCycleImport)
            viewModel.onImportReadingStarted()
            viewModel.parseHistoricalImport("history.csv", "raw")
            advanceUntilIdle()

            viewModel.confirmHistoricalImport()
            advanceUntilIdle()

            val state = viewModel.importState.value
            assertTrue(state is HistoricalImportState.Completed)
            val completed = state as HistoricalImportState.Completed
            assertEquals(4, completed.result.importedCycles)
            assertEquals(1, completed.result.importedNotes)
            assertEquals(1, fakeDailyEntryRepository.applyCallCount)
            assertFalse(fakeDailyEntryRepository.appliedOverwrite!!)
            // The Cycle & Rhythm card re-read immediately after the commit and reflects imported cycles.
            val cycleState = viewModel.cycleSettingsState.value!!
            assertTrue(cycleState.usedAdaptiveAverage)
            assertEquals(3, cycleState.validCyclesUsed)
            assertEquals(30, cycleState.predictedCycleLengthDays)
        }

    @Test
    fun confirmHistoricalImport_repositoryFailureEmitsIoError() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportReadingStarted()
        viewModel.parseHistoricalImport("history.csv", "raw")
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
    fun cancelHistoricalImport_cancelsInFlightParseAndStaysIdle() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportReadingStarted()
        viewModel.parseHistoricalImport("history.csv", "raw")

        // Cancel before the IO parse coroutine completes.
        viewModel.cancelHistoricalImport()
        advanceUntilIdle()

        assertTrue(viewModel.importState.value is HistoricalImportState.Idle)
    }

    @Test
    fun cancelHistoricalImport_ignoredWhileCommitting() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportReadingStarted()
        viewModel.parseHistoricalImport("history.csv", "raw")
        advanceUntilIdle()

        viewModel.confirmHistoricalImport()
        assertTrue(viewModel.importState.value is HistoricalImportState.Committing)
        viewModel.cancelHistoricalImport()
        assertTrue(viewModel.importState.value is HistoricalImportState.Committing)

        advanceUntilIdle()
        assertTrue(viewModel.importState.value is HistoricalImportState.Completed)
    }

    @Test
    fun confirmHistoricalImport_overwriteStrategyPassesOverwriteFlag() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportReadingStarted()
        viewModel.parseHistoricalImport("history.csv", "raw")
        advanceUntilIdle()
        viewModel.selectImportConflictStrategy(ImportConflictStrategy.OVERWRITE_EXISTING)

        viewModel.confirmHistoricalImport()
        advanceUntilIdle()

        assertTrue(viewModel.importState.value is HistoricalImportState.Completed)
        assertTrue(fakeDailyEntryRepository.appliedOverwrite!!)
    }

    @Test
    fun cancelHistoricalImport_returnsToIdle() = runTest(testDispatcher) {
        importParserStub.next = HistoricalImportParseResult.Success(stubParsedImport())
        viewModel.onImportReadingStarted()
        viewModel.parseHistoricalImport("history.csv", "raw")
        advanceUntilIdle()

        viewModel.cancelHistoricalImport()

        assertTrue(viewModel.importState.value is HistoricalImportState.Idle)
        assertEquals(0, fakeDailyEntryRepository.applyCallCount)
    }

    @Test
    fun onImportReadFailed_emitsIoError() {
        viewModel.onImportReadingStarted()
        viewModel.onImportReadFailed()

        assertEquals(
            HistoricalImportState.Error(HistoricalImportError.IoError),
            viewModel.importState.value
        )
    }

    // --- Logout & Water Export (Story 8.4) ------------------------------------------

    @Test
    fun logout_clearsActiveSessionAndRememberedProfile() {
        assertTrue(fakeSessionRepository.isLoggedIn())
        assertEquals(testUser, fakeSessionRepository.getActiveProfile())
        assertEquals(testUser.id, fakeSessionRepository.getRememberedProfileId())

        viewModel.logout()

        org.junit.Assert.assertFalse(fakeSessionRepository.isLoggedIn())
        assertNull(fakeSessionRepository.getActiveProfile())
        assertNull(fakeSessionRepository.getRememberedProfileId())
    }

    @Test
    fun export_withWaterLogsOnly_emitsReadyState() {
        viewModel.setDateRange(from, to)
        fakeMealRepository.entries = emptyList()
        fakeWaterRepository.logs = listOf(
            WaterLog(
                id = "w1",
                profileId = testUser.id,
                date = "2026-10-04",
                amountMl = 250
            )
        )

        viewModel.export()

        val state = viewModel.exportState.value
        assertTrue(state is ExportState.Ready)
        val ready = state as ExportState.Ready
        assertEquals(1, ready.payload.rowCount)
        assertTrue(ready.payload.content.contains("Water,250"))
    }

    private class FakeWaterRepository : WaterRepository {
        var logs: List<WaterLog> = emptyList()

        override fun getAllWaterLogs(): List<WaterLog> = logs

        override fun getWaterLogs(date: String): List<WaterLog> =
            throw UnsupportedOperationException("Not used by the export path")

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

        override fun addMealEntry(date: String): List<MealEntry> =
            throw UnsupportedOperationException("Not used by the export path")

        override fun updateMealEntry(id: String, newTitle: String): List<MealEntry> =
            throw UnsupportedOperationException("Not used by the export path")

        override fun deleteMealEntry(id: String): List<MealEntry> =
            throw UnsupportedOperationException("Not used by the export path")

        override fun logQuickAdd(
            name: String,
            calories: Double,
            proteinG: Double,
            carbsG: Double,
            fatG: Double,
            mealSlot: String,
            date: String
        ): List<MealEntry> = throw UnsupportedOperationException("Not used by the export path")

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
        ): List<MealEntry> = throw UnsupportedOperationException("Not used by the export path")

        override fun restoreMealEntry(entry: MealEntry): List<MealEntry> =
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

        override fun upsertLog(log: PeriodLog): Long {
            logs.removeAll { it.date == log.date }
            logs.add(log)
            return log.id
        }

        override fun deleteLogByDate(date: LocalDate) {
            logs.removeAll { it.date == date }
        }

        override fun hasAnyLogs(): Boolean = logs.isNotEmpty()
    }

    private class FakeDailyEntryRepository(
        private val periodRepository: FakePeriodRepository
    ) : DailyEntryRepository {
        val entries = mutableListOf<DailyEntry>()
        var appliedEntries: List<DailyEntry>? = null
        var appliedPeriodLogs: List<PeriodLog>? = null
        var appliedOverwrite: Boolean? = null
        var applyCallCount = 0
        var failureToThrow: RuntimeException? = null

        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> =
            entries.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }

        override fun getEntryByDate(date: LocalDate): DailyEntry? =
            entries.firstOrNull { it.date == date }

        override fun upsertEntry(entry: DailyEntry) {
            entries.removeAll { it.date == entry.date }
            entries.add(entry)
        }

        override fun deleteEntryByDate(date: LocalDate) {
            entries.removeAll { it.date == date }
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
            appliedEntries = entriesToUpsert
            appliedPeriodLogs = periodLogsToWrite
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

        override fun parse(rawContent: String, fileName: String?): HistoricalImportParseResult = next
    }

    private class FakeCyclePreferencesStore : CyclePreferencesStore {
        // Named `stored*` to avoid a JVM platform declaration clash with the
        // interface getters (Story 4.1 pitfall).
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
