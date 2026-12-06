package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.dao.DailyEntryDao
import com.example.myfoodtracker.data.entity.DailyEntryEntity
import com.example.myfoodtracker.data.entity.PeriodLogEntity
import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import java.time.LocalDate

class DailyEntryRepositoryImpl(
    private val dailyEntryDao: DailyEntryDao
) : DailyEntryRepository {

    override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> =
        dailyEntryDao.getByDateRange(startDate.toString(), endDate.toString())
            .mapNotNull { it.toDomainOrNull() }

    override fun getEntryByDate(date: LocalDate): DailyEntry? =
        dailyEntryDao.getByDate(date.toString())?.toDomainOrNull()

    override fun upsertEntry(entry: DailyEntry) {
        dailyEntryDao.upsert(entry.toEntity())
    }

    override fun deleteEntryByDate(date: LocalDate) {
        dailyEntryDao.deleteByDate(date.toString())
    }

    override fun hasAnyEntries(): Boolean = dailyEntryDao.hasAnyEntries()

    override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {
        dailyEntryDao.saveDailyRecord(
            date = date.toString(),
            entry = entry?.toEntity(),
            periodLog = periodLog?.toEntity()
        )
    }

    override fun applyHistoricalImport(
        entriesToUpsert: List<DailyEntry>,
        periodLogsToWrite: List<PeriodLog>,
        overwriteExistingPeriodLogs: Boolean
    ) {
        dailyEntryDao.applyHistoricalImport(
            entriesToUpsert = entriesToUpsert.map { it.toEntity() },
            periodLogsToWrite = periodLogsToWrite.map { it.toEntity() },
            overwriteExistingPeriodLogs = overwriteExistingPeriodLogs
        )
    }

    private fun DailyEntryEntity.toDomainOrNull(): DailyEntry? {
        val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        return DailyEntry(
            date = parsedDate,
            mood = mood,
            energyLevel = energyLevel,
            sleepQuality = sleepQuality,
            symptoms = symptoms,
            freeformNote = freeformNote,
            updatedAt = updatedAt
        )
    }

    private fun DailyEntry.toEntity(): DailyEntryEntity = DailyEntryEntity(
        date = date.toString(),
        mood = mood,
        energyLevel = energyLevel,
        sleepQuality = sleepQuality,
        symptoms = symptoms,
        freeformNote = freeformNote,
        updatedAt = updatedAt
    )

    private fun PeriodLog.toEntity(): PeriodLogEntity = PeriodLogEntity(
        id = id,
        date = date.toString(),
        flowIntensity = flowIntensity.name,
        isConfirmed = isConfirmed
    )
}
