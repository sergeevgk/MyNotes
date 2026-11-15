package com.example.myfoodtracker.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.security.PasscodeHasher
import com.example.myfoodtracker.domain.usecase.AuthenticateUserUseCase
import com.example.myfoodtracker.domain.usecase.FakeAuthUserRepository
import com.example.myfoodtracker.domain.usecase.FakePasscodeAttemptStore
import com.example.myfoodtracker.domain.usecase.FakeSessionRepository
import com.example.myfoodtracker.domain.usecase.LogoutUseCase
import com.example.myfoodtracker.domain.usecase.RestoreRememberedSessionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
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
    private lateinit var authenticateUserUseCase: AuthenticateUserUseCase
    private lateinit var restoreRememberedSessionUseCase: RestoreRememberedSessionUseCase
    private lateinit var viewModel: PasscodeAuthViewModel

    private lateinit var user1: UserProfile
    private lateinit var user2: UserProfile

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeUserRepository = FakeAuthUserRepository()
        fakeSessionRepository = FakeSessionRepository()
        fakeAttemptStore = FakePasscodeAttemptStore()
        authenticateUserUseCase = AuthenticateUserUseCase(
            fakeUserRepository,
            fakeSessionRepository,
            fakeAttemptStore
        )
        restoreRememberedSessionUseCase = RestoreRememberedSessionUseCase(fakeSessionRepository)
        viewModel = PasscodeAuthViewModel(
            fakeUserRepository,
            authenticateUserUseCase,
            restoreRememberedSessionUseCase,
            fakeAttemptStore,
            LogoutUseCase(fakeSessionRepository),
            backgroundDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadProfiles_noProfiles_emitsNoProfilesState() {
        viewModel.loadProfiles()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.NoProfiles)
    }

    @Test
    fun loadProfiles_withProfiles_emitsContentWithFirstProfileSelected() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        user2 = fakeUserRepository.createProfile("Alex", PasscodeHasher.hashPasscode("5678"), DailyGoal())

        viewModel.loadProfiles()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        val content = state as PasscodeAuthState.Content
        assertEquals(2, content.profiles.size)
        assertEquals(user1.id, content.selectedProfile?.id)
        assertNull(content.passcodeError)
    }

    @Test
    fun selectProfile_changesSelectedProfileAndClearsError() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        user2 = fakeUserRepository.createProfile("Alex", PasscodeHasher.hashPasscode("5678", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("9999")
        advanceUntilIdle()
        val errorContent = viewModel.state.value as PasscodeAuthState.Content
        assertEquals("Incorrect passcode", errorContent.passcodeError)

        viewModel.selectProfile(user2.id)

        val updatedContent = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(user2.id, updatedContent.selectedProfile?.id)
        assertNull(updatedContent.passcodeError)
    }

    @Test
    fun authenticate_shortPasscode_setsPasscodeError() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("12")

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        val content = state as PasscodeAuthState.Content
        assertEquals("Incorrect passcode", content.passcodeError)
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
        assertEquals("Incorrect passcode", content.passcodeError)
        assertFalse(fakeSessionRepository.isLoggedIn())
        assertEquals(0, content.lockoutRemainingSeconds)
    }

    @Test
    fun authenticate_underLockout_mapsLockoutExceptionIntoState() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        // 1st wrong attempt: free (count 0 → 1)
        viewModel.authenticate("0000")
        advanceUntilIdle()
        var content = viewModel.state.value as PasscodeAuthState.Content
        assertEquals("Incorrect passcode", content.passcodeError)
        assertEquals(0, content.lockoutRemainingSeconds)

        // 2nd wrong attempt: still accepted (count 1 → 2)
        viewModel.authenticate("0000")
        advanceUntilIdle()
        content = viewModel.state.value as PasscodeAuthState.Content
        assertEquals("Incorrect passcode", content.passcodeError)
        assertEquals(0, content.lockoutRemainingSeconds)

        // 3rd attempt: locked (+1 s after 2nd failure) — mapped into the Content state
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
    fun loadProfiles_withRememberedProfile_emitsRestoredSessionGateWithoutNavigating() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        // Seed the persisted ID only, so the restored session is created by the ViewModel.
        fakeSessionRepository.seedRememberedProfile(user1.id)

        viewModel.loadProfiles()

        // Story 7.2 (3.4-D2): the remembered path now GATES on an explicit user
        // decision instead of emitting Authenticated silently.
        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.RestoredSession)
        val gateState = state as PasscodeAuthState.RestoredSession
        assertEquals(user1.id, gateState.profileId)
        assertEquals("Georgii", gateState.username)
        // The session IS activated, so "Continue" needs no passcode re-entry.
        assertTrue(fakeSessionRepository.isLoggedIn())
        assertEquals(user1.id, fakeSessionRepository.getActiveProfileId())
        assertEquals(user1.id, fakeSessionRepository.getRememberedProfileId())
    }

    @Test
    fun declineRestoredSession_clearsSessionAndRememberedIdThenReEmitsContent() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        user2 = fakeUserRepository.createProfile("Alex", PasscodeHasher.hashPasscode("5678"), DailyGoal())
        fakeSessionRepository.seedRememberedProfile(user1.id)
        viewModel.loadProfiles()
        assertTrue(viewModel.state.value is PasscodeAuthState.RestoredSession)

        viewModel.declineRestoredSession()

        // In-memory session cleared AND persisted remembered ID cleared.
        assertNull(fakeSessionRepository.getActiveProfile())
        assertNull(fakeSessionRepository.getRememberedProfileId())
        assertFalse(fakeSessionRepository.isLoggedIn())
        // Back to the normal profile/passcode selection.
        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        val content = state as PasscodeAuthState.Content
        assertEquals(2, content.profiles.size)
        assertEquals(user1.id, content.selectedProfile?.id)
    }

    @Test
    fun loadProfiles_withStaleRememberedProfile_clearsRememberedSessionAndEmitsContent() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        // Remember a profile ID that doesn't exist in the database.
        fakeSessionRepository.seedRememberedProfile("deleted-user-id")

        viewModel.loadProfiles()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        assertNull(fakeSessionRepository.getRememberedProfileId())
        assertFalse(fakeSessionRepository.isLoggedIn())
    }

    @Test
    fun authenticate_withRememberDeviceTrue_authenticatesAndPersistsRememberedProfile() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("1234", rememberDevice = true)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        assertEquals(user1.id, fakeSessionRepository.getRememberedProfileId())
    }

    @Test
    fun authenticate_withRememberDeviceFalse_authenticatesWithoutPersistingRememberedProfile() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("1234", rememberDevice = false)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Authenticated)
        assertNull(fakeSessionRepository.getRememberedProfileId())
    }

    @Test
    fun authenticate_emitsIsAuthenticatingBeforeBackgroundCompletes() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("1234")

        // Before background dispatcher runs, UI state must immediately show isAuthenticating = true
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
        // Second call while first is still in flight must be ignored (not overwrite with wrong PIN)
        viewModel.authenticate("0000")
        advanceUntilIdle()

        assertTrue(viewModel.state.value is PasscodeAuthState.Authenticated)
    }

    @Test
    fun authenticate_profileSwitchedMidFlight_ignoresStaleResult() = runTest(testDispatcher) {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234", iterations = 1_000), DailyGoal())
        user2 = fakeUserRepository.createProfile("Alex", PasscodeHasher.hashPasscode("5678", iterations = 1_000), DailyGoal())
        viewModel.loadProfiles()

        viewModel.authenticate("1234")
        viewModel.selectProfile(user2.id)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is PasscodeAuthState.Content)
        val content = state as PasscodeAuthState.Content
        assertEquals(user2.id, content.selectedProfile?.id)
        assertFalse(content.isAuthenticating)
    }
    @Test
    fun loadProfiles_profileUnderLockout_setsLockoutRemainingSecondsProactively() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        // Seed 3 failures -> +5s delay owed
        fakeAttemptStore.seedFailures(user1.id, 3, System.currentTimeMillis())

        viewModel.loadProfiles()

        val state = viewModel.state.value as PasscodeAuthState.Content
        assertTrue(state.lockoutRemainingSeconds > 0)
        assertNull(state.passcodeError)
    }

    @Test
    fun selectProfile_cleansesLockoutStateAndDoesNotContaminateOtherProfile() {
        user1 = fakeUserRepository.createProfile("Georgii", PasscodeHasher.hashPasscode("1234"), DailyGoal())
        user2 = fakeUserRepository.createProfile("Anna", PasscodeHasher.hashPasscode("5678"), DailyGoal())
        // User1 is locked out
        fakeAttemptStore.seedFailures(user1.id, 3, System.currentTimeMillis())

        viewModel.loadProfiles()
        var state = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(user1.id, state.selectedProfile?.id)
        assertTrue(state.lockoutRemainingSeconds > 0)

        // Select User2 -> lockout must NOT carry over
        viewModel.selectProfile(user2.id)
        state = viewModel.state.value as PasscodeAuthState.Content
        assertEquals(user2.id, state.selectedProfile?.id)
        assertEquals(0, state.lockoutRemainingSeconds)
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
}
