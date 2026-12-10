package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import java.time.LocalDate
import java.util.Locale

class SaveDailyRecordUseCase(
    private val dailyEntryRepository: DailyEntryRepository
) {
    operator fun invoke(
        date: LocalDate,
        isPeriodActive: Boolean,
        flowIntensity: FlowIntensity,
        mood: String?,
        sleepQuality: String?,
        energyLevel: String?,
        symptoms: List<String>,
        freeformNote: String?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val normalizedMood = mood?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val normalizedSleep = sleepQuality?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val normalizedEnergy = energyLevel?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val normalizedSymptoms = symptoms
            .mapNotNull { symptom -> symptom.trim().takeIf { it.isNotEmpty() } }
            .map { it.lowercase(Locale.ROOT) }
            .distinct()
        val normalizedNote = freeformNote?.takeIf { it.isNotBlank() }

        val entry = if (
            normalizedMood == null &&
            normalizedSleep == null &&
            normalizedEnergy == null &&
            normalizedSymptoms.isEmpty() &&
            normalizedNote == null
        ) {
            null
        } else {
            DailyEntry(
                date = date,
                mood = normalizedMood,
                energyLevel = normalizedEnergy,
                sleepQuality = normalizedSleep,
                symptoms = normalizedSymptoms,
                freeformNote = normalizedNote,
                updatedAt = nowMillis
            )
        }

        val periodLog = if (isPeriodActive) {
            PeriodLog(
                date = date,
                flowIntensity = flowIntensity,
                isConfirmed = true
            )
        } else {
            null
        }

        dailyEntryRepository.saveDailyRecord(date, entry, periodLog)
    }
}
