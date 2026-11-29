package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.example.myfoodtracker.domain.repository.UserRepository

/**
 * Ensures an implicit single local profile exists and is active in [SessionRepository].
 * Used on startup when Passcode Lock is OFF (or as fallback if no profile exists).
 */
class EnsureImplicitLocalProfileUseCase(
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository
) {
    operator fun invoke(): UserProfile {
        sessionRepository.getActiveProfile()?.let { return it }

        val profiles = userRepository.getProfiles()
        val profile = if (profiles.isNotEmpty()) {
            val rememberedId = sessionRepository.getRememberedProfileId()
            profiles.find { it.id == rememberedId } ?: profiles.first()
        } else {
            userRepository.createProfile(
                username = DEFAULT_LOCAL_USERNAME,
                passcodeHash = "",
                dailyGoal = DailyGoal()
            )
        }

        // Preserve the selected profile ID so migrated multi-profile installs stay on
        // the same local profile across launches.
        sessionRepository.setActiveProfile(profile, rememberDevice = true)
        return profile
    }

    companion object {
        const val DEFAULT_LOCAL_USERNAME = "MyNotes"
    }
}
