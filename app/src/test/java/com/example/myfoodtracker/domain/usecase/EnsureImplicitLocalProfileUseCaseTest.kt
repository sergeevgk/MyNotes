package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EnsureImplicitLocalProfileUseCaseTest {

    private lateinit var fakeUserRepository: FakeAuthUserRepository
    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var ensureImplicitLocalProfile: EnsureImplicitLocalProfileUseCase

    @Before
    fun setUp() {
        fakeUserRepository = FakeAuthUserRepository()
        fakeSessionRepository = FakeSessionRepository()
        ensureImplicitLocalProfile = EnsureImplicitLocalProfileUseCase(
            fakeUserRepository,
            fakeSessionRepository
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
        val existing = fakeUserRepository.createProfile("Georgii", "", DailyGoal())

        val profile = ensureImplicitLocalProfile()

        assertEquals(existing.id, profile.id)
        assertEquals(existing, fakeSessionRepository.getActiveProfile())
        assertEquals(1, fakeUserRepository.getProfiles().size)
    }

    @Test
    fun ensureImplicitLocalProfile_preservesRememberedProfileAcrossLaunches() {
        val first = fakeUserRepository.createProfile("First", "", DailyGoal())
        val second = fakeUserRepository.createProfile("Second", "", DailyGoal())
        fakeSessionRepository.seedRememberedProfile(second.id)

        val resolved = ensureImplicitLocalProfile()

        assertEquals(second.id, resolved.id)
        assertEquals(second.id, fakeSessionRepository.getRememberedProfileId())
        assertTrue(first.id != resolved.id)
    }
}
