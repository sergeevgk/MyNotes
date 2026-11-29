package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.repository.PasscodeLockStore
import com.example.myfoodtracker.domain.security.PasscodeHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakePasscodeLockStore(initialEnabled: Boolean = false) : PasscodeLockStore {
    private var enabled = initialEnabled
    private var lockedProfileId: String? = null
    override fun isPasscodeLockEnabled(): Boolean = enabled
    override fun setPasscodeLockEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
    override fun getLockedProfileId(): String? = lockedProfileId
    override fun setLockedProfileId(profileId: String?) {
        this.lockedProfileId = profileId
    }
}

class PasscodeLockUseCasesTest {

    private lateinit var fakeUserRepository: FakeAuthUserRepository
    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var fakeAttemptStore: FakePasscodeAttemptStore
    private lateinit var fakeLockStore: FakePasscodeLockStore
    private lateinit var ensureImplicitLocalProfile: EnsureImplicitLocalProfileUseCase
    private lateinit var enablePasscodeLock: EnablePasscodeLockUseCase
    private lateinit var disablePasscodeLock: DisablePasscodeLockUseCase

    @Before
    fun setUp() {
        fakeUserRepository = FakeAuthUserRepository()
        fakeSessionRepository = FakeSessionRepository()
        fakeAttemptStore = FakePasscodeAttemptStore()
        fakeLockStore = FakePasscodeLockStore(false)
        ensureImplicitLocalProfile = EnsureImplicitLocalProfileUseCase(
            fakeUserRepository,
            fakeSessionRepository
        )
        enablePasscodeLock = EnablePasscodeLockUseCase(
            fakeUserRepository,
            fakeLockStore,
            fakeAttemptStore
        )
        disablePasscodeLock = DisablePasscodeLockUseCase(
            fakeUserRepository,
            fakeLockStore,
            fakeAttemptStore
        )
    }

    @Test
    fun ensureImplicitLocalProfile_whenEmpty_createsAndActivatesDefaultProfile() {
        val profile = ensureImplicitLocalProfile()

        assertEquals(EnsureImplicitLocalProfileUseCase.DEFAULT_LOCAL_USERNAME, profile.username)
        assertEquals(profile, fakeSessionRepository.getActiveProfile())
        assertEquals(1, fakeUserRepository.getProfiles().size)
    }

    @Test
    fun ensureImplicitLocalProfile_whenExisting_activatesExistingWithoutCreatingDuplicate() {
        val existing = fakeUserRepository.createProfile("Georgii", "hash", DailyGoal())

        val profile = ensureImplicitLocalProfile()

        assertEquals(existing.id, profile.id)
        assertEquals(existing, fakeSessionRepository.getActiveProfile())
        assertEquals(1, fakeUserRepository.getProfiles().size)
    }

    @Test
    fun enablePasscodeLock_matchingFourDigits_updatesHashAndEnablesLock() {
        val profile = fakeUserRepository.createProfile("MyNotes", "", DailyGoal())

        val result = enablePasscodeLock(profile.id, "2580", "2580")

        assertTrue(result.isSuccess)
        assertTrue(fakeLockStore.isPasscodeLockEnabled())
        assertTrue(fakeUserRepository.verifyPasscode(profile.id, "2580"))
    }

    @Test
    fun enablePasscodeLock_mismatch_failsAndKeepsLockDisabled() {
        val profile = fakeUserRepository.createProfile("MyNotes", "", DailyGoal())

        val result = enablePasscodeLock(profile.id, "2580", "2581")

        assertTrue(result.isFailure)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun enablePasscodeLock_nonFourDigits_failsAndKeepsLockDisabled() {
        val profile = fakeUserRepository.createProfile("MyNotes", "", DailyGoal())

        val result = enablePasscodeLock(profile.id, "12", "12")

        assertTrue(result.isFailure)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun disablePasscodeLock_correctCurrentPin_disablesLock() {
        val profile = fakeUserRepository.createProfile(
            "MyNotes",
            PasscodeHasher.hashPasscode("1234"),
            DailyGoal()
        )
        fakeLockStore.setPasscodeLockEnabled(true)

        val result = disablePasscodeLock(profile.id, "1234")

        assertTrue(result.isSuccess)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun disablePasscodeLock_incorrectPin_failsAndKeepsLockEnabled() {
        val profile = fakeUserRepository.createProfile(
            "MyNotes",
            PasscodeHasher.hashPasscode("1234"),
            DailyGoal()
        )
        fakeLockStore.setPasscodeLockEnabled(true)

        val result = disablePasscodeLock(profile.id, "9999")

        assertTrue(result.isFailure)
        assertTrue(fakeLockStore.isPasscodeLockEnabled())
        assertEquals(1, fakeAttemptStore.getFailureState(profile.id)?.first)
    }

    @Test
    fun disablePasscodeLock_underLockout_shortCircuitsWithPasscodeLockoutException() {
        val profile = fakeUserRepository.createProfile(
            "MyNotes",
            PasscodeHasher.hashPasscode("1234", iterations = 1_000),
            DailyGoal()
        )
        fakeLockStore.setPasscodeLockEnabled(true)
        fakeAttemptStore.seedFailures(profile.id, 3, System.currentTimeMillis())

        val result = disablePasscodeLock(profile.id, "1234")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is com.example.myfoodtracker.domain.security.PasscodeLockoutException)
        assertTrue(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun enablePasscodeLock_unknownProfile_failsWithoutEnablingLock() {
        val result = enablePasscodeLock("missing-profile-id", "2580", "2580")

        assertTrue(result.isFailure)
        assertFalse(fakeLockStore.isPasscodeLockEnabled())
    }

    @Test
    fun ensureImplicitLocalProfile_preservesRememberedProfileAcrossLaunches() {
        val first = fakeUserRepository.createProfile("First", "hash1", DailyGoal())
        val second = fakeUserRepository.createProfile("Second", "hash2", DailyGoal())
        fakeSessionRepository.setActiveProfile(second, rememberDevice = true)
        // Simulate cold restart (in-memory active cleared, remembered ID intact)
        fakeSessionRepository.setActiveProfile(second, rememberDevice = true)

        val resolved = ensureImplicitLocalProfile()

        assertEquals(second.id, resolved.id)
        assertEquals(second.id, fakeSessionRepository.getRememberedProfileId())
        assertTrue(first.id != resolved.id)
    }
}
