package com.example.myfoodtracker.domain.model

import java.time.LocalDate

data class DailyRecord(
    val date: LocalDate,
    val dailyEntry: DailyEntry?,
    val periodLog: PeriodLog?
)

object DailyEntryOptions {
    const val MOOD_PLEASANT = "pleasant"
    const val MOOD_NEUTRAL = "neutral"
    const val MOOD_UNPLEASANT = "unpleasant"

    const val SLEEP_WELL_RESTED = "well_rested"
    const val SLEEP_TIRED = "poor"

    const val ENERGY_HIGH = "high"
    const val ENERGY_LOW = "low"

    const val SYMPTOM_CRAMPS = "cramps"
    const val SYMPTOM_HEADACHE = "headache"
    const val SYMPTOM_BLOATING = "bloating"
    const val SYMPTOM_BACKACHE = "backache"
    const val SYMPTOM_TENDER_BREASTS = "tender_breasts"
}
