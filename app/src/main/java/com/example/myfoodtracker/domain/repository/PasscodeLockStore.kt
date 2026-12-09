package com.example.myfoodtracker.domain.repository

/**
 * Persists whether the optional App Lock is enabled on this device.
 * Defaults to `false` (off) for both fresh and migrated installs.
 */
interface PasscodeLockStore {
    fun isPasscodeLockEnabled(): Boolean
    fun setPasscodeLockEnabled(enabled: Boolean)
}
