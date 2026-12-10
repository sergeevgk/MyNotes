package com.example.mynotes.domain.repository

interface SessionStorage {
    fun getRememberedProfileId(): String?
    fun setRememberedProfileId(profileId: String?)
    fun clear()
}
