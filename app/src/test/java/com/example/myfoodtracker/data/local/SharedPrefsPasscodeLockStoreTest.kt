package com.example.myfoodtracker.data.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SharedPrefsPasscodeLockStoreTest {

    private lateinit var fakePrefs: FakeSharedPreferences
    private lateinit var store: SharedPrefsPasscodeLockStore

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        store = SharedPrefsPasscodeLockStore(fakePrefs)
    }

    @Test
    fun isPasscodeLockEnabled_defaultsToFalse() {
        assertFalse(store.isPasscodeLockEnabled())
    }

    @Test
    fun setPasscodeLockEnabled_persistsTrueAndFalse() {
        store.setPasscodeLockEnabled(true)
        assertTrue(store.isPasscodeLockEnabled())

        store.setPasscodeLockEnabled(false)
        assertFalse(store.isPasscodeLockEnabled())
    }
}
