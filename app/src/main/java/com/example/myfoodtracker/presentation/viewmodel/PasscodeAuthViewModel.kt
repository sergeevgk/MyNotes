package com.example.myfoodtracker.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.repository.PasscodeAttemptStore
import com.example.myfoodtracker.domain.repository.PasscodeLockStore
import com.example.myfoodtracker.domain.repository.UserRepository
import com.example.myfoodtracker.domain.security.LockoutPolicy
import com.example.myfoodtracker.domain.security.PasscodeLockoutException
import com.example.myfoodtracker.domain.usecase.AuthenticateUserUseCase
import com.example.myfoodtracker.domain.usecase.EnsureImplicitLocalProfileUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class PasscodeAuthState {
    object Loading : PasscodeAuthState()
    object NoProfiles : PasscodeAuthState()
    data class Content(
        val profiles: List<UserProfile>,
        val selectedProfile: UserProfile?,
        val passcodeError: String? = null,
        val isAuthenticating: Boolean = false,
        /** Non-zero while a failed-attempt lockout wait is running (VM stays Context-free). */
        val lockoutRemainingSeconds: Int = 0
    ) : PasscodeAuthState()
    data class Authenticated(val profile: UserProfile) : PasscodeAuthState()
}

class PasscodeAuthViewModel(
    private val userRepository: UserRepository,
    private val authenticateUserUseCase: AuthenticateUserUseCase,
    private val attemptStore: PasscodeAttemptStore,
    private val passcodeLockStore: PasscodeLockStore,
    private val ensureImplicitLocalProfileUseCase: EnsureImplicitLocalProfileUseCase,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _state = MutableLiveData<PasscodeAuthState>(PasscodeAuthState.Loading)
    val state: LiveData<PasscodeAuthState> = _state

    fun loadProfiles() {
        val currentContent = _state.value as? PasscodeAuthState.Content
        if (currentContent?.isAuthenticating == true) {
            return
        }

        if (!passcodeLockStore.isPasscodeLockEnabled()) {
            val implicitProfile = ensureImplicitLocalProfileUseCase()
            _state.value = PasscodeAuthState.Authenticated(implicitProfile)
            return
        }

        val profiles = userRepository.getProfiles()
        if (profiles.isEmpty()) {
            _state.value = PasscodeAuthState.NoProfiles
            return
        }

        val currentSelectedId = currentContent?.selectedProfile?.id
        val lockedProfileId = passcodeLockStore.getLockedProfileId()
        val selectedProfile = profiles.find { it.id == currentSelectedId }
            ?: profiles.find { it.id == lockedProfileId }
            ?: profiles.firstOrNull { userRepository.hasPasscodeHash(it.id) }
            ?: profiles.first()

        // Guard against permanent lockout if a pre-lock DB backup (empty passcode_hash)
        // was restored while SharedPreferences still had passcode_lock_enabled = true.
        if (!userRepository.hasPasscodeHash(selectedProfile.id)) {
            passcodeLockStore.setLockedProfileId(null)
            passcodeLockStore.setPasscodeLockEnabled(false)
            val implicitProfile = ensureImplicitLocalProfileUseCase()
            _state.value = PasscodeAuthState.Authenticated(implicitProfile)
            return
        }

        val remainingWait = calculateLockoutRemaining(selectedProfile.id)
        val preservedError = if (remainingWait == 0 && currentSelectedId == selectedProfile.id) {
            currentContent?.passcodeError
        } else {
            null
        }

        _state.value = PasscodeAuthState.Content(
            profiles = profiles,
            selectedProfile = selectedProfile,
            passcodeError = preservedError,
            isAuthenticating = false,
            lockoutRemainingSeconds = remainingWait
        )
    }

    fun authenticate(passcode: String, rememberDevice: Boolean = false) {
        val currentState = _state.value as? PasscodeAuthState.Content ?: return
        if (currentState.isAuthenticating) return
        val selectedProfile = currentState.selectedProfile ?: return

        val remainingWait = calculateLockoutRemaining(selectedProfile.id)
        if (remainingWait > 0) {
            _state.value = currentState.copy(
                isAuthenticating = false,
                passcodeError = null,
                lockoutRemainingSeconds = remainingWait
            )
            return
        }

        if (passcode.length != 4 || !passcode.all { it.isDigit() }) {
            _state.value = currentState.copy(
                passcodeError = ERROR_INCORRECT_PASSCODE,
                lockoutRemainingSeconds = 0
            )
            return
        }

        _state.value = currentState.copy(isAuthenticating = true, passcodeError = null)

        val targetProfileId = selectedProfile.id
        viewModelScope.launch {
            val result = withContext(backgroundDispatcher) {
                authenticateUserUseCase(targetProfileId, passcode, rememberDevice)
            }
            val latestContent = _state.value as? PasscodeAuthState.Content ?: return@launch
            if (latestContent.selectedProfile?.id != targetProfileId) {
                _state.value = latestContent.copy(isAuthenticating = false)
                return@launch
            }

            result.fold(
                onSuccess = { profile ->
                    _state.value = PasscodeAuthState.Authenticated(profile)
                },
                onFailure = { error ->
                    if (error is PasscodeLockoutException) {
                        _state.value = latestContent.copy(
                            isAuthenticating = false,
                            passcodeError = null,
                            lockoutRemainingSeconds = error.remainingSeconds
                        )
                    } else {
                        _state.value = latestContent.copy(
                            isAuthenticating = false,
                            passcodeError = ERROR_INCORRECT_PASSCODE,
                            lockoutRemainingSeconds = 0
                        )
                    }
                }
            )
        }
    }

    fun clearError() {
        val currentState = _state.value as? PasscodeAuthState.Content ?: return
        if (currentState.passcodeError != null) {
            _state.value = currentState.copy(passcodeError = null)
        }
    }

    fun clearLockout() {
        val currentState = _state.value as? PasscodeAuthState.Content ?: return
        if (currentState.lockoutRemainingSeconds > 0) {
            _state.value = currentState.copy(lockoutRemainingSeconds = 0)
        }
    }

    private fun calculateLockoutRemaining(profileId: String): Int {
        val attemptState = attemptStore.getFailureState(profileId) ?: return 0
        return LockoutPolicy.remainingWaitSeconds(
            failureCount = attemptState.first,
            lastFailureAtMillis = attemptState.second,
            nowMillis = System.currentTimeMillis()
        ).toInt()
    }

    companion object {
        const val ERROR_INCORRECT_PASSCODE = "Incorrect passcode."
    }
}
