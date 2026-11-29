package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.repository.PasscodeAttemptStore
import com.example.myfoodtracker.domain.repository.PasscodeLockStore
import com.example.myfoodtracker.domain.repository.UserRepository
import com.example.myfoodtracker.domain.security.PasscodeHasher

/**
 * Validates and hashes a new 4-digit PIN, persists it on the active profile,
 * and enables the optional Passcode Lock.
 */
class EnablePasscodeLockUseCase(
    private val userRepository: UserRepository,
    private val passcodeLockStore: PasscodeLockStore,
    private val attemptStore: PasscodeAttemptStore
) {
    operator fun invoke(profileId: String, pin: String, confirmPin: String): Result<Unit> {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException(ERROR_INVALID_PIN_LENGTH))
        }
        if (pin != confirmPin) {
            return Result.failure(IllegalArgumentException(ERROR_PIN_MISMATCH))
        }

        return runCatching {
            val hash = PasscodeHasher.hashPasscode(pin)
            val updated = userRepository.updatePasscodeHash(profileId, hash)
            if (!updated) {
                throw IllegalStateException(ERROR_PROFILE_NOT_FOUND)
            }
            runCatching { attemptStore.reset(profileId) }
            passcodeLockStore.setLockedProfileId(profileId)
            passcodeLockStore.setPasscodeLockEnabled(true)
        }
    }

    companion object {
        const val ERROR_INVALID_PIN_LENGTH = "Passcode must be 4 digits."
        const val ERROR_PIN_MISMATCH = "Passcodes do not match."
        const val ERROR_PROFILE_NOT_FOUND = "Profile not found."
    }
}
