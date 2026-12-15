package com.example.mynotes.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.mynotes.domain.model.DailyGoal
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.model.PeriodLog
import com.example.mynotes.domain.model.UserProfile
import com.example.mynotes.domain.repository.CyclePreferencesStore
import com.example.mynotes.domain.repository.PeriodRepository
import com.example.mynotes.domain.repository.SessionRepository
import com.example.mynotes.domain.usecase.FakeAuthUserRepository
import com.example.mynotes.domain.usecase.FakePasscodeLockStore
import com.example.mynotes.domain.usecase.LogoutUseCase
import com.example.mynotes.domain.usecase.PredictCyclesUseCase
import com.example.mynotes.presentation.ui.settings.model.CycleBaselineError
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

/**
 * JVM coverage of the slimmed-down [SettingsViewModel]: Profile/App Lock and
 * Cycle & Rhythm. The export/backup/restore/import state machines moved to
 * [DataPortabilityViewModel] and are covered by `DataPortabilityViewModelTest`.
 */
class SettingsViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var fakeUserRepository: FakeAuthUserRepository
    private lateinit var fakeLockStore: FakePasscodeLockStore
    private lateinit var fakePeriodRepository: FakePeriodRepository
    private lateinit var fakeCyclePreferencesStore: FakeCyclePreferencesStore
    private lateinit var logoutUseCase: LogoutUseCase
    private lateinit var viewModel: SettingsViewModel

    private lateinit var testUser: UserProfile

    @Before
    fun setUp() {
        fakeUserRepository = FakeAuthUserRepository()
        testUser = fakeUserRepository.createProfile("Georgii", "", DailyGoal())
        fakeSessionRepository = FakeSessionRepository()
        fakeSessionRepository.setActiveProfile(testUser, rememberDevice = true)
        fakeLockStore = FakePasscodeLockStore(initialEnabled = false)
        fakePeriodRepository = FakePeriodRepository()
        fakeCyclePreferencesStore = FakeCyclePreferencesStore()
        logoutUseCase = LogoutUseCase(fakeSessionRepository)
        viewModel = SettingsViewModel(
            sessionRepository = fakeSessionRepository,
            logoutUseCase = logoutUseCase,
            passcodeLockStore = fakeLockStore,
            cyclePreferencesStore = fakeCyclePreferencesStore,
            predictCyclesUseCase = PredictCyclesUseCase(fakePeriodRepository, fakeCyclePreferencesStore)
        )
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
    fun setAppLockEnabled_persistsFlagAndRefreshesUiState() {
        viewModel.setAppLockEnabled(true)
        assertTrue(fakeLockStore.isPasscodeLockEnabled())
        assertTrue(viewModel.uiState.value?.isPasscodeLockEnabled == true)

        viewModel.setAppLockEnabled(false)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
        assertFalse(viewModel.uiState.value?.isPasscodeLockEnabled == true)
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

    // --- Logout ------------------------------------------------------------------------

    @Test
    fun logout_clearsActiveSessionAndRememberedProfile() {
        assertEquals(testUser, fakeSessionRepository.getActiveProfile())
        assertEquals(testUser.id, fakeSessionRepository.getRememberedProfileId())

        viewModel.logout()

        assertNull(fakeSessionRepository.getActiveProfile())
        assertNull(fakeSessionRepository.getRememberedProfileId())
    }

    // --- Fakes -------------------------------------------------------------------------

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
