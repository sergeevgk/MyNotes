package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.repository.PasscodeLockStore

class FakePasscodeLockStore(initialEnabled: Boolean = false) : PasscodeLockStore {
    private var enabled = initialEnabled

    override fun isPasscodeLockEnabled(): Boolean = enabled

    override fun setPasscodeLockEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
}
