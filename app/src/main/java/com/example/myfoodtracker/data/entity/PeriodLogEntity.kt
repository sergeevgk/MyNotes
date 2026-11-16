package com.example.myfoodtracker.data.entity

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * Room Entity for period active status per day (single-profile).
 */
@Entity(
    tableName = "period_logs",
    indices = [Index(value = ["date"], unique = true)]
)
data class PeriodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // ISO-8601 YYYY-MM-DD
    val flowIntensity: String, // SPOTTING, LIGHT, MEDIUM, HEAVY
    val isConfirmed: Boolean = true
)
