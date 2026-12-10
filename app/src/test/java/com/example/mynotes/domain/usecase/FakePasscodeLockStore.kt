package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.repository.PasscodeLockStore

class FakePasscodeLockStore(initialEnabled: Boolean = false) : PasscodeLockStore {
    private var enabled = initialEnabled

    override fun isPasscodeLockEnabled(): Boolean = enabled

    override fun setPasscodeLockEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
}
