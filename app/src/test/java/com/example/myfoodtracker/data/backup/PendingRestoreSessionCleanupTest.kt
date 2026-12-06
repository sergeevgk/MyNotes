package com.example.myfoodtracker.data.backup

import android.content.SharedPreferences
import com.example.myfoodtracker.data.local.FakeSharedPreferences
import com.example.myfoodtracker.data.local.SharedPrefsPasscodeAttemptTracker
import com.example.myfoodtracker.data.local.SharedPrefsSessionStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure JVM tests (in-memory [FakeSharedPreferences], no Robolectric) for the
 * selective session cleanup after a database restore.
 *
 * All four stores — session, passcode lock, passcode attempt tracker and cycle
 * preferences — share the same `auth_session_prefs` file. The cleanup must
 * therefore remove ONLY `remembered_profile_id` and `lockout_*` keys and leave
 * every `cycle_baseline_*`, `cycle_included_anomaly_dates` and
 * `passcode_lock_*` key intact — a blanket `prefs.edit().clear()` would wipe
 * the user's cycle baselines and passcode lock setting on every restore.
 */
class PendingRestoreSessionCleanupTest {

    private lateinit var fakePrefs: FakeSharedPreferences

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        fakePrefs.edit()
            .putString("remembered_profile_id", "profile-1")
            .putInt("lockout_user1_count", 3)
            .putLong("lockout_user1_last_failure_at", 123_456L)
            .putBoolean("passcode_lock_enabled", true)
            .putString("passcode_locked_profile_id", "profile-1")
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
    fun removesAllLockoutKeys() {
        PendingRestoreApplier.clearSessionAndLockoutPrefs(fakePrefs)

        assertFalse(fakePrefs.all.containsKey("lockout_user1_count"))
        assertFalse(fakePrefs.all.containsKey("lockout_user1_last_failure_at"))
        assertEquals(0, fakePrefs.all.keys.count { it.startsWith(SharedPrefsPasscodeAttemptTracker.LOCKOUT_KEY_PREFIX) })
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
        assertEquals("profile-1", fakePrefs.getString("passcode_locked_profile_id", null))
    }

    @Test
    fun cleanupOnEmptyPrefs_isANoOp() {
        val emptyPrefs: SharedPreferences = FakeSharedPreferences()

        PendingRestoreApplier.clearSessionAndLockoutPrefs(emptyPrefs)

        assertTrue(emptyPrefs.all.isEmpty())
    }
}
