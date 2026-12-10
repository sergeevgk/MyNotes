package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.UserProfile

interface SessionRepository {
    fun getActiveProfile(): UserProfile?
    fun getActiveProfileId(): String?
    fun setActiveProfile(profile: UserProfile, rememberDevice: Boolean = false)
    fun getRememberedProfileId(): String?
    fun clearSession()
}
