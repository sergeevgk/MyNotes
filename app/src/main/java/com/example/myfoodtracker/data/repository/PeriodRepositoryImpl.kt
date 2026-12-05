package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.dao.PeriodLogDao
import com.example.myfoodtracker.data.entity.PeriodLogEntity
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.PeriodRepository
import java.time.LocalDate

class PeriodRepositoryImpl(
    private val periodLogDao: PeriodLogDao
) : PeriodRepository {

    override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> =
        periodLogDao.getByDateRange(startDate.toString(), endDate.toString())
            .mapNotNull { it.toDomainOrNull() }

    override fun getAllLogs(): List<PeriodLog> =
        periodLogDao.getAll().mapNotNull { it.toDomainOrNull() }

    override fun getLogByDate(date: LocalDate): PeriodLog? =
        periodLogDao.getByDate(date.toString())?.toDomainOrNull()

    override fun upsertLog(log: PeriodLog): Long {
        val dateStr = log.date.toString()
        if (log.id == 0L) {
            val existing = periodLogDao.getByDate(dateStr)
            if (existing != null) {
                val updatedRows = periodLogDao.updateByDate(
                    dateStr,
                    log.flowIntensity.name,
                    log.isConfirmed
                )
                if (updatedRows > 0) {
                    return existing.id
                }
            }
        }
        return periodLogDao.upsert(log.toEntity())
    }

    override fun deleteLogByDate(date: LocalDate) {
        periodLogDao.deleteByDate(date.toString())
    }

    override fun hasAnyLogs(): Boolean = periodLogDao.hasAnyLogs()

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

    private fun PeriodLog.toEntity(): PeriodLogEntity = PeriodLogEntity(
        id = id,
        date = date.toString(),
        flowIntensity = flowIntensity.name,
        isConfirmed = isConfirmed
    )
}
