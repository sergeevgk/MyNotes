package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.example.myfoodtracker.domain.repository.UserRepository
import java.util.UUID

class FakeAuthUserRepository : UserRepository {
    private val profiles = mutableListOf<UserProfile>()

    override fun createProfile(username: String, passcodeHash: String, dailyGoal: DailyGoal): UserProfile {
        val id = UUID.randomUUID().toString()
        val profile = UserProfile(
            id = id,
            username = username,
            dailyGoal = dailyGoal.copy(profileId = id)
        )
        profiles.add(profile)
        return profile
    }

    override fun getProfiles(): List<UserProfile> = profiles
}

class FakeSessionRepository : SessionRepository {
    private var activeProfile: UserProfile? = null
    private var rememberedProfileId: String? = null

    override fun getActiveProfile(): UserProfile? = activeProfile

    override fun getActiveProfileId(): String? = activeProfile?.id

    override fun setActiveProfile(profile: UserProfile, rememberDevice: Boolean) {
        activeProfile = profile
        rememberedProfileId = if (rememberDevice) profile.id else null
    }

    override fun getRememberedProfileId(): String? = rememberedProfileId

    /** Test-only seed: sets the persisted ID without activating an in-memory session. */
    fun seedRememberedProfile(profileId: String) {
        rememberedProfileId = profileId
    }

    override fun clearSession() {
        activeProfile = null
        rememberedProfileId = null
    }
}
