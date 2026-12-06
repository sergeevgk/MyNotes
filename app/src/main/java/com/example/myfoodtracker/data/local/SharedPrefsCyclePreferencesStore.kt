package com.example.myfoodtracker.data.local

import android.content.SharedPreferences
import com.example.myfoodtracker.domain.model.CycleDefaults
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import java.time.LocalDate

/**
 * SharedPreferences-backed [CyclePreferencesStore], following the [SharedPrefsPasscodeLockStore]
 * pattern: shared prefs singleton injection, commit() persistence, no Room schema involvement.
 */
class SharedPrefsCyclePreferencesStore(
    private val prefs: SharedPreferences
) : CyclePreferencesStore {

    override fun getBaselineCycleLength(): Int =
        runCatching {
            prefs.getInt(KEY_CYCLE_BASELINE_LENGTH_DAYS, CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS)
        }.getOrDefault(CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS)
            .coerceIn(CycleDefaults.MIN_CYCLE_LENGTH_DAYS, CycleDefaults.MAX_CYCLE_LENGTH_DAYS)

    override fun setBaselineCycleLength(days: Int) {
        val coerced = days.coerceIn(
            CycleDefaults.MIN_CYCLE_LENGTH_DAYS,
            CycleDefaults.MAX_CYCLE_LENGTH_DAYS
        )
        prefs.edit().putInt(KEY_CYCLE_BASELINE_LENGTH_DAYS, coerced).commit()
    }

    override fun getBaselinePeriodDuration(): Int =
        runCatching {
            prefs.getInt(KEY_CYCLE_BASELINE_PERIOD_DURATION_DAYS, CycleDefaults.DEFAULT_PERIOD_DURATION_DAYS)
        }.getOrDefault(CycleDefaults.DEFAULT_PERIOD_DURATION_DAYS)
            .coerceIn(CycleDefaults.MIN_PERIOD_DURATION_DAYS, CycleDefaults.MAX_PERIOD_DURATION_DAYS)

    override fun setBaselinePeriodDuration(days: Int) {
        val coerced = days.coerceIn(
            CycleDefaults.MIN_PERIOD_DURATION_DAYS,
            CycleDefaults.MAX_PERIOD_DURATION_DAYS
        )
        prefs.edit().putInt(KEY_CYCLE_BASELINE_PERIOD_DURATION_DAYS, coerced).commit()
    }

    override fun getIncludedAnomalyStartDates(): Set<LocalDate> {
        val raw = readRawAnomalySet() ?: return emptySet()
        // Defensive copy: the Set returned by getStringSet must never be mutated directly.
        return raw.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
    }

    override fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean) {
        // Defensive copy before mutation: getStringSet results are owned by SharedPreferences.
        val updated = readRawAnomalySet()?.toMutableSet() ?: mutableSetOf()
        if (included) {
            updated.add(cycleStartDate.toString())
        } else {
            updated.remove(cycleStartDate.toString())
        }
        prefs.edit().putStringSet(KEY_CYCLE_INCLUDED_ANOMALY_DATES, updated).commit()
    }

    override fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<LocalDate>) {
        val validIso = validCycleStartDates.map { it.toString() }.toSet()
        val updated = readRawAnomalySet()?.toMutableSet() ?: mutableSetOf()
        val pruned = updated.filterTo(mutableSetOf()) { it in validIso }
        if (pruned.size != updated.size) {
            prefs.edit().putStringSet(KEY_CYCLE_INCLUDED_ANOMALY_DATES, pruned).commit()
        }
    }

    private fun readRawAnomalySet(): Set<String>? =
        runCatching { prefs.getStringSet(KEY_CYCLE_INCLUDED_ANOMALY_DATES, null) }.getOrNull()

    companion object {
        const val KEY_CYCLE_BASELINE_LENGTH_DAYS = "cycle_baseline_length_days"
        const val KEY_CYCLE_BASELINE_PERIOD_DURATION_DAYS = "cycle_baseline_period_duration_days"
        const val KEY_CYCLE_INCLUDED_ANOMALY_DATES = "cycle_included_anomaly_dates"
    }
}
