package com.example.myfoodtracker.presentation.ui.settings.model

import com.example.myfoodtracker.domain.model.CycleDefaults
import java.time.LocalDate

/**
 * Inline validation marker for the baseline cycle-length / period-duration
 * inputs. Pure JVM: the Fragment resolves the localized error strings.
 */
enum class CycleBaselineError {
    OUT_OF_RANGE
}

/**
 * One flagged anomaly cycle shown in the Settings Cycle & Rhythm card.
 * Sourced directly from [com.example.myfoodtracker.domain.model.CompletedCycle]
 * (AD-11) — the ViewModel never recomputes cycle lengths or thresholds.
 */
data class AnomalyCycleItem(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val cycleLengthDays: Int,
    val isIncludedInPrediction: Boolean
)

/**
 * Cycle & Rhythm section state. Pure JVM (zero Android imports), mirroring
 * [SettingsUiState]: the Fragment formats all localized strings and dates.
 */
data class CycleSettingsUiState(
    val baselineCycleLengthDays: Int,
    val baselinePeriodDurationDays: Int,
    val cycleLengthInput: String,
    val periodDurationInput: String,
    val cycleLengthError: CycleBaselineError? = null,
    val periodDurationError: CycleBaselineError? = null,
    val usedAdaptiveAverage: Boolean = false,
    val validCyclesUsed: Int = 0,
    val predictedCycleLengthDays: Int = CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS,
    val predictedBleedingDurationDays: Int = CycleDefaults.DEFAULT_PERIOD_DURATION_DAYS,
    val anomalyCycles: List<AnomalyCycleItem> = emptyList()
)
