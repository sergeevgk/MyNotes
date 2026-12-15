package com.example.mynotes.data.repository

import com.example.mynotes.data.dao.DailyEntryDao
import com.example.mynotes.data.dao.PeriodLogDao
import com.example.mynotes.data.entity.DailyEntryEntity
import com.example.mynotes.data.entity.PeriodLogEntity
import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.model.PeriodLog
import com.example.mynotes.domain.repository.DailyEntryRepository
import java.time.LocalDate

class DailyEntryRepositoryImpl(
    private val dailyEntryDao: DailyEntryDao,
    private val periodLogDao: PeriodLogDao
) : DailyEntryRepository {

    override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> =
        dailyEntryDao.getByDateRange(startDate.toString(), endDate.toString())
            .mapNotNull { it.toDomainOrNull() }

    override fun getEntryByDate(date: LocalDate): DailyEntry? =
        dailyEntryDao.getByDate(date.toString())?.toDomainOrNull()

    override fun hasAnyEntries(): Boolean = dailyEntryDao.hasAnyEntries()

    override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> =
        periodLogDao.getByDateRange(startDate.toString(), endDate.toString())
            .mapNotNull { it.toDomainOrNull() }

    override fun getAllLogs(): List<PeriodLog> =
        periodLogDao.getAll().mapNotNull { it.toDomainOrNull() }

    override fun getLogByDate(date: LocalDate): PeriodLog? =
        periodLogDao.getByDate(date.toString())?.toDomainOrNull()

    override fun hasAnyLogs(): Boolean = periodLogDao.hasAnyLogs()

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

    private fun PeriodLogEntity.toDomainOrNull(): PeriodLog? {
        val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        return PeriodLog(
            id = id,
            date = parsedDate,
            flowIntensity = FlowIntensity.entries.firstOrNull {
                it.name.equals(flowIntensity, ignoreCase = true)
            } ?: FlowIntensity.MEDIUM,
            isConfirmed = isConfirmed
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
