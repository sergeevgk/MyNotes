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
}
