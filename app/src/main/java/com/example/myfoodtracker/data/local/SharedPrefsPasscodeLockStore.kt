package com.example.myfoodtracker.data.local

import android.content.SharedPreferences
import com.example.myfoodtracker.domain.repository.PasscodeLockStore

class SharedPrefsPasscodeLockStore(
    private val prefs: SharedPreferences
) : PasscodeLockStore {

    override fun isPasscodeLockEnabled(): Boolean =
        prefs.getBoolean(KEY_PASSCODE_LOCK_ENABLED, false)

    override fun setPasscodeLockEnabled(enabled: Boolean) {
        // commit() ensures lock state survives abrupt process death.
        prefs.edit().putBoolean(KEY_PASSCODE_LOCK_ENABLED, enabled).commit()
    }

    override fun getLockedProfileId(): String? =
        prefs.getString(KEY_LOCKED_PROFILE_ID, null)

    override fun setLockedProfileId(profileId: String?) {
        prefs.edit().apply {
            if (profileId == null) remove(KEY_LOCKED_PROFILE_ID)
            else putString(KEY_LOCKED_PROFILE_ID, profileId)
        }.commit()
    }

    companion object {
        const val KEY_PASSCODE_LOCK_ENABLED = "passcode_lock_enabled"
        const val KEY_LOCKED_PROFILE_ID = "passcode_locked_profile_id"
    }
}
