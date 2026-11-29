package com.example.myfoodtracker.presentation.ui.settings.model

/**
 * The active profile and security state shown in Settings & Data.
 * Pure JVM — no Android imports.
 */
data class SettingsUiState(
    val username: String,
    val profileId: String,
    val isPasscodeLockEnabled: Boolean = false
)

sealed class PasscodeToggleState {
    object Idle : PasscodeToggleState()
    object Processing : PasscodeToggleState()
    data class Toggled(val enabled: Boolean) : PasscodeToggleState()
    data class Error(val message: String) : PasscodeToggleState()
    data class Lockout(val remainingSeconds: Int) : PasscodeToggleState()
}
