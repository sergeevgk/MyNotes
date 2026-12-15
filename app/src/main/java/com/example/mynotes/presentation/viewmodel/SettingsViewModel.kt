package com.example.mynotes.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.mynotes.domain.model.CycleDefaults
import com.example.mynotes.domain.repository.CyclePreferencesStore
import com.example.mynotes.domain.repository.PasscodeLockStore
import com.example.mynotes.domain.repository.SessionRepository
import com.example.mynotes.domain.usecase.LogoutUseCase
import com.example.mynotes.domain.usecase.PredictCyclesUseCase
import com.example.mynotes.presentation.ui.settings.model.AnomalyCycleItem
import com.example.mynotes.presentation.ui.settings.model.CycleBaselineError
import com.example.mynotes.presentation.ui.settings.model.CycleSettingsUiState
import com.example.mynotes.presentation.ui.settings.model.SettingsUiState
import java.time.LocalDate

/**
 * Backs the Profile, App Lock and Cycle & Rhythm sections of the Settings &
 * Data Management screen (REQ-02).
 *
 * The ViewModel holds no `Context` (project rule). The data-portability state
 * machines — log export, database backup/restore and historical import — moved
 * to [DataPortabilityViewModel]; this ViewModel stays focused on the header
 * state, the optional passcode lock and the cycle baseline/anomaly settings.
 */
class SettingsViewModel(
    private val sessionRepository: SessionRepository,
    private val logoutUseCase: LogoutUseCase,
    private val passcodeLockStore: PasscodeLockStore,
    private val cyclePreferencesStore: CyclePreferencesStore,
    private val predictCyclesUseCase: PredictCyclesUseCase
) : ViewModel() {

    private val _uiState = MutableLiveData<SettingsUiState>()
    val uiState: LiveData<SettingsUiState> = _uiState

    private val _cycleSettingsState = MutableLiveData<CycleSettingsUiState>()
    val cycleSettingsState: LiveData<CycleSettingsUiState> = _cycleSettingsState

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
        updateBaselineSetting(
            rawInput = rawInput,
            validRange = CycleDefaults.MIN_CYCLE_LENGTH_DAYS..CycleDefaults.MAX_CYCLE_LENGTH_DAYS,
            getPersisted = cyclePreferencesStore::getBaselineCycleLength,
            setPersisted = cyclePreferencesStore::setBaselineCycleLength,
            onInvalid = { state ->
                state.copy(
                    cycleLengthInput = rawInput,
                    cycleLengthError = CycleBaselineError.OUT_OF_RANGE
                )
            },
            onValid = { state ->
                refreshCycleSettingsInternal(
                    cycleLengthError = null,
                    periodDurationError = state.periodDurationError,
                    cycleLengthInputOverride = rawInput
                )
            }
        )
    }

    /**
     * Validates the typed baseline period duration against
     * [CycleDefaults.MIN_PERIOD_DURATION_DAYS]..[CycleDefaults.MAX_PERIOD_DURATION_DAYS].
     * Out-of-range, blank or non-numeric input shows an inline error marker and
     * never touches [CyclePreferencesStore] — no silent clamping.
     */
    fun onBaselinePeriodDurationChanged(rawInput: String) {
        updateBaselineSetting(
            rawInput = rawInput,
            validRange = CycleDefaults.MIN_PERIOD_DURATION_DAYS..CycleDefaults.MAX_PERIOD_DURATION_DAYS,
            getPersisted = cyclePreferencesStore::getBaselinePeriodDuration,
            setPersisted = cyclePreferencesStore::setBaselinePeriodDuration,
            onInvalid = { state ->
                state.copy(
                    periodDurationInput = rawInput,
                    periodDurationError = CycleBaselineError.OUT_OF_RANGE
                )
            },
            onValid = { state ->
                refreshCycleSettingsInternal(
                    cycleLengthError = state.cycleLengthError,
                    periodDurationError = null,
                    periodDurationInputOverride = rawInput
                )
            }
        )
    }

    private fun updateBaselineSetting(
        rawInput: String,
        validRange: IntRange,
        getPersisted: () -> Int,
        setPersisted: (Int) -> Unit,
        onInvalid: (CycleSettingsUiState) -> CycleSettingsUiState,
        onValid: (CycleSettingsUiState) -> Unit
    ) {
        val parsed = rawInput.toIntOrNull()
        if (parsed == null || parsed !in validRange) {
            _cycleSettingsState.value = onInvalid(currentCycleSettingsState())
            return
        }
        if (parsed != getPersisted()) {
            setPersisted(parsed)
        }
        onValid(currentCycleSettingsState())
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

    // --- App Lock & session -------------------------------------------------------------

    fun setAppLockEnabled(enabled: Boolean) {
        passcodeLockStore.setPasscodeLockEnabled(enabled)
        refreshProfile()
    }

    fun logout() {
        logoutUseCase()
    }
}
