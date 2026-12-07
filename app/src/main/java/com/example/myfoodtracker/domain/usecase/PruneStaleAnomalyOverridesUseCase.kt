package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.repository.CyclePreferencesStore

/**
 * Prunes stale anomaly overrides from [CyclePreferencesStore] after a database
 * restore (AD-11): a restored `period_logs` table may no longer contain the
 * anomalous cycles the user previously chose to include, so those overrides
 * would otherwise reference cycles that no longer exist.
 *
 * The still-valid set is derived exclusively from [PredictCyclesUseCase] — the
 * single source of truth for span reconstruction and anomaly detection. This
 * class never duplicates that math.
 *
 * Pure Kotlin/JVM: no Android imports, no `suspend`, no coroutines (AD-1, AD-2).
 * Registered in Koin as a `factory` (AD-4, AD-6).
 */
class PruneStaleAnomalyOverridesUseCase(
    private val predictCyclesUseCase: PredictCyclesUseCase,
    private val cyclePreferencesStore: CyclePreferencesStore
) {

    operator fun invoke() {
        val prediction = predictCyclesUseCase()
        val validAnomalyStartDates = prediction.completedCycles
            .filter { it.isAnomaly }
            .map { it.startDate }
            .toSet()
        cyclePreferencesStore.pruneStaleAnomalyOverrides(validAnomalyStartDates)
    }
}
