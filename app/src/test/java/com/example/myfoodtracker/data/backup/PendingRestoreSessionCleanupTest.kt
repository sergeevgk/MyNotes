package com.example.myfoodtracker.data.backup

import android.content.SharedPreferences
import com.example.myfoodtracker.data.local.FakeSharedPreferences
import com.example.myfoodtracker.data.local.SharedPrefsSessionStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure JVM tests (in-memory [FakeSharedPreferences], no Robolectric) for the
 * selective session cleanup after a database restore.
 */
class PendingRestoreSessionCleanupTest {

    private lateinit var fakePrefs: FakeSharedPreferences

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        fakePrefs.edit()
            .putString("remembered_profile_id", "profile-1")
            .putBoolean("passcode_lock_enabled", true)
            .putInt("cycle_baseline_length_days", 30)
            .putInt("cycle_baseline_period_duration_days", 6)
            .putStringSet("cycle_included_anomaly_dates", mutableSetOf("2026-11-01"))
            .commit()
    }

    @Test
    fun removesRememberedProfileId() {
        PendingRestoreApplier.clearSessionAndLockoutPrefs(fakePrefs)

        assertNull(SharedPrefsSessionStorage(fakePrefs).getRememberedProfileId())
    }

    @Test
    fun preservesCyclePreferencesKeys() {
        PendingRestoreApplier.clearSessionAndLockoutPrefs(fakePrefs)

        assertEquals(30, fakePrefs.getInt("cycle_baseline_length_days", -1))
        assertEquals(6, fakePrefs.getInt("cycle_baseline_period_duration_days", -1))
        assertEquals(
            setOf("2026-11-01"),
            fakePrefs.getStringSet("cycle_included_anomaly_dates", null)
        )
    }

    @Test
    fun preservesPasscodeLockKeys() {
        PendingRestoreApplier.clearSessionAndLockoutPrefs(fakePrefs)

        assertTrue(fakePrefs.getBoolean("passcode_lock_enabled", false))
    }

    @Test
    fun cleanupOnEmptyPrefs_isANoOp() {
        val emptyPrefs: SharedPreferences = FakeSharedPreferences()

        PendingRestoreApplier.clearSessionAndLockoutPrefs(emptyPrefs)

        assertTrue(emptyPrefs.all.isEmpty())
    }
}
