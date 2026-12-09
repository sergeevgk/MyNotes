package com.example.myfoodtracker.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.usecase.EnsureImplicitLocalProfileUseCase
import com.example.myfoodtracker.domain.usecase.FakeAuthUserRepository
import com.example.myfoodtracker.domain.usecase.FakePasscodeLockStore
import com.example.myfoodtracker.domain.usecase.FakeSessionRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class PasscodeAuthViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var fakeUserRepository: FakeAuthUserRepository
    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var fakeLockStore: FakePasscodeLockStore
    private lateinit var viewModel: PasscodeAuthViewModel

    @Before
    fun setUp() {
        fakeUserRepository = FakeAuthUserRepository()
        fakeSessionRepository = FakeSessionRepository()
        fakeLockStore = FakePasscodeLockStore(initialEnabled = false)
        val ensureImplicitLocalProfileUseCase = EnsureImplicitLocalProfileUseCase(
            fakeUserRepository,
            fakeSessionRepository
        )
        viewModel = PasscodeAuthViewModel(
            ensureImplicitLocalProfileUseCase = ensureImplicitLocalProfileUseCase,
            passcodeLockStore = fakeLockStore,
            sessionRepository = fakeSessionRepository
        )
    }

    @Test
    fun checkLockState_whenLockDisabled_ensuresProfileAndEmitsAuthenticated() {
        fakeLockStore.setPasscodeLockEnabled(false)

        viewModel.checkLockState()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        val profile = (state as PasscodeAuthState.Authenticated).profile
        assertEquals(EnsureImplicitLocalProfileUseCase.DEFAULT_LOCAL_USERNAME, profile.username)
        assertEquals(profile, fakeSessionRepository.getActiveProfile())
    }

    @Test
    fun checkLockState_whenLockEnabled_emitsLocked() {
        fakeLockStore.setPasscodeLockEnabled(true)

        viewModel.checkLockState()

        assertTrue(viewModel.state.value is PasscodeAuthState.Locked)
    }

    @Test
    fun onUnlockSucceeded_setsActiveProfileAndEmitsAuthenticated() {
        val existing = fakeUserRepository.createProfile("Georgii", "", DailyGoal())
        fakeLockStore.setPasscodeLockEnabled(true)

        viewModel.onUnlockSucceeded()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        assertEquals(existing, (state as PasscodeAuthState.Authenticated).profile)
        assertEquals(existing, fakeSessionRepository.getActiveProfile())
        assertEquals(existing.id, fakeSessionRepository.getRememberedProfileId())
    }

    @Test
    fun onDeviceSecurityUnavailable_disablesLockAndEmitsAuthenticated() {
        val existing = fakeUserRepository.createProfile("Georgii", "", DailyGoal())
        fakeLockStore.setPasscodeLockEnabled(true)

        viewModel.onDeviceSecurityUnavailable()

        assertFalse(fakeLockStore.isPasscodeLockEnabled())
        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        assertEquals(existing, (state as PasscodeAuthState.Authenticated).profile)
        assertEquals(existing, fakeSessionRepository.getActiveProfile())
        assertEquals(existing.id, fakeSessionRepository.getRememberedProfileId())
    }
}
