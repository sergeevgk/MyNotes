package com.example.myfoodtracker.domain.repository

import java.time.LocalDate

/**
 * Cold-start baseline and anomaly-override preferences for the cycle prediction engine.
 * Backed by SharedPreferences (AD-11): no Room schema involvement.
 */
interface CyclePreferencesStore {
    fun getBaselineCycleLength(): Int
    fun setBaselineCycleLength(days: Int)
    fun getBaselinePeriodDuration(): Int
    fun setBaselinePeriodDuration(days: Int)

    /** Start dates of anomalous cycles the user explicitly re-included in the prediction. */
    fun getIncludedAnomalyStartDates(): Set<LocalDate>
    fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean)

    /** Removes overrides for cycle start dates that no longer exist among valid cycles. */
    fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<LocalDate>)
}
