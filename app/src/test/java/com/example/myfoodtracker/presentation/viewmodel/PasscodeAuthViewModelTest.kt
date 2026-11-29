package com.example.myfoodtracker.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.security.PasscodeHasher
import com.example.myfoodtracker.domain.usecase.AuthenticateUserUseCase
import com.example.myfoodtracker.domain.usecase.EnsureImplicitLocalProfileUseCase
import com.example.myfoodtracker.domain.usecase.FakeAuthUserRepository
import com.example.myfoodtracker.domain.usecase.FakePasscodeAttemptStore
import com.example.myfoodtracker.domain.usecase.FakePasscodeLockStore
import com.example.myfoodtracker.domain.usecase.FakeSessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PasscodeAuthViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeUserRepository: FakeAuthUserRepository
    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var fakeAttemptStore: FakePasscodeAttemptStore
    private lateinit var fakeLockStore: FakePasscodeLockStore
    private lateinit var authenticateUserUseCase: AuthenticateUserUseCase
    private lateinit var ensureImplicitLocalProfileUseCase: EnsureImplicitLocalProfileUseCase
    private lateinit var viewModel: PasscodeAuthViewModel

    private lateinit var user1: UserProfile

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeUserRepository = FakeAuthUserRepository()
        fakeSessionRepository = FakeSessionRepository()
        fakeAttemptStore = FakePasscodeAttemptStore()
        fakeLockStore = FakePasscodeLockStore(initialEnabled = true)
        authenticateUserUseCase = AuthenticateUserUseCase(
            fakeUserRepository,
            fakeSessionRepository,
            fakeAttemptStore
        )
        ensureImplicitLocalProfileUseCase = EnsureImplicitLocalProfileUseCase(
            fakeUserRepository,
            fakeSessionRepository
        )
        viewModel = PasscodeAuthViewModel(
            fakeUserRepository,
            authenticateUserUseCase,
            fakeAttemptStore,
            fakeLockStore,
            ensureImplicitLocalProfileUseCase,
            backgroundDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadProfiles_whenLockDisabledAndNoProfiles_createsImplicitProfileAndAuthenticates() {
        fakeLockStore.setPasscodeLockEnabled(false)

        viewModel.loadProfiles()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        val auth = state as PasscodeAuthState.Authenticated
        assertEquals(EnsureImplicitLocalProfileUseCase.DEFAULT_LOCAL_USERNAME, auth.profile.username)
        assertTrue(fakeSessionRepository.isLoggedIn())
    }

    @Test
    fun loadProfiles_whenLockDisabledAndExistingProfile_activatesAndAuthenticates() {
        fakeLockStore.setPasscodeLockEnabled(false)
        user1 = fakeUserRepository.createProfile("Georgii", "hash", DailyGoal())

        viewModel.loadProfiles()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        assertEquals(user1.id, (state as PasscodeAuthState.Authenticated).profile.id)
        assertTrue(fakeSessionRepository.isLoggedIn())
    }

    @Test
    fun loadProfiles_whenLockEnabledAndNoProfiles_emitsNoProfilesState() {
        viewModel.loadProfiles()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.NoProfiles)
    }

    @Test
    fun loadProfiles_whenLockEnabledWithProfiles_emitsContentWithFirstProfileSelected() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())

        viewModel.loadProfiles()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        val content = state as PasscodeAuthState.Content
        assertEquals(1, content.profiles.size)
        assertEquals(user1.id, content.selectedProfile?.id)
        assertNull(content.passcodeError)
    }

    @Test
    fun authenticate_shortPasscode_setsPasscodeError() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("12")

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        val content = state as PasscodeAuthState.Content
        assertEquals(PasscodeAuthViewModel.ERROR_INCORRECT_PASSCODE, content.passcodeError)
    }

    @Test
    fun authenticate_incorrectPasscode_setsPasscodeErrorWithoutLockout() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("0000")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        val content = state as PasscodeAuthState.Content
        assertEquals(PasscodeAuthViewModel.ERROR_INCORRECT_PASSCODE, content.passcodeError)
        assertFalse(fakeSessionRepository.isLoggedIn())
        assertEquals(0, content.lockoutRemainingSeconds)
    }

    @Test
    fun authenticate_underLockout_mapsLockoutExceptionIntoState() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("0000")
        advanceUntilIdle()
        var content = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(PasscodeAuthViewModel.ERROR_INCORRECT_PASSCODE, content.passcodeError)
        assertEquals(0, content.lockoutRemainingSeconds)

        viewModel.authenticate("0000")
        advanceUntilIdle()
        content = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(PasscodeAuthViewModel.ERROR_INCORRECT_PASSCODE, content.passcodeError)
        assertEquals(0, content.lockoutRemainingSeconds)

        viewModel.authenticate("0000")
        advanceUntilIdle()
        content = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(1, content.lockoutRemainingSeconds)
        assertNull(content.passcodeError)
        assertFalse(content.isAuthenticating)
    }

    @Test
    fun authenticate_correctPasscode_emitsAuthenticatedState() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("1234")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        val authState = state as PasscodeAuthState.Authenticated
        assertEquals(user1.id, authState.profile.id)
        assertTrue(fakeSessionRepository.isLoggedIn())
        assertEquals(user1.id, fakeSessionRepository.getActiveProfileId())
    }

    @Test
    fun authenticate_emitsIsAuthenticatingBeforeBackgroundCompletes() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("1234")

        val loadingState = viewModel.state.value as PasscodeAuthState.Content
        assertTrue(loadingState.isAuthenticating)
        assertNull(loadingState.passcodeError)

        advanceUntilIdle()

        assertTrue(viewModel.state.value is PasscodeAuthState.Authenticated)
    }

    @Test
    fun authenticate_whileAlreadyAuthenticating_ignoresDuplicateSubmission() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("1234")
        viewModel.authenticate("0000")
        advanceUntilIdle()

        assertTrue(viewModel.state.value is PasscodeAuthState.Authenticated)
    }

    @Test
    fun loadProfiles_profileUnderLockout_setsLockoutRemainingSecondsProactively() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        fakeAttemptStore.seedFailures(user1.id, 3, System.currentTimeMillis())

        viewModel.loadProfiles()

        val state = viewModel.state.value as PasscodeAuthState.Content
        assertTrue(state.lockoutRemainingSeconds > 0)
        assertNull(state.passcodeError)
    }

    @Test
    fun clearLockout_resetsLockoutRemainingSeconds() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        fakeAttemptStore.seedFailures(user1.id, 3, System.currentTimeMillis())
        viewModel.loadProfiles()

        var state = viewModel.state.value as PasscodeAuthState.Content
        assertTrue(state.lockoutRemainingSeconds > 0)

        viewModel.clearLockout()
        state = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(0, state.lockoutRemainingSeconds)
    }

    @Test
    fun loadProfiles_whenLockEnabledAndProfileHasBlankHash_recoversAndAuthenticates() {
        fakeUserRepository.createProfile("MyNotes", "", DailyGoal())
        fakeLockStore.setPasscodeLockEnabled(true)

        viewModel.loadProfiles()

        assertTrue(viewModel.state.value is PasscodeAuthState.Authenticated)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun loadProfiles_whenLockEnabledWithMultipleProfiles_prefersLockedProfileId() {
        val first = fakeUserRepository.createProfile("First", PasscodeHasher.hashPasscode("1111", iterations = 1_000), DailyGoal())
        val second = fakeUserRepository.createProfile("Second", PasscodeHasher.hashPasscode("2222", iterations = 1_000), DailyGoal())
        fakeLockStore.setLockedProfileId(second.id)

        viewModel.loadProfiles()

        val content = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(second.id, content.selectedProfile?.id)
        assertTrue(first.id != content.selectedProfile?.id)
    }

    @Test
    fun loadProfiles_whileAuthenticating_doesNotClobberInFlightVerification() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()
        viewModel.authenticate("1234")

        // Simulate onResume() calling loadProfiles() mid-KDF
        viewModel.loadProfiles()

        val midState = viewModel.state.value as PasscodeAuthState.Content
        assertTrue(midState.isAuthenticating)

        advanceUntilIdle()
        assertTrue(viewModel.state.value is PasscodeAuthState.Authenticated)
    }
}
