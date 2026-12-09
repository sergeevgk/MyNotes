package com.example.myfoodtracker.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.repository.PasscodeLockStore
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.example.myfoodtracker.domain.usecase.EnsureImplicitLocalProfileUseCase

sealed class PasscodeAuthState {
    object Locked : PasscodeAuthState()
    data class Authenticated(val profile: UserProfile) : PasscodeAuthState()
}

class PasscodeAuthViewModel(
    private val ensureImplicitLocalProfileUseCase: EnsureImplicitLocalProfileUseCase,
    private val passcodeLockStore: PasscodeLockStore,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _state = MutableLiveData<PasscodeAuthState>()
    val state: LiveData<PasscodeAuthState> = _state

    fun checkLockState() {
        if (!passcodeLockStore.isPasscodeLockEnabled()) {
            val profile = ensureImplicitLocalProfileUseCase()
            _state.value = PasscodeAuthState.Authenticated(profile)
        } else {
            _state.value = PasscodeAuthState.Locked
        }
    }

    fun onUnlockSucceeded() {
        val profile = ensureImplicitLocalProfileUseCase()
        sessionRepository.setActiveProfile(profile, rememberDevice = true)
        _state.value = PasscodeAuthState.Authenticated(profile)
    }

    fun onDeviceSecurityUnavailable() {
        passcodeLockStore.setPasscodeLockEnabled(false)
        onUnlockSucceeded()
    }
}
