package com.example.myfoodtracker.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class SharedPrefsCyclePreferencesStoreTest {

    private lateinit var fakePrefs: FakeSharedPreferences
    private lateinit var store: SharedPrefsCyclePreferencesStore

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        store = SharedPrefsCyclePreferencesStore(fakePrefs)
    }

    @Test
    fun getBaselineCycleLength_defaultsTo28() {
        assertEquals(28, store.getBaselineCycleLength())
    }

    @Test
    fun getBaselinePeriodDuration_defaultsTo5() {
        assertEquals(5, store.getBaselinePeriodDuration())
    }

    @Test
    fun setBaselineCycleLength_persistsValue() {
        store.setBaselineCycleLength(30)
        assertEquals(30, store.getBaselineCycleLength())
    }

    @Test
    fun setBaselineCycleLength_coercesIntoValidRange() {
        store.setBaselineCycleLength(5)
        assertEquals(18, store.getBaselineCycleLength())

        store.setBaselineCycleLength(200)
        assertEquals(60, store.getBaselineCycleLength())
    }

    @Test
    fun setBaselinePeriodDuration_persistsValue() {
        store.setBaselinePeriodDuration(4)
        assertEquals(4, store.getBaselinePeriodDuration())
    }

    @Test
    fun setBaselinePeriodDuration_coercesIntoValidRange() {
        store.setBaselinePeriodDuration(0)
        assertEquals(1, store.getBaselinePeriodDuration())

        store.setBaselinePeriodDuration(30)
        assertEquals(15, store.getBaselinePeriodDuration())
    }

    @Test
    fun getIncludedAnomalyStartDates_defaultsToEmptySet() {
        assertEquals(emptySet<LocalDate>(), store.getIncludedAnomalyStartDates())
    }

    @Test
    fun setAnomalyIncluded_addsAndRemovesIsoDate() {
        val date = LocalDate.of(2026, 11, 1)

        store.setAnomalyIncluded(date, true)
        assertEquals(setOf(date), store.getIncludedAnomalyStartDates())

        store.setAnomalyIncluded(date, false)
        assertEquals(emptySet<LocalDate>(), store.getIncludedAnomalyStartDates())
    }

    @Test
    fun getIncludedAnomalyStartDates_ignoresUnparseableStoredEntries() {
        fakePrefs.edit()
            .putStringSet(
                SharedPrefsCyclePreferencesStore.KEY_CYCLE_INCLUDED_ANOMALY_DATES,
                mutableSetOf("2026-11-01", "not-a-date")
            ).commit()

        assertEquals(setOf(LocalDate.of(2026, 11, 1)), store.getIncludedAnomalyStartDates())
    }

    @Test
    fun pruneStaleAnomalyOverrides_retainsOnlyValidCycleStartDates() {
        val valid = LocalDate.of(2026, 11, 1)
        val stale = LocalDate.of(2026, 9, 15)
        store.setAnomalyIncluded(valid, true)
        store.setAnomalyIncluded(stale, true)

        store.pruneStaleAnomalyOverrides(setOf(valid, LocalDate.of(2026, 12, 1)))

        assertEquals(setOf(valid), store.getIncludedAnomalyStartDates())
    }

    @Test
    fun pruneStaleAnomalyOverrides_keepsStoreUntouchedWhenNothingIsStale() {
        val valid = LocalDate.of(2026, 11, 1)
        store.setAnomalyIncluded(valid, true)

        var editCalls = 0
        val countingPrefs = object : android.content.SharedPreferences by fakePrefs {
            override fun edit(): android.content.SharedPreferences.Editor {
                editCalls++
                return fakePrefs.edit()
            }
        }
        val countingStore = SharedPrefsCyclePreferencesStore(countingPrefs)

        countingStore.pruneStaleAnomalyOverrides(setOf(valid))

        assertEquals(0, editCalls)
        assertEquals(setOf(valid), countingStore.getIncludedAnomalyStartDates())
    }

    @Test
    fun getters_clampOutOfRangeStoredValuesOnRead() {
        fakePrefs.edit()
            .putInt(SharedPrefsCyclePreferencesStore.KEY_CYCLE_BASELINE_LENGTH_DAYS, 5)
            .putInt(SharedPrefsCyclePreferencesStore.KEY_CYCLE_BASELINE_PERIOD_DURATION_DAYS, 99)
            .commit()

        assertEquals(18, store.getBaselineCycleLength())
        assertEquals(15, store.getBaselinePeriodDuration())
    }

    @Test
    fun getters_recoverSafelyFromCorruptWrongTypeEntries() {
        fakePrefs.edit()
            .putString(SharedPrefsCyclePreferencesStore.KEY_CYCLE_BASELINE_LENGTH_DAYS, "corrupt")
            .putString(SharedPrefsCyclePreferencesStore.KEY_CYCLE_BASELINE_PERIOD_DURATION_DAYS, "corrupt")
            .putInt(SharedPrefsCyclePreferencesStore.KEY_CYCLE_INCLUDED_ANOMALY_DATES, 12345)
            .commit()

        assertEquals(28, store.getBaselineCycleLength())
        assertEquals(5, store.getBaselinePeriodDuration())
        assertEquals(emptySet<LocalDate>(), store.getIncludedAnomalyStartDates())
    }

    @Test
    fun persistedValuesSurviveStoreReconstructionFromSamePrefs() {
        store.setBaselineCycleLength(32)
        store.setBaselinePeriodDuration(6)
        val date = LocalDate.of(2026, 10, 5)
        store.setAnomalyIncluded(date, true)

        val reloaded = SharedPrefsCyclePreferencesStore(fakePrefs)

        assertEquals(32, reloaded.getBaselineCycleLength())
        assertEquals(6, reloaded.getBaselinePeriodDuration())
        assertTrue(reloaded.getIncludedAnomalyStartDates().contains(date))
        assertFalse(reloaded.getIncludedAnomalyStartDates().isEmpty())
    }
}
