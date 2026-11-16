package com.example.myfoodtracker.data.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * Room Entity for a daily well-being and journal entry (single-profile).
 */
@Entity(tableName = "daily_entries")
data class DailyEntryEntity(
    @PrimaryKey val date: String, // ISO-8601 YYYY-MM-DD
    val mood: String?, // pleasant | neutral | unpleasant
    val energyLevel: String?, // high | moderate | low | exhausted
    val sleepQuality: String?, // well_rested | average | poor
    val symptoms: List<String> = emptyList(),
    val freeformNote: String?,
    val updatedAt: Long = System.currentTimeMillis()
)
