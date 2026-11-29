package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.repository.PasscodeAttemptStore
import com.example.myfoodtracker.domain.repository.PasscodeLockStore
import com.example.myfoodtracker.domain.repository.UserRepository
import com.example.myfoodtracker.domain.security.LockoutPolicy
import com.example.myfoodtracker.domain.security.PasscodeLockoutException

/**
 * Verifies the current 4-digit PIN before disabling the optional Passcode Lock.
 */
class DisablePasscodeLockUseCase(
    private val userRepository: UserRepository,
    private val passcodeLockStore: PasscodeLockStore,
    private val attemptStore: PasscodeAttemptStore
) {
    operator fun invoke(profileId: String, currentPin: String): Result<Unit> = runCatching {
        val attemptState = attemptStore.getFailureState(profileId)
        if (attemptState != null) {
            val remainingWait = LockoutPolicy.remainingWaitSeconds(
                failureCount = attemptState.first,
                lastFailureAtMillis = attemptState.second,
                nowMillis = System.currentTimeMillis()
            )
            if (remainingWait > 0) {
                throw PasscodeLockoutException(remainingWait.toInt())
            }
        }

        if (currentPin.length != 4 || !currentPin.all { it.isDigit() }) {
            throw IllegalArgumentException(ERROR_INCORRECT_PASSCODE)
        }
        if (!userRepository.verifyPasscode(profileId, currentPin)) {
            attemptStore.recordFailure(profileId, System.currentTimeMillis())
            throw IllegalArgumentException(ERROR_INCORRECT_PASSCODE)
        }

        runCatching { attemptStore.reset(profileId) }
        passcodeLockStore.setLockedProfileId(null)
        passcodeLockStore.setPasscodeLockEnabled(false)
    }

    companion object {
        const val ERROR_INCORRECT_PASSCODE = "Incorrect passcode."
    }
}
