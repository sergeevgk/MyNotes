package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.dao.DailyEntryDao
import com.example.myfoodtracker.data.entity.DailyEntryEntity
import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import java.time.LocalDate

class DailyEntryRepositoryImpl(
    private val dailyEntryDao: DailyEntryDao
) : DailyEntryRepository {

    override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> =
        dailyEntryDao.getByDateRange(startDate.toString(), endDate.toString()).map { it.toDomain() }

    override fun getEntryByDate(date: LocalDate): DailyEntry? =
        dailyEntryDao.getByDate(date.toString())?.toDomain()

    override fun upsertEntry(entry: DailyEntry) {
        dailyEntryDao.upsert(entry.toEntity())
    }

    override fun deleteEntryByDate(date: LocalDate) {
        dailyEntryDao.deleteByDate(date.toString())
    }

    private fun DailyEntryEntity.toDomain(): DailyEntry = DailyEntry(
        date = LocalDate.parse(date),
        mood = mood,
        energyLevel = energyLevel,
        sleepQuality = sleepQuality,
        symptoms = symptoms,
        freeformNote = freeformNote,
        updatedAt = updatedAt
    )

    private fun DailyEntry.toEntity(): DailyEntryEntity = DailyEntryEntity(
        date = date.toString(),
        mood = mood,
        energyLevel = energyLevel,
        sleepQuality = sleepQuality,
        symptoms = symptoms,
        freeformNote = freeformNote,
        updatedAt = updatedAt
    )
}
