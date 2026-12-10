package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.DailyGoal
import com.example.mynotes.domain.model.UserProfile

interface UserRepository {
    fun createProfile(username: String, passcodeHash: String = "", dailyGoal: DailyGoal): UserProfile
    fun getProfiles(): List<UserProfile>
}
